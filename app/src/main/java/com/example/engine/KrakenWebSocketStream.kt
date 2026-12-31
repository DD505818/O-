package com.example.engine

import com.example.core.OrderBookLevel
import com.example.core.ProductionSafetyEnvelope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.Collections
import java.util.TreeMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.min
import kotlin.random.Random

data class MarketJournalEvent(
    val sequenceId: Long,
    val receivedAtEpochMs: Long,
    val symbol: String,
    val channel: String,
    val bid: Double,
    val ask: Double,
    val lastPrice: Double,
    val change24hPct: Double,
    val volume24hBase: Double,
)

data class KrakenStreamState(
    val connected: Boolean = false,
    val sequenceId: Long = 0L,
    val lastEventEpochMs: Long = 0L,
    val reconnectCount: Int = 0,
    val staleDataHalted: Boolean = false,
    val latestQuotes: Map<String, MarketJournalEvent> = emptyMap(),
    val latestBids: Map<String, List<OrderBookLevel>> = emptyMap(),
    val latestAsks: Map<String, List<OrderBookLevel>> = emptyMap(),
    val syncedBookSymbols: Set<String> = emptySet(),
    val crossedBookQuarantines: Int = 0,
    val journalSize: Int = 0,
    val lastError: String? = null,
)

/**
 * Real-time Kraken WebSocket v2 ingestion client (wss://ws.kraken.com/v2).
 * Streams live ticker and L2 book snapshots + incremental updates for BTC/USD, ETH/USD, and SOL/USD,
 * maintains per-symbol TreeMap order-book state (removing qty == 0.0 levels and quarantining crossed books),
 * assigns monotonic event sequence IDs, maintains a rolling market journal, and detects stale feeds (>15s).
 */
class KrakenWebSocketStream(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .build(),
) {
    companion object {
        const val KRAKEN_WS_V2_URL = "wss://ws.kraken.com/v2"
        val TRACKED_SYMBOLS = listOf("BTC/USD", "ETH/USD", "SOL/USD")
        private const val BOOK_DEPTH = 10
    }

    private class SymbolL2Book {
        val bids: TreeMap<Double, Double> = TreeMap(Collections.reverseOrder())
        val asks: TreeMap<Double, Double> = TreeMap()
        var hasSnapshot: Boolean = false
    }

    private val seqGenerator = AtomicLong(0L)
    private val _streamState = MutableStateFlow(KrakenStreamState())
    val streamState: StateFlow<KrakenStreamState> = _streamState.asStateFlow()

    private val journal = ArrayDeque<MarketJournalEvent>(512)
    private val bookLock = Any()
    private val booksBySymbol = mutableMapOf<String, SymbolL2Book>()
    private var webSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var running = false

    fun start(scope: CoroutineScope) {
        if (running) return
        running = true
        connect(scope)
        // Stale-feed watchdog checks event freshness every 5 seconds
        scope.launch {
            while (isActive && running) {
                delay(5_000L)
                val st = _streamState.value
                val ageMs = if (st.lastEventEpochMs > 0L) System.currentTimeMillis() - st.lastEventEpochMs else 0L
                val isStale = st.lastEventEpochMs > 0L && ageMs > ProductionSafetyEnvelope.STALE_FEED_HALT_MS
                if (isStale != st.staleDataHalted) {
                    _streamState.update { it.copy(staleDataHalted = isStale) }
                }
            }
        }
    }

    fun stop() {
        running = false
        reconnectJob?.cancel()
        webSocket?.close(1000, "Desk shutdown")
        webSocket = null
        synchronized(bookLock) {
            booksBySymbol.clear()
        }
        _streamState.update { it.copy(connected = false, syncedBookSymbols = emptySet()) }
    }

    fun recentJournalSnapshot(limit: Int = 25): List<MarketJournalEvent> = synchronized(journal) {
        journal.takeLast(limit).reversed()
    }

    private fun connect(scope: CoroutineScope) {
        if (!running) return
        val request = Request.Builder().url(KRAKEN_WS_V2_URL).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                synchronized(bookLock) {
                    booksBySymbol.clear()
                }
                _streamState.update { it.copy(connected = true, lastError = null, syncedBookSymbols = emptySet()) }
                val symbolsArr = JSONArray(TRACKED_SYMBOLS)
                val tickerSub = JSONObject()
                    .put("method", "subscribe")
                    .put(
                        "params",
                        JSONObject()
                            .put("channel", "ticker")
                            .put("symbol", symbolsArr)
                    )
                val bookSub = JSONObject()
                    .put("method", "subscribe")
                    .put(
                        "params",
                        JSONObject()
                            .put("channel", "book")
                            .put("depth", BOOK_DEPTH)
                            .put("symbol", symbolsArr)
                    )
                webSocket.send(tickerSub.toString())
                webSocket.send(bookSub.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                ingestRawMessage(text, System.currentTimeMillis())
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                scheduleReconnect(scope, "WS closing ($code): $reason")
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                scheduleReconnect(scope, t.message ?: "Kraken WS disconnected")
            }
        })
    }

    private fun scheduleReconnect(scope: CoroutineScope, errorMessage: String) {
        if (!running) return
        val attempt = _streamState.value.reconnectCount + 1
        _streamState.update {
            it.copy(
                connected = false,
                reconnectCount = attempt,
                lastError = errorMessage,
            )
        }
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val expBase = min(30_000L, 1_500L * (1L shl (attempt - 1).coerceAtMost(4)))
            val jitter = Random.nextLong(200L, 900L)
            delay(expBase + jitter)
            if (isActive && running) {
                connect(scope)
            }
        }
    }

    /**
     * Parses raw Kraken WebSocket v2 ticker/book JSON frames deterministically.
     * Supports L2 snapshot replacement, incremental delta upserts/deletions (qty == 0.0),
     * and crossed-book quarantine checks. Exposed for unit testing without live sockets.
     */
    fun ingestRawMessage(rawJson: String, nowEpochMs: Long = System.currentTimeMillis()): MarketJournalEvent? {
        return runCatching {
            val root = JSONObject(rawJson)
            val channel = root.optString("channel", "")
            val msgType = root.optString("type", "")
            val dataArr = root.optJSONArray("data") ?: return null
            if (dataArr.length() == 0) return null

            var lastEmitted: MarketJournalEvent? = null
            when (channel) {
                "ticker" -> {
                    for (i in 0 until dataArr.length()) {
                        val item = dataArr.getJSONObject(i)
                        val sym = item.optString("symbol", "")
                        if (sym.isBlank()) continue
                        val bid = item.optDouble("bid", Double.NaN)
                        val ask = item.optDouble("ask", Double.NaN)
                        val last = item.optDouble("last", if (!bid.isNaN() && !ask.isNaN()) (bid + ask) / 2.0 else Double.NaN)
                        if (bid.isNaN() || ask.isNaN() || last.isNaN() || bid <= 0.0 || ask <= 0.0 || bid >= ask) continue
                        val changePct = item.optDouble("change_pct", 0.0)
                        val volume = item.optDouble("volume", 0.0)
                        val seq = seqGenerator.incrementAndGet()
                        val event = MarketJournalEvent(
                            sequenceId = seq,
                            receivedAtEpochMs = nowEpochMs,
                            symbol = sym,
                            channel = "ticker",
                            bid = bid,
                            ask = ask,
                            lastPrice = last,
                            change24hPct = changePct,
                            volume24hBase = volume,
                        )
                        val newJournalSize = synchronized(journal) {
                            if (journal.size >= 512) journal.removeFirst()
                            journal.addLast(event)
                            journal.size
                        }
                        _streamState.update { st ->
                            st.copy(
                                connected = true,
                                sequenceId = seq,
                                lastEventEpochMs = nowEpochMs,
                                staleDataHalted = false,
                                latestQuotes = st.latestQuotes + (sym to event),
                                journalSize = newJournalSize,
                            )
                        }
                        lastEmitted = event
                    }
                }

                "book" -> {
                    for (i in 0 until dataArr.length()) {
                        val item = dataArr.getJSONObject(i)
                        val sym = item.optString("symbol", "")
                        if (sym.isBlank()) continue
                        val rawBids = item.optJSONArray("bids")
                        val rawAsks = item.optJSONArray("asks")
                        val isSnapshot = msgType.equals("snapshot", ignoreCase = true)

                        var snapshotBids: List<OrderBookLevel> = emptyList()
                        var snapshotAsks: List<OrderBookLevel> = emptyList()
                        var crossed = false
                        var syncedSymbolsCopy: Set<String> = emptySet()

                        synchronized(bookLock) {
                            val book = booksBySymbol.getOrPut(sym) { SymbolL2Book() }
                            if (isSnapshot || !book.hasSnapshot) {
                                book.bids.clear()
                                book.asks.clear()
                                book.hasSnapshot = true
                            }
                            applyDeltaLevels(book.bids, rawBids)
                            applyDeltaLevels(book.asks, rawAsks)

                            val bestBid = book.bids.firstEntry()?.key
                            val bestAsk = book.asks.firstEntry()?.key
                            if (bestBid != null && bestAsk != null && bestBid >= bestAsk) {
                                // Quarantine crossed book state and wait for fresh snapshot
                                crossed = true
                                book.bids.clear()
                                book.asks.clear()
                                book.hasSnapshot = false
                            } else {
                                snapshotBids = book.bids.entries.take(BOOK_DEPTH)
                                    .map { (p, q) -> OrderBookLevel(p, q) }
                                snapshotAsks = book.asks.entries.take(BOOK_DEPTH)
                                    .map { (p, q) -> OrderBookLevel(p, q) }
                            }
                            syncedSymbolsCopy = booksBySymbol.filterValues { it.hasSnapshot }.keys.toSet()
                        }

                        val seq = seqGenerator.incrementAndGet()
                        _streamState.update { st ->
                            if (crossed) {
                                st.copy(
                                    connected = true,
                                    sequenceId = seq,
                                    lastEventEpochMs = nowEpochMs,
                                    syncedBookSymbols = syncedSymbolsCopy,
                                    crossedBookQuarantines = st.crossedBookQuarantines + 1,
                                    lastError = "Quarantined crossed L2 book for $sym; awaiting snapshot resync",
                                )
                            } else {
                                st.copy(
                                    connected = true,
                                    sequenceId = seq,
                                    lastEventEpochMs = nowEpochMs,
                                    staleDataHalted = false,
                                    latestBids = st.latestBids + (sym to snapshotBids),
                                    latestAsks = st.latestAsks + (sym to snapshotAsks),
                                    syncedBookSymbols = syncedSymbolsCopy,
                                )
                            }
                        }
                    }
                }
            }
            lastEmitted
        }.getOrNull()
    }

    private fun applyDeltaLevels(targetBook: TreeMap<Double, Double>, arr: JSONArray?) {
        if (arr == null) return
        for (idx in 0 until arr.length()) {
            val obj = arr.optJSONObject(idx) ?: continue
            val price = obj.optDouble("price", Double.NaN)
            val qty = obj.optDouble("qty", Double.NaN)
            if (price.isNaN() || qty.isNaN() || price <= 0.0) continue
            if (qty <= 0.0) {
                targetBook.remove(price)
            } else {
                targetBook[price] = qty
            }
        }
    }
}

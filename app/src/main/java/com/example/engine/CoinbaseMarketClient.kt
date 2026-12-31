package com.example.engine

import com.example.core.CandleBar
import com.example.core.MarketMicrostructure
import com.example.core.OrderBookLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class CoinbaseLiveSnapshot(
    val symbol: String,
    val candles: List<CandleBar>,
    val book: MarketMicrostructure,
    val fetchLatencyMs: Long,
    val datasetHash: String,
)

/**
 * Native Coinbase Exchange public REST feed client (5m OHLCV + Level 2 Order Book).
 * Used alongside KrakenMarketClient for dual-venue provenance, cross-venue validation,
 * and BNF variant independent testing.
 */
class CoinbaseMarketClient {
    companion object {
        const val INTRO_MAKER_FEE_RATE = 0.0040 // Coinbase Advanced Intro Tier 1 Maker 0.40%
        const val INTRO_TAKER_FEE_RATE = 0.0060 // Coinbase Advanced Intro Tier 1 Taker 0.60%
    }

    private val nyTimeZone: TimeZone = TimeZone.getTimeZone("America/New_York")

    private fun formatNyTime(epochSeconds: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.US)
        sdf.timeZone = nyTimeZone
        return sdf.format(Date(epochSeconds * 1000L))
    }

    private fun toCoinbaseProductId(symbol: String): String = symbol.replace("/", "-")

    suspend fun fetchLiveMarket(symbol: String): Result<CoinbaseLiveSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val t0 = System.currentTimeMillis()
            val productId = toCoinbaseProductId(symbol)
            val candlesRaw = httpGetText("https://api.exchange.coinbase.com/products/$productId/candles?granularity=300")
            val bookRaw = httpGetText("https://api.exchange.coinbase.com/products/$productId/book?level=2")
            val latencyMs = (System.currentTimeMillis() - t0).coerceAtLeast(1L)

            val rawArr = JSONArray(candlesRaw)
            val parsed = mutableListOf<Pair<Long, CandleBar>>()
            val limit = rawArr.length().coerceAtMost(48)
            for (i in 0 until limit) {
                val item = rawArr.getJSONArray(i)
                // Coinbase candle array: [ time, low, high, open, close, volume ]
                val ts = item.getLong(0)
                val low = item.getDouble(1)
                val high = item.getDouble(2)
                val open = item.getDouble(3)
                val close = item.getDouble(4)
                val vol = item.getDouble(5)
                parsed.add(ts to CandleBar(0, formatNyTime(ts), open, high, low, close, vol))
            }
            val candles = parsed.sortedBy { it.first }.mapIndexed { idx, (_, bar) ->
                bar.copy(index = idx)
            }
            if (candles.isEmpty()) error("Coinbase returned 0 candles for $productId")

            val bookJson = JSONObject(bookRaw)
            val rawBids = bookJson.getJSONArray("bids")
            val rawAsks = bookJson.getJSONArray("asks")
            val bids = (0 until rawBids.length().coerceAtMost(12)).map { idx ->
                val lvl = rawBids.getJSONArray(idx)
                OrderBookLevel(lvl.getString(0).toDouble(), lvl.getString(1).toDouble())
            }.sortedByDescending { it.price }
            val asks = (0 until rawAsks.length().coerceAtMost(12)).map { idx ->
                val lvl = rawAsks.getJSONArray(idx)
                OrderBookLevel(lvl.getString(0).toDouble(), lvl.getString(1).toDouble())
            }.sortedBy { it.price }

            if (bids.isEmpty() || asks.isEmpty()) error("Coinbase returned empty L2 book for $productId")

            val bestBid = bids.first().price
            val bestAsk = asks.first().price
            val datasetHash = sha256Hex("COINBASE|$productId|${candles.size}|${candles.first().close}|${candles.last().close}|$bestBid|$bestAsk")

            CoinbaseLiveSnapshot(
                symbol = symbol,
                candles = candles,
                book = MarketMicrostructure(
                    symbol = symbol,
                    venue = "COINBASE",
                    isLiveVenueFeed = true,
                    bid = bestBid,
                    ask = bestAsk,
                    bids = bids,
                    asks = asks,
                    dataAgeMs = latencyMs,
                    provenanceHash = datasetHash,
                ),
                fetchLatencyMs = latencyMs,
                datasetHash = datasetHash,
            )
        }
    }

    private fun httpGetText(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "OmegaPrimeDelta/1.0")
        }
        return try {
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val text = stream.bufferedReader().use { it.readText() }
            if (conn.responseCode !in 200..299) {
                error("Coinbase HTTP ${conn.responseCode}: ${text.take(120)}")
            }
            text
        } finally {
            conn.disconnect()
        }
    }

    private fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

package com.example.engine

import com.example.core.CandleBar
import com.example.core.MarketMicrostructure
import com.example.core.OrderBookLevel
import com.example.core.PairTickerQuote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import android.util.Base64
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class KrakenLiveSnapshot(
    val symbol: String,
    val candles: List<CandleBar>,
    val book: MarketMicrostructure,
    val fetchLatencyMs: Long,
)

class KrakenMarketClient {
    private val nyTimeZone: TimeZone = TimeZone.getTimeZone("America/New_York")

    private fun formatNyTime(epochSeconds: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.US)
        sdf.timeZone = nyTimeZone
        return sdf.format(Date(epochSeconds * 1000L))
    }

    suspend fun fetchMultiPairTickers(): Result<List<PairTickerQuote>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://api.kraken.com/0/public/Ticker?pair=XBTUSD,ETHUSD,SOLUSD"
            val json = httpGetJson(url)
            val err = json.optJSONArray("error")
            if (err != null && err.length() > 0) {
                error("Kraken Ticker error: ${err.getString(0)}")
            }
            val result = json.getJSONObject("result")
            val mapping = listOf(
                "XXBTZUSD" to "BTC/USD",
                "XBTUSD" to "BTC/USD",
                "XETHZUSD" to "ETH/USD",
                "ETHUSD" to "ETH/USD",
                "SOLUSD" to "SOL/USD",
            )
            val quotes = mutableMapOf<String, PairTickerQuote>()
            for (rawKey in result.keys()) {
                val symbol = mapping.firstOrNull { rawKey.equals(it.first, ignoreCase = true) }?.second
                    ?: when {
                        rawKey.contains("XBT", ignoreCase = true) -> "BTC/USD"
                        rawKey.contains("ETH", ignoreCase = true) -> "ETH/USD"
                        rawKey.contains("SOL", ignoreCase = true) -> "SOL/USD"
                        else -> continue
                    }
                val item = result.getJSONObject(rawKey)
                val last = item.getJSONArray("c").getString(0).toDoubleOrNull() ?: 0.0
                val open = item.optString("o", "0").toDoubleOrNull() ?: last
                val vol = item.getJSONArray("v").getString(1).toDoubleOrNull() ?: 0.0
                val pct = if (open > 0.0) ((last - open) / open) * 100.0 else 0.0
                quotes[symbol] = PairTickerQuote(
                    symbol = symbol,
                    lastPrice = last,
                    change24hPct = pct,
                    volume24hBase = vol,
                    isLive = true,
                )
            }
            listOfNotNull(quotes["BTC/USD"], quotes["ETH/USD"], quotes["SOL/USD"])
        }
    }

    suspend fun fetchLiveMarket(
        symbol: String,
        intervalMinutes: Int = 5,
    ): Result<KrakenLiveSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val t0 = System.currentTimeMillis()
            val encodedPair = URLEncoder.encode(symbol, "UTF-8")
            val safeInterval = if (intervalMinutes in setOf(1, 5, 15, 30, 60, 240, 1440)) intervalMinutes else 5
            val ohlcJson = httpGetJson("https://api.kraken.com/0/public/OHLC?pair=$encodedPair&interval=$safeInterval&assetVersion=1")
            val depthJson = httpGetJson("https://api.kraken.com/0/public/Depth?pair=$encodedPair&count=12&assetVersion=1")
            val latencyMs = (System.currentTimeMillis() - t0).coerceAtLeast(1L)

            val ohlcErr = ohlcJson.optJSONArray("error")
            if (ohlcErr != null && ohlcErr.length() > 0) {
                error("Kraken OHLC error: ${ohlcErr.getString(0)}")
            }
            val depthErr = depthJson.optJSONArray("error")
            if (depthErr != null && depthErr.length() > 0) {
                error("Kraken Depth error: ${depthErr.getString(0)}")
            }

            val ohlcResult = ohlcJson.getJSONObject("result")
            val ohlcKey = ohlcResult.keys().asSequence().firstOrNull { it != "last" }
                ?: error("Missing OHLC pair payload for $symbol")
            val rawBars = ohlcResult.getJSONArray(ohlcKey)
            val startIdx = (rawBars.length() - 48).coerceAtLeast(0)
            val candles = mutableListOf<CandleBar>()
            for (i in startIdx until rawBars.length()) {
                val arr = rawBars.getJSONArray(i)
                val ts = arr.getLong(0)
                candles.add(
                    CandleBar(
                        index = i - startIdx,
                        timeLabel = formatNyTime(ts),
                        open = arr.getString(1).toDouble(),
                        high = arr.getString(2).toDouble(),
                        low = arr.getString(3).toDouble(),
                        close = arr.getString(4).toDouble(),
                        volume = arr.getString(6).toDouble(),
                    )
                )
            }
            if (candles.isEmpty()) error("Kraken returned 0 candles for $symbol")

            val depthResult = depthJson.getJSONObject("result")
            val depthKey = depthResult.keys().asSequence().firstOrNull()
                ?: error("Missing Depth pair payload for $symbol")
            val bookObj = depthResult.getJSONObject(depthKey)
            val rawBids = bookObj.getJSONArray("bids")
            val rawAsks = bookObj.getJSONArray("asks")
            val bids = (0 until rawBids.length()).map { idx ->
                val item = rawBids.getJSONArray(idx)
                OrderBookLevel(price = item.getString(0).toDouble(), size = item.getString(1).toDouble())
            }.sortedByDescending { it.price }
            val asks = (0 until rawAsks.length()).map { idx ->
                val item = rawAsks.getJSONArray(idx)
                OrderBookLevel(price = item.getString(0).toDouble(), size = item.getString(1).toDouble())
            }.sortedBy { it.price }

            if (bids.isEmpty() || asks.isEmpty()) error("Empty L2 book for $symbol")

            val bestBid = bids.first().price
            val bestAsk = asks.first().price
            if (bestBid <= 0.0 || bestAsk <= 0.0 || bestBid >= bestAsk) {
                error("Crossed or invalid Kraken L2 book for $symbol ($bestBid / $bestAsk)")
            }
            val provHash = sha256Hex("$symbol|$bestBid|$bestAsk|${candles.last().close}|${System.currentTimeMillis() / 1000}")

            KrakenLiveSnapshot(
                symbol = symbol,
                candles = candles,
                book = MarketMicrostructure(
                    symbol = symbol,
                    venue = "KRAKEN",
                    isLiveVenueFeed = true,
                    bid = bestBid,
                    ask = bestAsk,
                    bids = bids,
                    asks = asks,
                    dataAgeMs = latencyMs,
                    provenanceHash = provHash,
                ),
                fetchLatencyMs = latencyMs,
            )
        }
    }

    /**
     * Fetches authenticated Kraken spot wallet balances when operator supplies API key & secret.
     * Uses Kraken API-Sign HMAC-SHA512 over SHA256(nonce + postData).
     */
    suspend fun fetchPrivateBalances(apiKey: String, apiSecretBase64: String): Result<Map<String, Double>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val path = "/0/private/Balance"
                val nonce = System.currentTimeMillis().toString()
                val postData = "nonce=$nonce"
                val signature = signKrakenPrivate(path, nonce, postData, apiSecretBase64)

                val conn = (URL("https://api.kraken.com$path").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 8000
                    doOutput = true
                    setRequestProperty("API-Key", apiKey)
                    setRequestProperty("API-Sign", signature)
                    setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
                }
                val body = try {
                    conn.outputStream.use { it.write(postData.toByteArray(Charsets.UTF_8)) }
                    val stream = if (conn.responseCode in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
                    stream?.bufferedReader()?.use { it.readText() } ?: "{}"
                } finally {
                    conn.disconnect()
                }

                val json = JSONObject(body)
                val errors = json.optJSONArray("error")
                if (errors != null && errors.length() > 0) {
                    error(errors.getString(0))
                }
                val resultObj = json.getJSONObject("result")
                val out = mutableMapOf<String, Double>()
                for (key in resultObj.keys()) {
                    out[key] = resultObj.getString(key).toDoubleOrNull() ?: 0.0
                }
                out
            }
        }

    data class KrakenOrderResult(
        val orderRef: String,
        val latencyMs: Long,
        val validatedOnly: Boolean,
    )

    private fun formatRfc3339Utc(epochMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(epochMs))
    }

    /**
     * Submits an authenticated Kraken Spot order ONLY when explicitly armed by operator and authorized by AEGIS.
     * Enforces Kraken RFC3339 `deadline` parameter (now + 5s) to prevent stale fills on network spikes.
     */
    suspend fun placeLiveSpotOrder(
        apiKey: String,
        apiSecretBase64: String,
        pair: String,
        side: String,
        volume: Double,
        validateOnly: Boolean = true,
    ): Result<KrakenOrderResult> = withContext(Dispatchers.IO) {
        runCatching {
            if (!validateOnly &&
                (!com.example.core.ProductionSafetyEnvelope.LIVE_TRADING_ENABLED ||
                    !com.example.core.ProductionSafetyEnvelope.LIVE_UNLOCK)
            ) {
                error("LIVE_EXECUTION_LOCKED: ProductionSafetyEnvelope prohibits unvalidated live Kraken orders.")
            }
            require(volume > 0.0) { "Order volume must be positive" }
            val t0 = System.currentTimeMillis()
            val path = "/0/private/AddOrder"
            val nonce = t0.toString()
            val formattedVol = String.format(Locale.US, "%.6f", volume)
            val deadline = URLEncoder.encode(formatRfc3339Utc(t0 + 5_000L), "UTF-8")
            val validateParam = if (validateOnly) "&validate=true" else ""
            val postData =
                "nonce=$nonce&ordertype=market&type=${side.lowercase(Locale.US)}&volume=$formattedVol&pair=${URLEncoder.encode(pair, "UTF-8")}&deadline=$deadline$validateParam"
            val signature = signKrakenPrivate(path, nonce, postData, apiSecretBase64)

            val conn = (URL("https://api.kraken.com$path").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 8000
                doOutput = true
                setRequestProperty("API-Key", apiKey)
                setRequestProperty("API-Sign", signature)
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
            }
            val body = try {
                conn.outputStream.use { it.write(postData.toByteArray(Charsets.UTF_8)) }
                val stream = if (conn.responseCode in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
                stream?.bufferedReader()?.use { it.readText() } ?: "{}"
            } finally {
                conn.disconnect()
            }
            val latencyMs = (System.currentTimeMillis() - t0).coerceAtLeast(1L)

            val json = JSONObject(body)
            val errors = json.optJSONArray("error")
            if (errors != null && errors.length() > 0) {
                error(errors.getString(0))
            }
            val res = json.getJSONObject("result")
            val txids = res.optJSONArray("txid")
            val ref = if (txids != null && txids.length() > 0) txids.getString(0) else "VALIDATED_OK"
            KrakenOrderResult(
                orderRef = ref,
                latencyMs = latencyMs,
                validatedOnly = validateOnly,
            )
        }
    }

    private fun signKrakenPrivate(path: String, nonce: String, postData: String, secretBase64: String): String {
        val sha256 = MessageDigest.getInstance("SHA-256").digest((nonce + postData).toByteArray(Charsets.UTF_8))
        val message = path.toByteArray(Charsets.UTF_8) + sha256
        val secretBytes = Base64.decode(secretBase64.trim(), Base64.DEFAULT)
        val mac = Mac.getInstance("HmacSHA512")
        mac.init(SecretKeySpec(secretBytes, "HmacSHA512"))
        return Base64.encodeToString(mac.doFinal(message), Base64.NO_WRAP)
    }

    private fun httpGetJson(urlStr: String): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val stream = if (conn.responseCode in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val text = stream?.bufferedReader()?.use { it.readText() } ?: "{}"
            JSONObject(text)
        } finally {
            conn.disconnect()
        }
    }

    private fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

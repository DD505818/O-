package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.engine.KrakenWebSocketStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {
    @Test
    fun appName_matchesOmegaPrime() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Omega Prime", appName)
    }

    @Test
    fun krakenWebSocketStream_parsesTickerAndBookAndAdvancesSequence() {
        val stream = KrakenWebSocketStream()
        val tickerJson = """
            {
              "channel": "ticker",
              "type": "update",
              "data": [
                {"symbol": "BTC/USD", "bid": 94100.5, "ask": 94105.5, "last": 94103.0, "change_pct": 1.42, "volume": 1284.5}
              ]
            }
        """.trimIndent()
        val event = stream.ingestRawMessage(tickerJson, nowEpochMs = 1_750_000_000_000L)
        assertNotNull(event)
        assertEquals(1L, event!!.sequenceId)
        assertEquals("BTC/USD", event.symbol)
        assertEquals(94100.5, event.bid, 1e-6)
        assertEquals(94105.5, event.ask, 1e-6)
        assertEquals(1, stream.streamState.value.journalSize)

        val bookJson = """
            {
              "channel": "book",
              "type": "snapshot",
              "data": [
                {
                  "symbol": "BTC/USD",
                  "bids": [{"price": 94100.0, "qty": 0.45}, {"price": 94095.0, "qty": 1.25}],
                  "asks": [{"price": 94106.0, "qty": 0.35}, {"price": 94110.0, "qty": 1.10}]
                }
              ]
            }
        """.trimIndent()
        stream.ingestRawMessage(bookJson, nowEpochMs = 1_750_000_001_000L)
        val st = stream.streamState.value
        assertEquals(2L, st.sequenceId)
        assertEquals(2, st.latestBids["BTC/USD"]?.size)
        assertEquals(2, st.latestAsks["BTC/USD"]?.size)
        assertTrue(st.connected)
        assertEquals(1, stream.recentJournalSnapshot(10).size)
    }

    @Test
    fun krakenWebSocketStream_appliesL2DeltasDeletesZeroQtyAndQuarantinesCrossedBook() {
        val stream = KrakenWebSocketStream()
        val snapshotJson = """
            {
              "channel": "book",
              "type": "snapshot",
              "data": [
                {
                  "symbol": "BTC/USD",
                  "bids": [{"price": 94100.0, "qty": 0.50}, {"price": 94095.0, "qty": 1.20}],
                  "asks": [{"price": 94105.0, "qty": 0.40}, {"price": 94110.0, "qty": 0.90}]
                }
              ]
            }
        """.trimIndent()
        stream.ingestRawMessage(snapshotJson, nowEpochMs = 1_750_000_001_000L)
        assertEquals(setOf("BTC/USD"), stream.streamState.value.syncedBookSymbols)

        // Incremental update: delete 94100.0 bid (qty == 0.0), insert 94102.0 bid, update 94105.0 ask
        val deltaJson = """
            {
              "channel": "book",
              "type": "update",
              "data": [
                {
                  "symbol": "BTC/USD",
                  "bids": [{"price": 94100.0, "qty": 0.0}, {"price": 94102.0, "qty": 0.75}],
                  "asks": [{"price": 94105.0, "qty": 0.85}]
                }
              ]
            }
        """.trimIndent()
        stream.ingestRawMessage(deltaJson, nowEpochMs = 1_750_000_002_000L)
        val afterDelta = stream.streamState.value
        val bids = afterDelta.latestBids["BTC/USD"].orEmpty()
        val asks = afterDelta.latestAsks["BTC/USD"].orEmpty()
        assertEquals(2, bids.size)
        assertEquals(94102.0, bids[0].price, 1e-6)
        assertEquals(0.75, bids[0].size, 1e-6)
        assertEquals(94095.0, bids[1].price, 1e-6)
        assertEquals(0.85, asks[0].size, 1e-6)
        assertEquals(0, afterDelta.crossedBookQuarantines)

        // Crossed book update (bid 94106.0 >= ask 94105.0) must trigger quarantine and unsync book
        val crossedJson = """
            {
              "channel": "book",
              "type": "update",
              "data": [
                {
                  "symbol": "BTC/USD",
                  "bids": [{"price": 94106.0, "qty": 1.0}]
                }
              ]
            }
        """.trimIndent()
        stream.ingestRawMessage(crossedJson, nowEpochMs = 1_750_000_003_000L)
        val afterCross = stream.streamState.value
        assertEquals(1, afterCross.crossedBookQuarantines)
        assertTrue(afterCross.syncedBookSymbols.isEmpty())
    }

    @Test
    fun quantRepoRegistryClient_registersAllSevenReposAndParsesGitHubJson() {
        val client = com.example.engine.QuantRepoRegistryClient()
        val baseline = client.baselineRegistry()
        assertEquals(7, baseline.size)
        val slugs = baseline.map { it.fullSlug }.toSet()
        assertTrue("TauricResearch/TradingAgents" in slugs)
        assertTrue("freqtrade/freqtrade" in slugs)
        assertTrue("microsoft/qlib" in slugs)
        assertTrue("nautechsystems/nautilus_trader" in slugs)
        assertTrue("QuantConnect/Lean" in slugs)
        assertTrue("hummingbot/hummingbot" in slugs)
        assertTrue("alpacahq/alpaca-mcp-server" in slugs)

        val sampleJson = """
            {
              "full_name": "nautechsystems/nautilus_trader",
              "html_url": "https://github.com/nautechsystems/nautilus_trader",
              "stargazers_count": 12450,
              "forks_count": 1320,
              "language": "Rust",
              "default_branch": "develop",
              "pushed_at": "2026-12-28T14:22:10Z",
              "description": "High-performance algorithmic trading platform",
              "license": {"spdx_id": "LGPL-3.0"}
            }
        """.trimIndent()
        val parsed = client.parseGitHubRepoJson(com.example.engine.QuantRepoId.NAUTILUS_TRADER, sampleJson)
        assertTrue(parsed.liveSynced)
        assertEquals(12450, parsed.stars)
        assertEquals("Rust", parsed.language)
        assertEquals("LGPL-3.0", parsed.licenseSpdx)
        assertEquals("2026-12-28", parsed.updatedDateIso)
    }
}

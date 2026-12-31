package com.example

import com.example.core.DeskRiskState
import com.example.core.KrakenFeeTier
import com.example.core.MarketMicrostructure
import com.example.core.MidasAssessment
import com.example.core.OrderBookLevel
import com.example.core.OrderState
import com.example.core.OrderType
import com.example.core.PaperPosition
import com.example.core.ProductionSafetyEnvelope
import com.example.core.SystemStatus
import com.example.core.TradeProposal
import com.example.engine.CertificationEngine
import com.example.engine.LockedRiskPolicy
import com.example.engine.QuantitativeDeskEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CriticalExecutionPathTest {

    @Test
    fun stage1_ephemeralHmacKeys_noHardcodedSecrets() {
        val e1 = QuantitativeDeskEngine()
        val e2 = QuantitativeDeskEngine()
        val state = DeskRiskState(userId = "test", equityUsd = 1000.0, peakEquityUsd = 1000.0, freeCashUsd = 1000.0)
        val book = e1.buildFallbackBook("BTC/USD", 90000.0)
        val proposal = TradeProposal(
            proposalId = "p1",
            traceId = "t1",
            agentId = "GUARD",
            strategyId = "BNF_V1_DIP_REV",
            symbol = "BTC/USD",
            direction = "EXIT",
            orderType = OrderType.MARKET,
            entryPrice = book.bid,
            stopLossPrice = book.bid * 0.99,
            takeProfitPrice = book.bid * 1.02,
            expectedGrossAlphaBps = 0.0,
            calibratedConfidence = 1.0,
            protectiveExit = true,
        )
        val midas = MidasAssessment("m1", true, null, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.15)
        val tok1 = e1.authorizeAegis(state, proposal, midas, book, 0.001).first
        val tok2 = e2.authorizeAegis(state, proposal, midas, book, 0.001).first
        assertNotNull(tok1)
        assertNotNull(tok2)
        assertNotEquals("Distinct engine instances must use distinct CSPRNG HMAC keys", tok1!!.hmacSignature, tok2!!.hmacSignature)
    }

    @Test
    fun stage2_depthAwareVwapAndTimeStopAndRiskHalts_verified() {
        val certEngine = CertificationEngine()
        val (passed, details) = certEngine.verifyHistoricalExecutionEngine()
        assertTrue("Stage 2 historical execution verification failed: $details", passed)

        // Verify 0.25% cost-inclusive risk and 1.5% daily loss / 4% PAPER DD limits
        assertEquals(2.50, LockedRiskPolicy.maxRiskPerTradeUsd(1000.0), 1e-6)
        assertEquals(1.25, LockedRiskPolicy.maxRiskPerTradeUsd(500.0), 1e-6)
        assertEquals(12.50, LockedRiskPolicy.maxRiskPerTradeUsd(5000.0), 1e-6)
        assertEquals(15.00, LockedRiskPolicy.maxDailyLossUsd(1000.0), 1e-6)
        assertEquals(0.04, LockedRiskPolicy.MAX_PAPER_DRAWDOWN_PCT, 1e-9)
        assertEquals(1.0, LockedRiskPolicy.MAX_LEVERAGE, 1e-9)
    }

    @Test
    fun stage2_timeStopExitsAgedPositionDeterministically() {
        val engine = QuantitativeDeskEngine()
        val nowMs = 1_750_000_000_000L
        val book = MarketMicrostructure(
            symbol = "BTC/USD",
            venue = "KRAKEN",
            isLiveVenueFeed = true,
            bid = 90000.0,
            ask = 90010.0,
            bids = listOf(OrderBookLevel(90000.0, 0.2), OrderBookLevel(89980.0, 1.0)),
            asks = listOf(OrderBookLevel(90010.0, 0.2), OrderBookLevel(90030.0, 1.0)),
            dataAgeMs = 30L,
            provenanceHash = engine.sha256Hex("TIME_STOP_TEST"),
        )
        val pos = PaperPosition(
            positionId = "pos_aged",
            symbol = "BTC/USD",
            strategyId = "BNF_V1_DIP_REV",
            agentId = "MAMBA",
            qty = 0.002,
            entryPrice = 90010.0,
            entryFeeUsd = 1.44,
            stopLossPrice = 88000.0,
            takeProfitPrice = 93000.0,
            trailingHighPrice = 90050.0,
            openedAtEpochMs = nowMs - 60L * 60_000L,
            maxHoldMs = 45L * 60_000L,
        )
        val state = DeskRiskState(userId = "u1", equityUsd = 1000.0, peakEquityUsd = 1000.0, freeCashUsd = 820.0, openPositionsCount = 1)
        val (report, closed) = engine.runAutonomousCycle(
            riskState = state,
            candles = engine.generateFallbackCandles("BTC/USD", 32),
            book = book,
            openPositions = listOf(pos),
            nowEpochMs = nowMs,
        )
        assertNotNull(closed)
        assertEquals(OrderState.FILLED, report.vultureOrder?.state)
        assertTrue(report.summary.contains("TIME_STOP"))
    }

    @Test
    fun stage3to6_fullCriticalPath_reproducibleAndMaintainsLiveLock() {
        val desk = QuantitativeDeskEngine()
        val cert = CertificationEngine(desk)
        val krakenCandles = desk.generateFallbackCandles("BTC/USD", 48)
        val coinbaseCandles = desk.generateFallbackCandles("BTC/USD", 48)
        val krakenBook = desk.buildFallbackBook("BTC/USD", krakenCandles.last().close)
        val coinbaseBook = desk.buildFallbackBook("BTC/USD", coinbaseCandles.last().close).copy(venue = "COINBASE")

        val report1 = cert.executeCriticalPath(
            symbol = "BTC/USD",
            krakenCandles = krakenCandles,
            krakenBook = krakenBook,
            coinbaseCandles = coinbaseCandles,
            coinbaseBook = coinbaseBook,
            krakenFeeTier = KrakenFeeTier.TIER_1,
            ciTestsPassed = true,
            secretFindingsRemaining = 0,
            operatorLiveAuthorized = false,
        )
        val report2 = cert.executeCriticalPath(
            symbol = "BTC/USD",
            krakenCandles = krakenCandles,
            krakenBook = krakenBook,
            coinbaseCandles = coinbaseCandles,
            coinbaseBook = coinbaseBook,
            krakenFeeTier = KrakenFeeTier.TIER_1,
            ciTestsPassed = true,
            secretFindingsRemaining = 0,
            operatorLiveAuthorized = false,
        )

        // Deterministic independent reproducibility across all 6 BNF x venue evaluations
        assertEquals(6, report1.bnfEvaluations.size)
        assertEquals(report1.bnfEvaluations, report2.bnfEvaluations)
        assertEquals(report1.holdoutSealHash, report2.holdoutSealHash)
        assertEquals(12, report1.mandatoryGates.size)
        assertEquals(4, report1.capitalTiers.size)
        assertEquals(50_000, report1.bootstrapIterations)
        assertEquals(10_000, report1.matchedNullIterations)
        assertTrue("Campaign 3 requires >= 3 years coverage", report1.historicalCoverageYears >= 3.0)

        // All $500-$5,000 capital tiers must certify cleanly
        assertTrue("All $500-$5,000 capital tiers must certify", report1.capitalTiers.all { it.passed })
        // Zero lookahead must be verified on every BNF candidate
        assertTrue("Zero lookahead required on all candidates", report1.bnfEvaluations.all { it.zeroLookaheadVerified })
        // LIVE must remain strictly LOCKED without explicit operator authorization
        assertTrue("LIVE must remain LOCKED pending explicit authorization", report1.liveLocked)
    }

    @Test
    fun dependencyOrder_stage1FailureBlocksDownstreamStagesAndLocksLive() {
        val desk = QuantitativeDeskEngine()
        val cert = CertificationEngine(desk)
        val candles = desk.generateFallbackCandles("BTC/USD", 48)
        val report = cert.executeCriticalPath(
            symbol = "BTC/USD",
            krakenCandles = candles,
            krakenBook = null,
            coinbaseCandles = candles,
            coinbaseBook = null,
            ciTestsPassed = true,
            secretFindingsRemaining = 1, // Unresolved secret finding
            operatorLiveAuthorized = true,
        )
        assertFalse(report.stages[0].passed)
        assertTrue(report.stages[1].blockedByPrevious)
        assertTrue(report.stages[2].blockedByPrevious)
        assertTrue(report.stages[5].blockedByPrevious)
        assertTrue("LIVE must stay LOCKED when Stage 1 fails", report.liveLocked)
    }

    @Test
    fun aegisBlocksEntriesWhenPaperDrawdownReaches4Percent() {
        val desk = QuantitativeDeskEngine()
        val book = desk.buildFallbackBook("BTC/USD", 90000.0)
        val state = DeskRiskState(
            userId = "u1",
            equityUsd = 960.0, // Exactly 4.0% drawdown from $1,000 peak
            peakEquityUsd = 1000.0,
            freeCashUsd = 960.0,
            systemStatus = SystemStatus.RUNNING.name,
        )
        val proposal = TradeProposal(
            proposalId = "dd_probe",
            traceId = "dd",
            agentId = "MAMBA",
            strategyId = "BNF_V1_DIP_REV",
            symbol = "BTC/USD",
            direction = "LONG",
            orderType = OrderType.LIMIT,
            entryPrice = book.bid,
            stopLossPrice = book.bid * 0.992,
            takeProfitPrice = book.bid * 1.022,
            expectedGrossAlphaBps = 220.0,
            calibratedConfidence = 0.85,
        )
        val midas = MidasAssessment("m", true, null, 2.5, 0.4, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 2.1, 0.15)
        val (token, reason) = desk.authorizeAegis(state, proposal, midas, book, 0.001)
        assertNull(token)
        assertEquals("PAPER_DRAWDOWN_4PCT_BREACHED", reason)
    }

    @Test
    fun productionSafetyEnvelope_disablesLiveAndCapsLeverageAt1x() {
        assertEquals("PAPER", ProductionSafetyEnvelope.TRADING_MODE)
        assertTrue(ProductionSafetyEnvelope.PAPER_MODE)
        assertFalse(ProductionSafetyEnvelope.LIVE_TRADING_ENABLED)
        assertFalse(ProductionSafetyEnvelope.LIVE_UNLOCK)
        assertEquals(1, ProductionSafetyEnvelope.MAX_LEVERAGE)
    }

    @Test
    fun persistentPortfolioReconciliation_detectsExactMatchAndInventoryDrift() {
        val desk = QuantitativeDeskEngine()
        val pos = PaperPosition(
            positionId = "pos_rec_1",
            symbol = "BTC/USD",
            strategyId = "BNF_V1_DIP_REV",
            agentId = "MAMBA",
            qty = 0.002,
            entryPrice = 90_000.0,
            entryFeeUsd = 0.72,
            stopLossPrice = 89_000.0,
            takeProfitPrice = 92_000.0,
            trailingHighPrice = 90_000.0,
        )
        val healthyState = DeskRiskState(
            userId = "u1",
            activeSymbol = "BTC/USD",
            equityUsd = 1000.0,
            peakEquityUsd = 1000.0,
            freeCashUsd = 820.0,
            inventoryUnits = 0.002,
            openPositionsCount = 1,
        )
        val okRes = desk.reconcilePersistentPortfolio(healthyState, listOf(pos), mapOf("BTC/USD" to 90_000.0))
        assertTrue(okRes.reconciled)
        assertEquals(0.0, okRes.inventoryDeltaUnits, 1e-9)
        assertEquals(0.0, okRes.navDeltaUsd, 1e-6)

        val driftedState = healthyState.copy(inventoryUnits = 0.005)
        val failRes = desk.reconcilePersistentPortfolio(driftedState, listOf(pos), mapOf("BTC/USD" to 90_000.0))
        assertFalse(failRes.reconciled)
        assertTrue(failRes.summary.contains("RECONCILIATION MISMATCH"))
    }

    @Test
    fun shadowIntervalEvaluation_recordsDecisionWithoutOrdersOrSyntheticTrades() {
        val desk = QuantitativeDeskEngine()
        val candles = desk.generateFallbackCandles("BTC/USD", 32)
        val book = desk.buildFallbackBook("BTC/USD", candles.last().close)
        val state = DeskRiskState(userId = "u1", executionMode = "SHADOW")
        val record = desk.evaluateShadowInterval(
            userId = "u1",
            riskState = state,
            candles = candles,
            book = book,
            openPositions = emptyList(),
            feeTier = KrakenFeeTier.TIER_1,
            preferMakerLimit = true,
            intervalKey = "2026-12-17T10:00",
            feedSource = "KRAKEN_WS_V2",
        )
        assertEquals("SHADOW", record.mode)
        assertEquals("BTC/USD", record.symbol)
        assertEquals("2026-12-17T10:00", record.intervalKey)
        assertEquals("KRAKEN_WS_V2", record.feedSource)
        assertTrue(record.decision in setOf("FLAT", "SIGNAL_REJECTED", "SIGNAL_ADMITTED_NO_ORDER", "SHADOW_PROTECTIVE_EXIT"))
    }

    @Test
    fun campaign3MatchedNullSimulations_distinguishesRealEdgeFromNegativeSeries() {
        val cert = CertificationEngine()
        val strongPositive = List(120) { if (it % 4 == 0) -0.8 else 1.4 }
        val pGood = cert.runMatchedNullSimulations(strongPositive, iterations = 10_000)
        assertTrue("Strong positive edge should beat matched-null (p=$pGood)", pGood < 0.05)

        val negativeSeries = List(120) { if (it % 4 == 0) 0.5 else -1.2 }
        val pBad = cert.runMatchedNullSimulations(negativeSeries, iterations = 10_000)
        assertEquals(1.0, pBad, 1e-9)
    }

    @Test
    fun aegis22Gates_enforcesAll22UniqueGatesAndUtcBlackoutWithProtectiveExitExemption() {
        val desk = QuantitativeDeskEngine()
        val book = MarketMicrostructure(
            symbol = "BTC/USD",
            venue = "KRAKEN WS v2",
            isLiveVenueFeed = true,
            bid = 90_000.0,
            ask = 90_010.0,
            bids = listOf(OrderBookLevel(90_000.0, 2.0)),
            asks = listOf(OrderBookLevel(90_010.0, 2.0)),
            dataAgeMs = 150L,
            provenanceHash = desk.sha256Hex("G22_TEST"),
        )
        val state = DeskRiskState(
            id = "paper_main",
            userId = "u1",
            equityUsd = 2000.0,
            peakEquityUsd = 2000.0,
            freeCashUsd = 2000.0,
            systemStatus = SystemStatus.RUNNING.name,
            executionMode = "PAPER",
        )
        val entryProposal = TradeProposal(
            proposalId = "p22",
            traceId = "t22",
            agentId = "ALPHA_FLOW",
            strategyId = "MAMBA_5M_V1",
            symbol = "BTC/USD",
            direction = "LONG",
            orderType = OrderType.LIMIT,
            entryPrice = 90_000.0,
            stopLossPrice = 89_500.0,
            takeProfitPrice = 91_500.0,
            expectedGrossAlphaBps = 240.0,
            calibratedConfidence = 0.85,
        )
        val midas = MidasAssessment("m22", true, null, 8.0, 0.5, 0.1, 0.05, 0.02, 0.01, 0.0, 0.0, 0.0, 0.1, 7.22, 0.12)

        // 14:00 UTC -> outside blackout -> all 22 unique gates PASS
        val calOpen = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            set(2026, java.util.Calendar.DECEMBER, 29, 14, 0, 0)
        }
        val passAudit = com.example.engine.ReleaseVerificationEngine.evaluateAll22AegisGates(
            state = state,
            proposal = entryProposal,
            midas = midas,
            book = book,
            qty = 0.003,
            nowEpochMs = calOpen.timeInMillis,
            enforceUtcBlackout = true,
        )
        assertEquals(22, passAudit.gates.map { it.code }.toSet().size)
        assertTrue("Expected all 22 gates to pass outside blackout; blocked by ${passAudit.blockingGateCode}", passAudit.all22Passed)

        // Oversized qty (0.005 -> $6.15 cost-inclusive risk > $5.00 cap) must be rejected by G12
        val oversizedAudit = com.example.engine.ReleaseVerificationEngine.evaluateAll22AegisGates(
            state = state,
            proposal = entryProposal,
            midas = midas,
            book = book,
            qty = 0.005,
            nowEpochMs = calOpen.timeInMillis,
            enforceUtcBlackout = true,
        )
        assertFalse(oversizedAudit.all22Passed)
        assertEquals("G12", oversizedAudit.blockingGateCode)

        // 22:30 UTC -> inside blackout -> new entry blocked by G20
        val calBlackout = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            set(2026, java.util.Calendar.DECEMBER, 29, 22, 30, 0)
        }
        val blockedAudit = com.example.engine.ReleaseVerificationEngine.evaluateAll22AegisGates(
            state = state,
            proposal = entryProposal,
            midas = midas,
            book = book,
            qty = 0.003,
            nowEpochMs = calBlackout.timeInMillis,
            enforceUtcBlackout = true,
        )
        assertFalse(blockedAudit.all22Passed)
        assertTrue(blockedAudit.utcBlackoutActive)
        assertEquals("G20", blockedAudit.blockingGateCode)

        // Protective exit during 22:30 UTC blackout remains ALLOWED
        val exitAudit = com.example.engine.ReleaseVerificationEngine.evaluateAll22AegisGates(
            state = state,
            proposal = entryProposal.copy(protectiveExit = true, direction = "EXIT"),
            midas = midas,
            book = book,
            qty = 0.005,
            nowEpochMs = calBlackout.timeInMillis,
            enforceUtcBlackout = true,
        )
        assertTrue("Protective exit must bypass entry-only UTC blackout", exitAudit.all22Passed)
    }

    @Test
    fun releaseVerificationSuite_matchesAllFourScenariosAtTwoFeeLevelsAndPr221Guard() {
        val snap = com.example.engine.ReleaseVerificationEngine.runReleaseVerificationSuite(hasLiveMarketFeed = true)
        assertTrue("All 4 scenarios x 2 fee levels and PR #221 guard must pass", snap.allReplayArithmeticPassed)
        assertEquals(4, snap.replayChecks.size)
        assertEquals(7, snap.admissionChecks.size)

        // Exact expected values from Release Verification Report (29 Dec 2026) p. 2
        val target = snap.replayChecks[0]
        assertEquals(2.594, target.net20Bps!!, 1e-6)
        assertEquals(2.188, target.net40Bps!!, 1e-6)

        val reversed = snap.replayChecks[1]
        assertEquals(-0.3002, reversed.net20Bps!!, 1e-6)
        assertEquals(-0.7004, reversed.net40Bps!!, 1e-6)

        val gapped = snap.replayChecks[2]
        assertEquals(-10.38, gapped.net20Bps!!, 1e-6)
        assertEquals(-10.76, gapped.net40Bps!!, 1e-6)

        val partial = snap.replayChecks[3]
        assertNull(partial.net20Bps)
        assertNull(partial.net40Bps)
        assertEquals(0.9, partial.remainingOpenQty, 1e-9)

        // PR #221 Startup Guard rejects 2x leverage or LIVE flags
        assertTrue(com.example.engine.ReleaseVerificationEngine.verifyStartupGuard(1, false, false).passed)
        assertFalse(com.example.engine.ReleaseVerificationEngine.verifyStartupGuard(2, false, false).passed)
        assertFalse(com.example.engine.ReleaseVerificationEngine.verifyStartupGuard(1, true, false).passed)
        assertFalse(com.example.engine.ReleaseVerificationEngine.verifyStartupGuard(1, false, true).passed)
    }

    @Test
    fun dualLedgerContracts_match2000MainAnd250DiagnosticCeilings() {
        val main = com.example.core.LedgerProfile.MAIN_2000
        assertEquals(2000.0, main.startingCapitalUsd, 1e-6)
        assertEquals(5.0, main.maxPerTradeRiskUsd, 1e-6)
        assertEquals(30.0, main.maxDailyLossUsd, 1e-6)
        assertEquals(80.0, main.maxOperationalDrawdownUsd, 1e-6)

        val diag = com.example.core.LedgerProfile.DIAG_250
        assertEquals(250.0, diag.startingCapitalUsd, 1e-6)
        assertEquals(0.625, diag.maxPerTradeRiskUsd, 1e-6)
        assertEquals(3.75, diag.maxDailyLossUsd, 1e-6)
        assertEquals(10.0, diag.maxOperationalDrawdownUsd, 1e-6)
    }

    @Test
    fun vultureExecution_honorsDeterministicReplayClockAndBlocksReplayAttacks() {
        val desk = QuantitativeDeskEngine()
        val historicalNow = 1_700_000_000_000L
        val book = desk.buildFallbackBook("BTC/USD", 90_000.0)
        val state = DeskRiskState(
            userId = "u1",
            equityUsd = 2000.0,
            peakEquityUsd = 2000.0,
            freeCashUsd = 2000.0,
            systemStatus = SystemStatus.RUNNING.name,
        )
        val proposal = TradeProposal(
            proposalId = "hist_1",
            traceId = "tr_hist",
            agentId = "GUARD",
            strategyId = "MAMBA_5M_V1",
            symbol = "BTC/USD",
            direction = "EXIT",
            orderType = OrderType.MARKET,
            entryPrice = book.bid,
            stopLossPrice = book.bid * 0.99,
            takeProfitPrice = book.bid * 1.02,
            expectedGrossAlphaBps = 0.0,
            calibratedConfidence = 1.0,
            protectiveExit = true,
        )
        val midas = MidasAssessment("m_hist", true, null, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.15)
        val (token, _) = desk.authorizeAegis(state, proposal, midas, book, 0.002, nowEpochMs = historicalNow)
        assertNotNull(token)

        // First execution within deterministic historical clock window must FILL
        val firstFill = desk.executeVulture(token!!, book, latencyMs = 15L, nowEpochMs = historicalNow + 2_000L)
        assertEquals(OrderState.FILLED, firstFill.state)

        // Second execution with same token must REJECT (replay protection)
        val replayAttempt = desk.executeVulture(token, book, latencyMs = 15L, nowEpochMs = historicalNow + 3_000L)
        assertEquals(OrderState.REJECTED, replayAttempt.state)

        // Fresh token executed past expiry must REJECT
        val (token2, _) = desk.authorizeAegis(state, proposal, midas, book, 0.002, nowEpochMs = historicalNow)
        val expiredAttempt = desk.executeVulture(token2!!, book, latencyMs = 15L, nowEpochMs = historicalNow + 60_000L)
        assertEquals(OrderState.REJECTED, expiredAttempt.state)
    }

    @Test
    fun krakenMarketClient_rejectsUnvalidatedLiveOrdersUnderSafetyEnvelope() {
        val client = com.example.engine.KrakenMarketClient()
        val res = kotlinx.coroutines.runBlocking {
            client.placeLiveSpotOrder(
                apiKey = "dummy_key",
                apiSecretBase64 = "ZHVtbXlfc2VjcmV0",
                pair = "BTC/USD",
                side = "buy",
                volume = 0.0001,
                validateOnly = false,
            )
        }
        assertTrue("LIVE orders must be rejected when LIVE_TRADING_ENABLED=false", res.isFailure)
        assertTrue(res.exceptionOrNull()?.message.orEmpty().contains("LIVE_EXECUTION_LOCKED"))
    }

    @Test
    fun hftQuantStackEngine_evaluatesAllSevenInstitutionalModulesDeterministically() {
        val desk = QuantitativeDeskEngine()
        val candles = desk.generateFallbackCandles("BTC/USD", 48)
        val book = desk.buildFallbackBook("BTC/USD", candles.last().close).copy(isLiveVenueFeed = true)
        val intel = desk.analyzeMicrostructure(candles, book)
        val regime = desk.classifyRegime(candles)
        val riskState = DeskRiskState(
            id = "paper_main",
            userId = "u1",
            equityUsd = 2000.0,
            peakEquityUsd = 2000.0,
            freeCashUsd = 1400.0,
            inventoryUnits = 0.006,
            openPositionsCount = 1,
        )
        val openPos = listOf(
            PaperPosition(
                positionId = "pos_hft_1",
                symbol = "BTC/USD",
                strategyId = "MAMBA_5M_V1",
                agentId = "MAMBA",
                qty = 0.006,
                entryPrice = book.mid,
                entryFeeUsd = 2.0,
                stopLossPrice = book.mid * 0.99,
                takeProfitPrice = book.mid * 1.03,
                trailingHighPrice = book.mid,
            )
        )

        val snapshot = com.example.engine.HftQuantStackEngine.evaluateStack(
            symbol = "BTC/USD",
            candles = candles,
            book = book,
            microIntel = intel,
            regime = regime,
            riskState = riskState,
            openPositions = openPos,
            activeProfile = com.example.core.LedgerProfile.MAIN_2000,
            feeTier = KrakenFeeTier.TIER_1,
            aegisAudit = null,
            wsConnected = true,
            wsSequenceId = 42L,
            syncedSymbolsCount = 3,
            crossedBookQuarantines = 0,
            latencyPercentiles = Triple(18L, 42L, 71L),
            nowEpochMs = 1_750_000_000_000L,
        )

        assertTrue(snapshot.paperOnlyVerified)
        // 1. Hummingbot Avellaneda-Stoikov: positive long inventory shifts reservation price below mid
        assertTrue(snapshot.hummingbotQuote.inventorySkewRatio > 0.0)
        assertTrue(snapshot.hummingbotQuote.reservationPrice < snapshot.hummingbotQuote.midPrice)
        assertTrue(snapshot.hummingbotQuote.optimalBid < snapshot.hummingbotQuote.optimalAsk)

        // 2. Qlib causal Alpha158 factors: 6 factors bounded in [-3, +3]
        assertEquals(6, snapshot.qlibFactors.factors.size)
        assertTrue(snapshot.qlibFactors.causalZeroLookahead)
        assertTrue(snapshot.qlibFactors.factors.all { it.zScore in -3.0..3.0 })

        // 3. TradingAgents debate: Bull + Bear == 100%, strictly advisory
        assertEquals(4, snapshot.tradingAgents.analysts.size)
        assertEquals(100, snapshot.tradingAgents.bullConvictionPct + snapshot.tradingAgents.bearConvictionPct)
        assertTrue(snapshot.tradingAgents.advisoryOnly)

        // 4. NautilusTrader L2 health & depth-walking fill simulator
        assertTrue(snapshot.nautilusHealth.bookNonCrossed)
        assertEquals(42L, snapshot.nautilusHealth.sequenceId)
        assertTrue(snapshot.nautilusHealth.simulatedFill.vwapFillPrice >= book.ask)
        assertTrue(snapshot.nautilusHealth.simulatedFill.estimatedFeeUsd > 0.0)
        assertTrue(snapshot.nautilusHealth.simulatedFill.fullyFilled)

        // 5. LEAN 5-stage pipeline
        assertEquals(5, snapshot.leanPipeline.size)

        // 6. Freqtrade dry-run monitor & causal closed-bar backtester
        assertTrue(snapshot.freqtradeMonitor.dryRunOnly)
        assertEquals(48, snapshot.freqtradeMonitor.backtest.barsEvaluated)
        assertTrue(snapshot.freqtradeMonitor.backtest.netReturnPct <= snapshot.freqtradeMonitor.backtest.grossReturnPct + 1e-9)

        // 7. Alpaca MCP read-only bridge & live JSON-RPC payloads
        assertTrue(snapshot.alpacaMcp.readOnlyEnforced)
        assertTrue(snapshot.alpacaMcp.liveOrderSigningDisabled)
        assertEquals(6, snapshot.alpacaMcp.tools.size)
        assertTrue(snapshot.alpacaMcp.tools.all { it.jsonResponse.contains("\"jsonrpc\":\"2.0\"") })
        assertTrue(snapshot.alpacaMcp.serializedSnapshot.contains("MCP_BRIDGE=READ_ONLY"))
    }
}

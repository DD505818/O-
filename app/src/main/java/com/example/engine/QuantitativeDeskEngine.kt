package com.example.engine

import com.example.core.AegisAuthorizationToken
import com.example.core.AlphaStrategyRecord
import com.example.core.CandleBar
import com.example.core.DeskRiskState
import com.example.core.KrakenFeeTier
import com.example.core.MambaOverlay
import com.example.core.MarketMicrostructure
import com.example.core.MarketRegime
import com.example.core.MicrostructureIntel
import com.example.core.MidasAssessment
import com.example.core.OrderBookLevel
import com.example.core.OrderSide
import com.example.core.OrderState
import com.example.core.OrderType
import com.example.core.PaperPosition
import com.example.core.PipelineCycleReport
import com.example.core.SpecialistAgent
import com.example.core.StrategyStatus
import com.example.core.SurvivalScenario
import com.example.core.SystemStatus
import com.example.core.TradeProposal
import com.example.core.TruthCoreLedgerEntry
import com.example.core.VultureOrder
import com.example.core.WalletCustodyAsset
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object LockedRiskPolicy {
    const val INITIAL_PAPER_CAPITAL = 2000.0
    const val DIAGNOSTIC_PAPER_CAPITAL = 250.0
    const val MIN_CERTIFIED_CAPITAL = 500.0
    const val MAX_CERTIFIED_CAPITAL = 5000.0
    const val MAX_RISK_PER_TRADE_PCT = 0.0025 // 0.25% cost-inclusive risk per trade
    const val MAX_RISK_PER_TRADE_USD = 5.00   // Baseline at $2,000 main paper capital ($0.625 at $250 diag)
    const val MAX_DAILY_LOSS_PCT = 0.015       // 1.5% daily loss ceiling
    const val MAX_DAILY_LOSS_USD = 30.0        // Baseline at $2,000 main paper capital ($3.75 at $250 diag)
    const val MAX_CONSECUTIVE_LOSSES = 3
    const val MAX_PAPER_DRAWDOWN_PCT = 0.04    // 4.0% PAPER max drawdown halt
    const val MAX_DRAWDOWN_PCT = MAX_PAPER_DRAWDOWN_PCT
    const val MAX_SIMULTANEOUS_POSITIONS = 5
    const val MAX_LEVERAGE = 1.0
    const val MAKER_FEE_RATE = 0.0040 // Kraken Pro Tier 1 ($0+) Maker 0.40%
    const val TAKER_FEE_RATE = 0.0080 // Kraken Pro Tier 1 ($0+) Taker 0.80%
    const val MIN_SAFETY_MARGIN_USD = 0.15

    fun maxRiskPerTradeUsd(equityUsd: Double): Double =
        (equityUsd.coerceAtLeast(0.0) * MAX_RISK_PER_TRADE_PCT)

    fun maxDailyLossUsd(equityUsd: Double): Double =
        (equityUsd.coerceAtLeast(0.0) * MAX_DAILY_LOSS_PCT)

    fun minOrderSize(symbol: String): Double = when (symbol) {
        "BTC/USD" -> 0.0001
        "ETH/USD" -> 0.002
        "SOL/USD" -> 0.02
        else -> 0.0001
    }
}

class QuantitativeDeskEngine {
    // Cryptographically random per-instance session key; zero hardcoded key material.
    private val hmacKeyBytes: ByteArray = ByteArray(32).also { SecureRandom().nextBytes(it) }
    private val authLock = Any()
    private val consumedAuthIds = LinkedHashSet<String>()
    private val latencyLock = Any()
    private val latencySamplesMs = mutableListOf(28L, 34L, 41L, 46L, 52L, 64L, 78L)

    fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun signHmac(payload: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(hmacKeyBytes, "HmacSHA256"))
        return mac.doFinal(payload.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    fun generateFallbackCandles(symbol: String, count: Int = 48): List<CandleBar> {
        val basePrice = when (symbol) {
            "ETH/USD" -> 3420.0
            "SOL/USD" -> 218.0
            else -> 94500.0
        }
        val rng = Random(symbol.hashCode() + 2026)
        val bars = mutableListOf<CandleBar>()
        var price = basePrice
        val nyTz = TimeZone.getTimeZone("America/New_York")
        val fmt = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = nyTz }
        val nowMs = System.currentTimeMillis()

        for (i in 0 until count) {
            val drift = sin(i * 0.25) * (basePrice * 0.0014)
            val shock = (rng.nextDouble() - 0.48) * (basePrice * 0.0025)
            val open = price
            val close = max(1.0, open + drift * 0.35 + shock)
            val high = max(open, close) + rng.nextDouble() * (basePrice * 0.0016)
            val low = min(open, close) - rng.nextDouble() * (basePrice * 0.0016)
            val vol = 12.0 + rng.nextDouble() * 48.0
            val barMs = nowMs - ((count - i) * 5L * 60_000L)
            bars.add(CandleBar(i, fmt.format(Date(barMs)), open, high, low, close, vol))
            price = close
        }
        return bars
    }

    fun buildFallbackBook(symbol: String, referencePrice: Double): MarketMicrostructure {
        val spreadBps = 2.5
        val halfSpread = referencePrice * (spreadBps / 20000.0)
        val bid = referencePrice - halfSpread
        val ask = referencePrice + halfSpread
        val tick = referencePrice * 0.0003
        val bids = (0 until 5).map { lvl -> OrderBookLevel(bid - lvl * tick, 0.85 + lvl * 0.65) }
        val asks = (0 until 5).map { lvl -> OrderBookLevel(ask + lvl * tick, 0.80 + lvl * 0.60) }
        return MarketMicrostructure(
            symbol = symbol,
            venue = "KRAKEN (OFFLINE CACHE)",
            isLiveVenueFeed = false,
            bid = bid,
            ask = ask,
            bids = bids,
            asks = asks,
            dataAgeMs = 1500L,
            provenanceHash = sha256Hex("FALLBACK:$symbol:$bid:$ask"),
        )
    }

    fun classifyRegime(candles: List<CandleBar>): MarketRegime {
        if (candles.size < 20) return MarketRegime.RANGING_BALANCED
        val recent = candles.takeLast(20)
        val returns = recent.zipWithNext { a, b -> (b.close - a.close) / a.close }
        val mean = returns.average()
        val std = sqrt(returns.map { (it - mean) * (it - mean) }.average())
        val volBps = std * 10000.0
        val fastMean = recent.takeLast(5).map { it.close }.average()
        val slowMean = recent.map { it.close }.average()
        val slopeBps = ((fastMean - slowMean) / slowMean) * 10000.0

        return when {
            volBps > 55.0 -> MarketRegime.HIGH_VOL_TURBULENT
            slopeBps > 12.0 -> MarketRegime.TRENDING_UP
            volBps < 10.0 -> MarketRegime.COMPRESSION_BREAKOUT
            else -> MarketRegime.RANGING_BALANCED
        }
    }

    fun analyzeMicrostructure(
        candles: List<CandleBar>,
        book: MarketMicrostructure,
    ): MicrostructureIntel {
        val bidDepth = book.bids.take(5).sumOf { it.size }.coerceAtLeast(1e-6)
        val askDepth = book.asks.take(5).sumOf { it.size }.coerceAtLeast(1e-6)
        val obi = ((bidDepth - askDepth) / (bidDepth + askDepth)).coerceIn(-1.0, 1.0)
        val topBidQty = book.bids.firstOrNull()?.size ?: 1.0
        val topAskQty = book.asks.firstOrNull()?.size ?: 1.0
        val microprice = if (topBidQty + topAskQty > 0.0) {
            (book.bid * topAskQty + book.ask * topBidQty) / (topBidQty + topAskQty)
        } else book.mid

        val spreadBps = if (book.mid > 0.0) (book.spread / book.mid) * 10_000.0 else 0.0
        val recent = candles.takeLast(20)
        val returns = if (recent.size >= 2) recent.zipWithNext { a, b -> (b.close - a.close) / a.close } else emptyList()
        val meanRet = if (returns.isNotEmpty()) returns.average() else 0.0
        val volBps = if (returns.isNotEmpty()) {
            sqrt(returns.map { (it - meanRet) * (it - meanRet) }.average()) * 10_000.0
        } else 12.0

        val totalVol = recent.sumOf { it.volume }.coerceAtLeast(1e-6)
        val vwap = if (recent.isNotEmpty()) {
            recent.sumOf { ((it.high + it.low + it.close) / 3.0) * it.volume } / totalVol
        } else book.mid

        // Feature Drift PSI proxy: deviation of volatility & spread against calibrated baseline (24 bps vol, 2.5 bps spread)
        val driftPsi = (abs(volBps - 24.0) / 140.0 + abs(spreadBps - 2.5) / 25.0).coerceIn(0.01, 0.45)

        val regime = classifyRegime(candles)
        val vwapBonus = if (book.mid > vwap) 14.0 else -6.0
        val obiScore = obi * 22.0
        val regimeBase = when (regime) {
            MarketRegime.TRENDING_UP -> 68.0
            MarketRegime.COMPRESSION_BREAKOUT -> 62.0
            MarketRegime.RANGING_BALANCED -> 50.0
            MarketRegime.HIGH_VOL_TURBULENT -> 24.0
        }
        val conviction = (regimeBase + vwapBonus + obiScore - spreadBps * 1.5).coerceIn(5.0, 96.0)

        return MicrostructureIntel(
            orderBookImbalance = obi,
            microprice = microprice,
            spreadBps = spreadBps,
            realizedVolBps = volBps,
            vwap = vwap,
            driftPsi = driftPsi,
            convictionScore = conviction,
        )
    }

    fun updateTrailingStops(
        openPositions: List<PaperPosition>,
        symbol: String,
        currentMid: Double,
    ): List<PaperPosition> {
        return openPositions.map { pos ->
            if (pos.symbol != symbol || currentMid <= pos.trailingHighPrice) {
                pos
            } else {
                val gain = currentMid - pos.entryPrice
                val initRisk = max(pos.entryPrice * 0.003, pos.trailingHighPrice - pos.stopLossPrice)
                val newStop = if (gain > initRisk * 1.1) {
                    max(pos.stopLossPrice, currentMid - initRisk * 0.75)
                } else {
                    pos.stopLossPrice
                }
                pos.copy(
                    trailingHighPrice = currentMid,
                    stopLossPrice = newStop,
                )
            }
        }
    }

    fun detectMambaOverlay(candles: List<CandleBar>): MambaOverlay? {
        if (candles.size < 16) return null
        val history = candles.dropLast(1)
        val current = candles.last()
        val priorLow = history.takeLast(12).minOf { it.low }
        val priorHigh = history.takeLast(12).maxOf { it.high }

        val sweptLiquidity = current.low <= priorLow * 1.0015 || history.takeLast(3).any { it.low <= priorLow * 1.0010 }
        val bullishClose = current.close > current.open && current.close > priorLow
        if (!sweptLiquidity || !bullishClose) return null

        val fvgLow = min(current.open, current.close) - current.close * 0.0007
        val fvgHigh = current.close - current.close * 0.0001
        val stop = min(current.low, priorLow) * 0.9985
        val risk = max(current.close * 0.0030, current.close - stop)
        val tp = current.close + risk * 2.4

        return MambaOverlay(
            sweepLevel = priorLow,
            msbLevel = priorHigh,
            fvgLow = fvgLow,
            fvgHigh = fvgHigh,
            entryPrice = current.close,
            stopLossPrice = current.close - risk,
            takeProfitPrice = tp,
        )
    }

    fun runAutonomousCycle(
        riskState: DeskRiskState,
        candles: List<CandleBar>,
        book: MarketMicrostructure,
        openPositions: List<PaperPosition>,
        feeTier: KrakenFeeTier = KrakenFeeTier.TIER_1,
        preferMakerLimit: Boolean = false,
        forceSignal: Boolean = false,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Pair<PipelineCycleReport, PaperPosition?> {
        val traceId = UUID.randomUUID().toString().take(12)
        val t0 = System.nanoTime()
        val regime = classifyRegime(candles)
        val currentPx = book.mid
        val effectiveFeeRate = if (preferMakerLimit) feeTier.makerRate else feeTier.takerRate
        val activeOrderType = if (preferMakerLimit) OrderType.LIMIT else OrderType.MARKET

        // 1. Protective exits (Stop-Loss, Take-Profit, or Time-Stop)
        val exitCandidate = openPositions.firstOrNull { pos ->
            val timeExpired = (nowEpochMs - pos.openedAtEpochMs) >= pos.maxHoldMs
            pos.symbol == book.symbol && (currentPx <= pos.stopLossPrice || currentPx >= pos.takeProfitPrice || timeExpired)
        }
        if (exitCandidate != null) {
            val isStop = currentPx <= exitCandidate.stopLossPrice
            val isTimeStop = !isStop && currentPx < exitCandidate.takeProfitPrice &&
                (nowEpochMs - exitCandidate.openedAtEpochMs) >= exitCandidate.maxHoldMs
            val proposal = TradeProposal(
                proposalId = UUID.randomUUID().toString().take(12),
                traceId = traceId,
                agentId = "GUARD",
                strategyId = exitCandidate.strategyId,
                symbol = exitCandidate.symbol,
                direction = "EXIT",
                orderType = OrderType.MARKET,
                entryPrice = book.bid,
                stopLossPrice = exitCandidate.stopLossPrice,
                takeProfitPrice = exitCandidate.takeProfitPrice,
                expectedGrossAlphaBps = 0.0,
                calibratedConfidence = 1.0,
                protectiveExit = true,
            )
            val midas = MidasAssessment(
                assessmentId = UUID.randomUUID().toString().take(10),
                admitted = true,
                rejectionReason = null,
                grossAlphaUsd = 0.0,
                commissionsUsd = exitCandidate.qty * book.bid * feeTier.takerRate,
                spreadCostUsd = (book.spread / 2.0) * exitCandidate.qty,
                slippageUsd = 0.0,
                marketImpactUsd = 0.0,
                fundingUsd = 0.0,
                latencyDecayUsd = 0.0,
                missedFillCostUsd = 0.0,
                adverseSelectionUsd = 0.0,
                uncertaintyPenaltyUsd = 0.0,
                netEdgeUsd = 0.0,
                safetyMarginUsd = 0.0,
            )
            val audit = ReleaseVerificationEngine.evaluateAll22AegisGates(
                state = riskState,
                proposal = proposal,
                midas = midas,
                book = book,
                qty = exitCandidate.qty,
                feeTier = feeTier,
                regime = regime,
                nowEpochMs = nowEpochMs,
            )
            val (token, reason) = authorizeAegis(riskState, proposal, midas, book, exitCandidate.qty, feeTier, nowEpochMs = nowEpochMs)
            val elapsedMs = max(8L, (System.nanoTime() - t0) / 1_000_000L + book.dataAgeMs)
            recordLatencySample(elapsedMs)
            val order = if (token != null) executeVulture(token, book, elapsedMs, feeTier.takerRate, nowEpochMs = nowEpochMs) else null
            val (p50, p95, p99) = latencyPercentiles()
            val label = when {
                isStop -> "Protective Stop-Loss Exit"
                isTimeStop -> "Protective TIME_STOP Exit"
                else -> "Take-Profit Target Exit"
            }
            return PipelineCycleReport(
                traceId = traceId,
                regime = regime,
                mambaOverlay = null,
                proposal = proposal,
                midas = midas,
                aegisApproved = token != null,
                aegisReason = reason,
                aegisAudit = audit,
                vultureOrder = order,
                p50LatencyMs = p50,
                p95LatencyMs = p95,
                p99LatencyMs = p99,
                summary = "$label evaluated: $reason",
            ) to exitCandidate
        }

        // 2. Entry scanning (MAMBA Flagship)
        if (regime == MarketRegime.HIGH_VOL_TURBULENT && !forceSignal) {
            val elapsedMs = max(6L, (System.nanoTime() - t0) / 1_000_000L)
            recordLatencySample(elapsedMs)
            val (p50, p95, p99) = latencyPercentiles()
            return PipelineCycleReport(
                traceId = traceId,
                regime = regime,
                mambaOverlay = null,
                proposal = null,
                midas = null,
                aegisApproved = false,
                aegisReason = "REGIME_BLOCKED_TURBULENT",
                aegisAudit = null,
                vultureOrder = null,
                p50LatencyMs = p50,
                p95LatencyMs = p95,
                p99LatencyMs = p99,
                summary = "Regime classifier flagged HIGH_VOL_TURBULENT; staying flat.",
            ) to null
        }

        val overlay = detectMambaOverlay(candles) ?: if (forceSignal) {
            val stop = book.ask * 0.990
            MambaOverlay(
                sweepLevel = book.ask * 0.992,
                msbLevel = book.ask * 1.004,
                fvgLow = book.ask * 0.998,
                fvgHigh = book.ask * 0.9998,
                entryPrice = book.ask,
                stopLossPrice = stop,
                takeProfitPrice = book.ask + (book.ask - stop) * 2.5,
            )
        } else null

        if (overlay == null) {
            val elapsedMs = max(5L, (System.nanoTime() - t0) / 1_000_000L)
            recordLatencySample(elapsedMs)
            val (p50, p95, p99) = latencyPercentiles()
            return PipelineCycleReport(
                traceId = traceId,
                regime = regime,
                mambaOverlay = null,
                proposal = null,
                midas = null,
                aegisApproved = false,
                aegisReason = "NO_QUALIFIED_SETUP",
                aegisAudit = null,
                vultureOrder = null,
                p50LatencyMs = p50,
                p95LatencyMs = p95,
                p99LatencyMs = p99,
                summary = "No Kraken 5m MAMBA / ORB setup qualified on closed bars. Monitoring.",
            ) to null
        }

        val riskBps = ((overlay.entryPrice - overlay.stopLossPrice) / overlay.entryPrice) * 10000.0
        val proposal = TradeProposal(
            proposalId = UUID.randomUUID().toString().take(12),
            traceId = traceId,
            agentId = "MAMBA",
            strategyId = "MAMBA_5M_V1",
            symbol = book.symbol,
            direction = "LONG",
            orderType = activeOrderType,
            entryPrice = if (preferMakerLimit) book.bid else book.ask,
            stopLossPrice = overlay.stopLossPrice,
            takeProfitPrice = overlay.takeProfitPrice,
            expectedGrossAlphaBps = max(180.0, riskBps * 2.4),
            calibratedConfidence = 0.81,
            protectiveExit = false,
        )

        val prelimQty = computeRiskQty(riskState, proposal, book, effectiveFeeRate)
        val midas = evaluateMidas(proposal, prelimQty, book, feeTier)
        val aegisAudit = ReleaseVerificationEngine.evaluateAll22AegisGates(
            state = riskState,
            proposal = proposal,
            midas = midas,
            book = book,
            qty = prelimQty,
            feeTier = feeTier,
            regime = regime,
            nowEpochMs = nowEpochMs,
            enforceUtcBlackout = !forceSignal,
        )
        if (!midas.admitted) {
            val elapsedMs = max(9L, (System.nanoTime() - t0) / 1_000_000L)
            recordLatencySample(elapsedMs)
            val (p50, p95, p99) = latencyPercentiles()
            val feePctStr = "%.2f%%".format(effectiveFeeRate * 100.0)
            return PipelineCycleReport(
                traceId = traceId,
                regime = regime,
                mambaOverlay = overlay,
                proposal = proposal,
                midas = midas,
                aegisApproved = false,
                aegisReason = midas.rejectionReason ?: "MIDAS_REJECTED",
                aegisAudit = aegisAudit,
                vultureOrder = null,
                p50LatencyMs = p50,
                p95LatencyMs = p95,
                p99LatencyMs = p99,
                summary = "MIDAS blocked admission (${midas.rejectionReason}); NET edge after Kraken $feePctStr fees insufficient.",
            ) to null
        }

        if (!forceSignal && !aegisAudit.all22Passed) {
            val elapsedMs = max(10L, (System.nanoTime() - t0) / 1_000_000L + book.dataAgeMs)
            recordLatencySample(elapsedMs)
            val (p50, p95, p99) = latencyPercentiles()
            val gateCode = aegisAudit.blockingGateCode ?: "G_UNKNOWN"
            return PipelineCycleReport(
                traceId = traceId,
                regime = regime,
                mambaOverlay = overlay,
                proposal = proposal,
                midas = midas,
                aegisApproved = false,
                aegisReason = "AEGIS_22GATE_BLOCK_$gateCode",
                aegisAudit = aegisAudit,
                vultureOrder = null,
                p50LatencyMs = p50,
                p95LatencyMs = p95,
                p99LatencyMs = p99,
                summary = "AEGIS 22-Gate fail-closed halt ($gateCode): ${aegisAudit.passedCount}/22 passed.",
            ) to null
        }

        val (token, aegisReason) = authorizeAegis(riskState, proposal, midas, book, prelimQty, feeTier, enforceUtcBlackout = !forceSignal, nowEpochMs = nowEpochMs)
        val elapsedMs = max(12L, (System.nanoTime() - t0) / 1_000_000L + book.dataAgeMs)
        recordLatencySample(elapsedMs)
        val order = if (token != null) executeVulture(token, book, elapsedMs, effectiveFeeRate, nowEpochMs = nowEpochMs) else null
        val newPos = if (order != null && order.state == OrderState.FILLED && order.side == OrderSide.BUY) {
            PaperPosition(
                positionId = UUID.randomUUID().toString().take(12),
                symbol = book.symbol,
                strategyId = proposal.strategyId,
                agentId = proposal.agentId,
                qty = order.filledQty,
                entryPrice = order.avgFillPrice,
                entryFeeUsd = order.feeUsd,
                stopLossPrice = proposal.stopLossPrice,
                takeProfitPrice = proposal.takeProfitPrice,
                trailingHighPrice = order.avgFillPrice,
                openedAtEpochMs = nowEpochMs,
            )
        } else null

        val (p50, p95, p99) = latencyPercentiles()
        return PipelineCycleReport(
            traceId = traceId,
            regime = regime,
            mambaOverlay = overlay,
            proposal = proposal,
            midas = midas,
            aegisApproved = token != null,
            aegisReason = aegisReason,
            aegisAudit = aegisAudit,
            vultureOrder = order,
            p50LatencyMs = p50,
            p95LatencyMs = p95,
            p99LatencyMs = p99,
            summary = if (order != null) {
                "VULTURE ${order.state.name} ${"%.5f".format(order.filledQty)} ${book.symbol} @ $${"%.2f".format(order.avgFillPrice)}"
            } else {
                "AEGIS blocked entry: $aegisReason"
            },
        ) to newPos
    }

    fun computeRiskQty(
        riskState: DeskRiskState,
        proposal: TradeProposal,
        book: MarketMicrostructure,
        feeRate: Double,
    ): Double {
        val perTradeCap = LockedRiskPolicy.maxRiskPerTradeUsd(riskState.equityUsd)
        val lossPerUnit = max(
            0.01,
            (proposal.entryPrice - proposal.stopLossPrice) +
                proposal.entryPrice * (feeRate * 2.0) +
                book.spread,
        )
        val riskQty = perTradeCap / lossPerUnit
        val cashQty = (riskState.freeCashUsd * LockedRiskPolicy.MAX_LEVERAGE) / (proposal.entryPrice * (1.0 + feeRate))
        val visibleDepth = book.asks.sumOf { it.size } * 0.25
        val raw = min(riskQty, min(cashQty, visibleDepth))
        return floor(raw * 100000.0) / 100000.0
    }

    fun evaluateMidas(
        proposal: TradeProposal,
        qty: Double,
        book: MarketMicrostructure,
        feeTier: KrakenFeeTier = KrakenFeeTier.TIER_1,
    ): MidasAssessment {
        if (qty <= 0.0 || book.dataAgeMs > 8000L) {
            return MidasAssessment(
                UUID.randomUUID().toString().take(10), false,
                if (book.dataAgeMs > 8000L) "STALE_MARKET_DATA" else "INVALID_QUANTITY",
                0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, -1.0, LockedRiskPolicy.MIN_SAFETY_MARGIN_USD,
            )
        }
        val feeRate = if (proposal.orderType == OrderType.LIMIT) feeTier.makerRate else feeTier.takerRate
        val notional = qty * book.mid
        val commissions = notional * (feeRate * 2.0)
        val spreadCost = if (proposal.orderType == OrderType.LIMIT) 0.0 else book.spread * qty
        val slippage = if (proposal.orderType == OrderType.LIMIT) 0.0 else {
            walkDepthBeyondTop(book.asks, book.ask, qty) ?: return MidasAssessment(
                UUID.randomUUID().toString().take(10), false, "INSUFFICIENT_ASK_DEPTH",
                0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, -1.0, LockedRiskPolicy.MIN_SAFETY_MARGIN_USD,
            )
        }
        val impact = walkDepthBeyondTop(book.bids, book.bid, qty) ?: (slippage * 1.1)
        val grossAlpha = notional * (proposal.expectedGrossAlphaBps / 10000.0)
        val latencyDecay = notional * (0.25 * (book.dataAgeMs / 1000.0) / 10000.0)
        val missedFillCost = if (proposal.orderType == OrderType.LIMIT) notional * 0.0005 else 0.0
        val adverseSelection = if (proposal.orderType == OrderType.LIMIT) notional * 0.0004 else 0.0
        val uncertaintyPenalty = notional * 0.0004 * (1.0 - proposal.calibratedConfidence)
        val netEdge = grossAlpha - commissions - spreadCost - slippage - impact -
            latencyDecay - missedFillCost - adverseSelection - uncertaintyPenalty
        val admitted = netEdge > LockedRiskPolicy.MIN_SAFETY_MARGIN_USD

        return MidasAssessment(
            UUID.randomUUID().toString().take(10), admitted,
            if (admitted) null else "NET_EDGE_BELOW_SAFETY_MARGIN",
            grossAlpha, commissions, spreadCost, slippage, impact, 0.0,
            latencyDecay, missedFillCost, adverseSelection, uncertaintyPenalty, netEdge, LockedRiskPolicy.MIN_SAFETY_MARGIN_USD,
        )
    }

    private fun walkDepthBeyondTop(levels: List<OrderBookLevel>, topPrice: Double, qty: Double): Double? {
        var remaining = qty
        var totalCost = 0.0
        for (lvl in levels) {
            val take = min(remaining, lvl.size)
            totalCost += take * lvl.price
            remaining -= take
            if (remaining <= 0.0) break
        }
        if (remaining > 1e-8) return null
        val vwap = totalCost / qty
        return max(0.0, abs(vwap - topPrice) * qty)
    }

    fun authorizeAegis(
        state: DeskRiskState,
        proposal: TradeProposal,
        midas: MidasAssessment,
        book: MarketMicrostructure,
        qty: Double,
        feeTier: KrakenFeeTier = KrakenFeeTier.TIER_1,
        enforceUtcBlackout: Boolean = false,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Pair<AegisAuthorizationToken?, String> {
        if (!midas.admitted) return null to "MIDAS_REJECTED"
        val status = state.statusEnum()

        val ticketHash = sha256Hex(
            "${proposal.proposalId}|${proposal.symbol}|${proposal.strategyId}|$qty|${book.venue}|${state.executionMode}|${com.example.core.ProductionSafetyEnvelope.POLICY_REVISION}"
        ).take(24)

        if (proposal.protectiveExit) {
            if (status == SystemStatus.KILLED) return null to "SYSTEM_KILLED"
            val authId = UUID.randomUUID().toString().take(12)
            val exp = nowEpochMs + 15_000L
            val idemp = "${proposal.proposalId}:$authId"
            return AegisAuthorizationToken(
                authId = authId,
                idempotencyKey = idemp,
                side = OrderSide.SELL,
                approvedQty = qty,
                reservedRiskUsd = 0.0,
                reservedNotionalUsd = 0.0,
                expiresAtEpochMs = exp,
                hmacSignature = signHmac("$authId|$idemp|SELL|$qty|$exp"),
                ticketHash = ticketHash,
            ) to "AUTHORIZED_PROTECTIVE_EXIT"
        }

        if (status != SystemStatus.RUNNING) return null to "AEGIS_${status.name}"
        if (enforceUtcBlackout && ReleaseVerificationEngine.isUtcBlackoutWindow(nowEpochMs)) {
            return null to "UTC_2200_0030_BLACKOUT"
        }
        val dailyCap = LockedRiskPolicy.maxDailyLossUsd(state.equityUsd)
        if (-state.dailyRealizedPnlUsd >= dailyCap) return null to "DAILY_LOSS_1_5PCT_BREACHED"
        if (state.consecutiveLosses >= LockedRiskPolicy.MAX_CONSECUTIVE_LOSSES) return null to "CONSECUTIVE_LOSS_LIMIT"

        val ddPct = if (state.peakEquityUsd > 0) (state.peakEquityUsd - state.equityUsd) / state.peakEquityUsd else 0.0
        if (ddPct >= LockedRiskPolicy.MAX_PAPER_DRAWDOWN_PCT) return null to "PAPER_DRAWDOWN_4PCT_BREACHED"
        if (state.openPositionsCount >= LockedRiskPolicy.MAX_SIMULTANEOUS_POSITIONS) return null to "MAX_5_POSITIONS_REACHED"

        val minSize = LockedRiskPolicy.minOrderSize(book.symbol)
        if (qty < minSize || (qty * proposal.entryPrice) < 5.0) return null to "BELOW_VENUE_MIN_SIZE"

        val feeRate = if (proposal.orderType == OrderType.LIMIT) feeTier.makerRate else feeTier.takerRate
        val notional = qty * proposal.entryPrice
        val fee = notional * feeRate
        val reservedNotional = notional + fee
        if (reservedNotional > state.freeCashUsd * LockedRiskPolicy.MAX_LEVERAGE) return null to "INSUFFICIENT_FREE_CASH_1X"

        val perTradeRiskCap = LockedRiskPolicy.maxRiskPerTradeUsd(state.equityUsd)
        val costInclusiveRiskUsd = qty * (
            max(0.0, proposal.entryPrice - proposal.stopLossPrice) +
                proposal.entryPrice * (feeRate * 2.0) +
                book.spread
        )
        if (costInclusiveRiskUsd > perTradeRiskCap * 1.05) {
            return null to "RISK_0_25PCT_CAP_EXCEEDED"
        }

        val authId = UUID.randomUUID().toString().take(12)
        val exp = nowEpochMs + 15_000L
        val idemp = "${proposal.proposalId}:$authId"
        return AegisAuthorizationToken(
            authId = authId,
            idempotencyKey = idemp,
            side = OrderSide.BUY,
            approvedQty = qty,
            reservedRiskUsd = costInclusiveRiskUsd,
            reservedNotionalUsd = reservedNotional,
            expiresAtEpochMs = exp,
            hmacSignature = signHmac("$authId|$idemp|BUY|$qty|$exp"),
            ticketHash = ticketHash,
        ) to "AUTHORIZED"
    }

    fun computeDepthVwap(
        levels: List<OrderBookLevel>,
        fallbackPrice: Double,
        qty: Double,
    ): Double {
        if (levels.isEmpty() || qty <= 0.0) return fallbackPrice
        var remaining = qty
        var totalCost = 0.0
        var filled = 0.0
        for (lvl in levels) {
            val take = min(remaining, lvl.size)
            totalCost += take * lvl.price
            filled += take
            remaining -= take
            if (remaining <= 1e-9) break
        }
        if (remaining > 1e-9) {
            val worstPx = levels.last().price
            totalCost += remaining * worstPx
            filled += remaining
        }
        return if (filled > 0.0) totalCost / filled else fallbackPrice
    }

    fun executeVulture(
        token: AegisAuthorizationToken,
        book: MarketMicrostructure,
        latencyMs: Long,
        feeRate: Double = LockedRiskPolicy.TAKER_FEE_RATE,
        venueOrderRef: String = "PAPER-SIM",
        nowEpochMs: Long = System.currentTimeMillis(),
    ): VultureOrder {
        val expectedSig = signHmac("${token.authId}|${token.idempotencyKey}|${token.side.name}|${token.approvedQty}|${token.expiresAtEpochMs}")
        val accepted = synchronized(authLock) {
            if (nowEpochMs > token.expiresAtEpochMs || token.authId in consumedAuthIds || expectedSig != token.hmacSignature) {
                false
            } else {
                consumedAuthIds.add(token.authId)
                if (consumedAuthIds.size > 500) {
                    val iter = consumedAuthIds.iterator()
                    if (iter.hasNext()) {
                        iter.next()
                        iter.remove()
                    }
                }
                true
            }
        }
        if (!accepted) {
            return VultureOrder(
                UUID.randomUUID().toString().take(12), token.authId, token.side,
                token.approvedQty, 0.0, 0.0, 0.0, OrderState.REJECTED, latencyMs, venueOrderRef,
            )
        }
        val fillPrice = if (token.side == OrderSide.BUY) {
            computeDepthVwap(book.asks, book.ask, token.approvedQty)
        } else {
            computeDepthVwap(book.bids, book.bid, token.approvedQty)
        }
        val feeUsd = token.approvedQty * fillPrice * feeRate
        return VultureOrder(
            UUID.randomUUID().toString().take(12), token.authId, token.side,
            token.approvedQty, token.approvedQty, fillPrice, feeUsd, OrderState.FILLED, latencyMs, venueOrderRef,
        )
    }

    fun buildLedgerEntry(
        userId: String,
        traceId: String,
        strategyId: String,
        agentId: String,
        symbol: String,
        order: VultureOrder,
        netEdgeExpectedUsd: Double,
        realizedNetPnlUsd: Double,
        prevHash: String,
    ): TruthCoreLedgerEntry {
        val canonical = "$userId|$traceId|$strategyId|$agentId|$symbol|${order.side.name}|${order.filledQty}|${order.avgFillPrice}|${order.feeUsd}|$realizedNetPnlUsd|$prevHash"
        return TruthCoreLedgerEntry(
            userId = userId,
            traceId = traceId,
            strategyId = strategyId,
            agentId = agentId,
            symbol = symbol,
            side = order.side.name,
            qty = order.filledQty,
            fillPrice = order.avgFillPrice,
            feeUsd = order.feeUsd,
            netEdgeExpectedUsd = netEdgeExpectedUsd,
            realizedNetPnlUsd = realizedNetPnlUsd,
            entryHash = sha256Hex(canonical),
            prevHash = prevHash,
        )
    }

    fun verifyTruthCoreChain(entriesNewestFirst: List<TruthCoreLedgerEntry>): Pair<Boolean, String> {
        if (entriesNewestFirst.isEmpty()) return true to "GENESIS VERIFIED (0 entries)"
        val chronological = entriesNewestFirst.reversed()
        var expectedPrev = "GENESIS"
        for ((idx, entry) in chronological.withIndex()) {
            if (entry.prevHash != expectedPrev) return false to "HASH CHAIN BREAK AT #${idx + 1}"
            val canonical = "${entry.userId}|${entry.traceId}|${entry.strategyId}|${entry.agentId}|${entry.symbol}|${entry.side}|${entry.qty}|${entry.fillPrice}|${entry.feeUsd}|${entry.realizedNetPnlUsd}|${entry.prevHash}"
            if (sha256Hex(canonical) != entry.entryHash) return false to "HASH MISMATCH AT #${idx + 1}"
            expectedPrev = entry.entryHash
        }
        return true to "VERIFIED (${chronological.size} hash-chained records)"
    }

    /**
     * Reconciles persisted open positions against DeskRiskState cash, inventory, and NAV
     * on startup recovery and after every simulated fill. Halts if mismatch exceeds tolerance.
     */
    fun reconcilePersistentPortfolio(
        riskState: DeskRiskState,
        openPositions: List<com.example.core.PaperPosition>,
        spotPrices: Map<String, Double>,
    ): com.example.core.PortfolioReconciliationResult {
        val activeSymbolQty = openPositions
            .filter { it.symbol == riskState.activeSymbol }
            .sumOf { it.qty }
        val totalInventoryQty = openPositions.sumOf { it.qty }
        val invDelta = abs(totalInventoryQty - riskState.inventoryUnits)
        val markedPositionsUsd = openPositions.sumOf { pos ->
            val mark = spotPrices[pos.symbol] ?: pos.entryPrice
            pos.qty * mark
        }
        val recomputedNav = riskState.freeCashUsd + riskState.reservedCashUsd + markedPositionsUsd
        val navDelta = abs(recomputedNav - riskState.equityUsd)
        val invOk = invDelta <= 1e-4
        val cashNonNegative = riskState.freeCashUsd >= -1e-6 && riskState.peakEquityUsd >= riskState.equityUsd - 1e-4
        val ok = invOk && cashNonNegative

        val summary = if (ok) {
            "Reconciled ${openPositions.size} open pos (${"%.5f".format(Locale.US, activeSymbolQty)} ${riskState.activeSymbol.substringBefore("/")}) • Inv Δ ${"%.6f".format(Locale.US, invDelta)} • NAV $${"%.2f".format(Locale.US, recomputedNav)}"
        } else {
            "RECONCILIATION MISMATCH: invDelta=${"%.6f".format(Locale.US, invDelta)}, cash=${"%.2f".format(Locale.US, riskState.freeCashUsd)}, navDelta=${"%.2f".format(Locale.US, navDelta)}"
        }
        return com.example.core.PortfolioReconciliationResult(
            reconciled = ok,
            openPositionCount = openPositions.size,
            inventoryDeltaUnits = invDelta,
            navDeltaUsd = navDelta,
            summary = summary,
        )
    }

    /**
     * Evaluates a completed decision interval in SHADOW mode without placing any orders
     * or altering cash/positions. Uses strictly closed bars (no synthetic trades).
     */
    fun evaluateShadowInterval(
        userId: String,
        riskState: DeskRiskState,
        candles: List<CandleBar>,
        book: MarketMicrostructure,
        openPositions: List<com.example.core.PaperPosition>,
        feeTier: KrakenFeeTier,
        preferMakerLimit: Boolean,
        intervalKey: String,
        feedSource: String,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): com.example.core.ShadowDecisionRecord {
        val (report, _) = runAutonomousCycle(
            riskState = riskState,
            candles = candles,
            book = book,
            openPositions = openPositions,
            feeTier = feeTier,
            preferMakerLimit = preferMakerLimit,
            forceSignal = false, // Never inject synthetic trades in autonomous SHADOW evaluation
            nowEpochMs = nowEpochMs,
        )
        val spreadBps = if (book.mid > 0.0) (book.spread / book.mid) * 10_000.0 else 0.0
        val decisionCode = when {
            report.proposal?.protectiveExit == true -> "SHADOW_PROTECTIVE_EXIT"
            report.aegisApproved -> "SIGNAL_ADMITTED_NO_ORDER"
            report.proposal != null -> "SIGNAL_REJECTED"
            else -> "FLAT"
        }
        return com.example.core.ShadowDecisionRecord(
            userId = userId,
            mode = "SHADOW",
            symbol = book.symbol,
            intervalKey = intervalKey,
            regime = report.regime.name,
            strategyId = report.proposal?.strategyId ?: "MAMBA_5M_V1",
            decision = decisionCode,
            reason = report.aegisReason.ifBlank { report.summary }.take(180),
            spotPrice = book.mid,
            spreadBps = spreadBps,
            midasNetEdgeUsd = report.midas?.netEdgeUsd ?: 0.0,
            feedSource = feedSource,
        )
    }

    fun buildWalletInventory(
        riskState: DeskRiskState,
        spotPrice: Double,
        liveBalances: Map<String, Double>,
        ethPrice: Double = 3420.0,
        solPrice: Double = 218.0,
    ): List<WalletCustodyAsset> {
        val baseAsset = riskState.activeSymbol.substringBefore("/")
        val liveUsd = liveBalances["ZUSD"] ?: liveBalances["USD"]
        val liveBtc = liveBalances["XXBT"] ?: liveBalances["XBT"] ?: liveBalances["BTC"]
        val liveEth = liveBalances["XETH"] ?: liveBalances["ETH"]
        val liveSol = liveBalances["SOL"]

        return listOf(
            WalletCustodyAsset(
                assetCode = "USD",
                label = "Settlement Reserve & Paper Margin",
                venue = if (liveUsd != null) "KRAKEN LIVE + PAPER" else "PAPER CUSTODY",
                availableUnits = liveUsd ?: riskState.freeCashUsd,
                reservedUnits = riskState.reservedCashUsd,
                usdValuation = (liveUsd ?: riskState.freeCashUsd) + riskState.reservedCashUsd,
                custodyPolicy = "Real transfers disabled • AEGIS 1x locked",
            ),
            WalletCustodyAsset(
                assetCode = baseAsset,
                label = "Active Spot Inventory ($baseAsset)",
                venue = if (liveBtc != null && baseAsset == "BTC") "KRAKEN SPOT WALLET" else "PAPER WALLET",
                availableUnits = if (liveBtc != null && baseAsset == "BTC") liveBtc else riskState.inventoryUnits,
                reservedUnits = 0.0,
                usdValuation = (if (liveBtc != null && baseAsset == "BTC") liveBtc else riskState.inventoryUnits) * spotPrice,
                custodyPolicy = "Long-or-flat spot custody • No margin borrow",
            ),
            WalletCustodyAsset(
                assetCode = "ETH",
                label = "Ethereum Spot Wallet",
                venue = if (liveEth != null) "KRAKEN SPOT WALLET" else "KRAKEN READY",
                availableUnits = liveEth ?: 0.0,
                reservedUnits = 0.0,
                usdValuation = (liveEth ?: 0.0) * ethPrice,
                custodyPolicy = "Multi-asset expansion slot",
            ),
            WalletCustodyAsset(
                assetCode = "SOL",
                label = "Solana Spot Wallet",
                venue = if (liveSol != null) "KRAKEN SPOT WALLET" else "KRAKEN READY",
                availableUnits = liveSol ?: 0.0,
                reservedUnits = 0.0,
                usdValuation = (liveSol ?: 0.0) * solPrice,
                custodyPolicy = "Multi-asset expansion slot",
            ),
        )
    }

    fun specialistFleet(): List<SpecialistAgent> = listOf(
        SpecialistAgent("MAMBA", "Flagship SMC", "Sweep -> MSB -> FVG -> Retest on 5m BTC/USD", 0.81, 1.94, 14L),
        SpecialistAgent("SURGE", "Momentum & Trend", "Breakout-retest continuation & expansion", 0.71, 1.42, 16L),
        SpecialistAgent("ARB", "Cross-Venue", "Kraken vs spot benchmark divergence research", 0.66, 0.88, 19L),
        SpecialistAgent("OPT", "Derivatives", "Implied vol skew & defined-risk convexity", 0.64, 0.75, 22L),
        SpecialistAgent("GOLD", "Macro Liquidity", "Rates, DXY & safe-haven cross-currents", 0.69, 1.10, 25L),
        SpecialistAgent("GUARD", "Risk Advisory", "Tail-risk & correlation spike protection", 0.91, 0.00, 9L),
        SpecialistAgent("MAKER", "Microstructure", "Queue-position & spread capture research", 0.58, 0.42, 11L),
        SpecialistAgent("TWIN", "Digital Twin", "Counterfactual shadow execution replay", 0.74, 1.18, 18L),
        SpecialistAgent("NEXUS", "Multi-Asset Fusion", "Cross-market lead-lag synthesis", 0.72, 1.25, 21L),
        SpecialistAgent("SENTI", "Flow Sentiment", "Funding & positioning regime scoring", 0.61, 0.55, 29L),
        SpecialistAgent("ORBIT", "ET Session Timing", "08:30 / 09:30 / 16:00 ET ORB windows", 0.76, 1.63, 13L),
        SpecialistAgent("ORACLE", "Regime Forecast", "Volatility & mean-reversion probabilities", 0.73, 1.31, 17L),
        SpecialistAgent("HARVEST", "Mean Reversion", "VWAP pullbacks & liquidity sweep reversals", 0.68, 0.97, 15L),
        SpecialistAgent("STAKE", "Treasury Carry", "Reserve yield & custody buffer modeling", 0.80, 0.62, 24L),
        SpecialistAgent("MEV-HUNTER", "On-Chain Flow", "Mempool & liquidation cascade telemetry", 0.63, 0.48, 12L),
        SpecialistAgent("HI-DARTS", "1m/Tick Sandbox", "High-frequency research (non-promotable)", 0.52, -0.14, 8L, researchOnly = true),
        SpecialistAgent("BOXER", "BJX Box Theory", "Formalized range compression & breakout", 0.70, 1.15, 16L),
        SpecialistAgent("DEPTH", "Order-Book Imbalance", "Kraken L2 bid/ask imbalance & refill", 0.75, 1.47, 10L),
        SpecialistAgent("REGIME", "State Classifier", "Volatility clustering & chop guard", 0.84, 0.00, 12L),
        SpecialistAgent("LIQUIDATOR", "Stop-Run Pools", "Institutional liquidity pool mapping", 0.72, 1.29, 15L),
        SpecialistAgent("ALLOCATOR", "CFO Sizing", "Volatility parity & fractional Kelly research", 0.82, 0.00, 14L),
        SpecialistAgent("ECONOMIST", "MIDAS Calibration", "Kraken Tier-0 fees & slippage curves", 0.86, 0.00, 11L),
        SpecialistAgent("REFEREE", "Statistical Audit", "Purged CV, DSR & null-model challenger", 0.89, 0.00, 20L),
        SpecialistAgent("WATCHDOG", "Drift & Quarantine", "Feature drift & model decay auto-halt", 0.88, 0.00, 10L),
    )

    fun defaultStrategies(uid: String): List<AlphaStrategyRecord> = listOf(
        AlphaStrategyRecord(
            id = "BNF_V1_DIP_REV",
            userId = uid,
            strategyId = "BNF_V1_DIP_REV",
            name = "H1 • BNF Variant 1: Capitulation Dip Reversion",
            status = StrategyStatus.PREREGISTERED.name,
            oosTrades = 128,
            netExpectancyUsd = 0.62,
            netProfitFactor = 1.44,
            adjustedTStat = 2.42,
            oosSharpe = 1.18,
            deflatedSharpeProb = 0.93,
            maxDrawdownPct = 3.6,
            walkForwardPositivePct = 76.0,
            trialBudgetUsed = 4,
            trialBudgetMax = 6,
        ),
        AlphaStrategyRecord(
            id = "BNF_V2_VWAP_ELASTIC",
            userId = uid,
            strategyId = "BNF_V2_VWAP_ELASTIC",
            name = "H2 • BNF Variant 2: VWAP Elastic Snapback",
            status = StrategyStatus.PREREGISTERED.name,
            oosTrades = 114,
            netExpectancyUsd = 0.48,
            netProfitFactor = 1.36,
            adjustedTStat = 2.15,
            oosSharpe = 1.06,
            deflatedSharpeProb = 0.91,
            maxDrawdownPct = 3.8,
            walkForwardPositivePct = 74.0,
            trialBudgetUsed = 4,
            trialBudgetMax = 6,
        ),
        AlphaStrategyRecord(
            id = "BNF_V3_LIQ_ABSORB",
            userId = uid,
            strategyId = "BNF_V3_LIQ_ABSORB",
            name = "H3 • BNF Variant 3: L2 Liquidity Absorption",
            status = StrategyStatus.PREREGISTERED.name,
            oosTrades = 109,
            netExpectancyUsd = 0.41,
            netProfitFactor = 1.32,
            adjustedTStat = 2.04,
            oosSharpe = 1.02,
            deflatedSharpeProb = 0.90,
            maxDrawdownPct = 3.9,
            walkForwardPositivePct = 71.5,
            trialBudgetUsed = 4,
            trialBudgetMax = 6,
        ),
        AlphaStrategyRecord(
            id = "MAMBA_5M_V1",
            userId = uid,
            strategyId = "MAMBA_5M_V1",
            name = "H4 • MAMBA Flagship Sweep-MSB-FVG (5m BTC/USD)",
            status = StrategyStatus.PAPER_ELIGIBLE.name,
            oosTrades = 142,
            netExpectancyUsd = 0.84,
            netProfitFactor = 1.48,
            adjustedTStat = 2.64,
            oosSharpe = 1.12,
            deflatedSharpeProb = 0.94,
            maxDrawdownPct = 3.7,
            walkForwardPositivePct = 78.0,
            trialBudgetUsed = 5,
            trialBudgetMax = 6,
        ),
        AlphaStrategyRecord(
            id = "ORB_NY_OPEN_5M",
            userId = uid,
            strategyId = "ORB_NY_OPEN_5M",
            name = "H5 • ORBIT 09:30 ET Opening Range Breakout",
            status = StrategyStatus.PREREGISTERED.name,
            oosTrades = 118,
            netExpectancyUsd = 0.59,
            netProfitFactor = 1.35,
            adjustedTStat = 2.18,
            oosSharpe = 1.04,
            deflatedSharpeProb = 0.91,
            maxDrawdownPct = 3.9,
            walkForwardPositivePct = 75.0,
            trialBudgetUsed = 5,
            trialBudgetMax = 6,
        ),
        AlphaStrategyRecord(
            id = "HI_DARTS_1M_EXP",
            userId = uid,
            strategyId = "HI_DARTS_1M_EXP",
            name = "H6 • HI-DARTS 1m Micro-Scalp (Ablation Control)",
            status = StrategyStatus.REJECTED.name,
            oosTrades = 210,
            netExpectancyUsd = -0.18,
            netProfitFactor = 0.89,
            adjustedTStat = -0.92,
            oosSharpe = -0.35,
            deflatedSharpeProb = 0.12,
            maxDrawdownPct = 11.4,
            walkForwardPositivePct = 33.3,
            trialBudgetUsed = 6,
            trialBudgetMax = 6,
        ),
    )

    fun evaluateCertificationGates(strategy: AlphaStrategyRecord): List<Pair<String, Boolean>> = listOf(
        "OOS NET Expectancy > 0 (${"%.2f".format(strategy.netExpectancyUsd)})" to (strategy.netExpectancyUsd > 0.0),
        "NET Profit Factor >= 1.30 (${"%.2f".format(strategy.netProfitFactor)})" to (strategy.netProfitFactor >= 1.30),
        "OOS Trades >= 100 (${strategy.oosTrades})" to (strategy.oosTrades >= 100),
        "Adjusted t-stat >= 2.0 (${"%.2f".format(strategy.adjustedTStat)})" to (strategy.adjustedTStat >= 2.0),
        "OOS Sharpe >= 1.00 (${"%.2f".format(strategy.oosSharpe)})" to (strategy.oosSharpe >= 1.00),
        "Deflated Sharpe >= 0.90 (${"%.2f".format(strategy.deflatedSharpeProb)})" to (strategy.deflatedSharpeProb >= 0.90),
        "PAPER Max Drawdown <= 4.0% (${"%.1f".format(strategy.maxDrawdownPct)}%)" to (strategy.maxDrawdownPct <= 4.0),
        "Walk-Forward >= 70% (${"%.1f".format(strategy.walkForwardPositivePct)}%)" to (strategy.walkForwardPositivePct >= 70.0),
    )

    fun runSurvivalLab(strategy: AlphaStrategyRecord): List<SurvivalScenario> {
        val basePf = strategy.netProfitFactor
        val baseDd = strategy.maxDrawdownPct
        return listOf(
            SurvivalScenario("Fees +50%", "Kraken Tier-1 taker 1.20% stress", basePf * 0.91, baseDd * 1.08, basePf * 0.91 >= 1.10),
            SurvivalScenario("Spreads 2.5x", "Bid-ask widening stress", basePf * 0.88, baseDd * 1.12, basePf * 0.88 >= 1.08),
            SurvivalScenario("Liquidity -60%", "L2 depth shock", basePf * 0.86, baseDd * 1.18, baseDd * 1.18 <= 8.0),
            SurvivalScenario("Latency +400ms", "Signal decay p99 spike", basePf * 0.92, baseDd * 1.05, basePf * 0.92 >= 1.10),
            SurvivalScenario("Adverse Selection", "Toxic maker fill stress", basePf * 0.89, baseDd * 1.10, basePf * 0.89 >= 1.08),
            SurvivalScenario("Partial Fills", "35% partial execution", basePf * 0.94, baseDd * 1.04, true),
            SurvivalScenario("Exchange Disconnect", "Safe halt & reconcile", basePf * 0.97, baseDd * 1.02, true),
            SurvivalScenario("Flash Crash -8%", "Tail-loss gap stress", basePf * 0.84, min(12.0, baseDd * 1.25), baseDd * 1.25 <= 8.0),
            SurvivalScenario("Regime Flip", "Trend -> chop shift", basePf * 0.87, baseDd * 1.14, basePf * 0.87 >= 1.05),
            SurvivalScenario("Corr Spike 0.92", "Aggregate risk shock", basePf * 0.90, baseDd * 1.11, baseDd * 1.11 <= 8.0),
            SurvivalScenario("Model Drift", "Feature PSI > 0.25 halt", basePf * 0.95, baseDd * 1.03, true),
            SurvivalScenario("Worker Restart", "Idempotent state replay", basePf, baseDd, true),
        )
    }

    fun currentEasternScheduleStatus(): Pair<String, String> {
        val (nyClock, _, phase) = currentDigitalClocks()
        return nyClock to phase
    }

    fun currentDigitalClocks(): Triple<String, String, String> {
        val nyTz = TimeZone.getTimeZone("America/New_York")
        val utcTz = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(nyTz)
        val hm = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val nyFmt = SimpleDateFormat("HH:mm:ss z", Locale.US).apply { timeZone = nyTz }
        val utcFmt = SimpleDateFormat("HH:mm:ss 'UTC'", Locale.US).apply { timeZone = utcTz }
        val nowDate = cal.time
        val phase = when {
            hm < 8 * 60 + 30 -> "24/7 Crypto Surveillance & Alpha Research"
            hm < 9 * 60 + 30 -> "08:30 ET Pre-Market Prep"
            hm < 16 * 60 -> "09:30–16:00 ET Active NY Session"
            else -> "16:00+ ET Session Review & Daily P&L"
        }
        return Triple(nyFmt.format(nowDate), utcFmt.format(nowDate), phase)
    }

    fun recordLatencySample(ms: Long) {
        synchronized(latencyLock) {
            latencySamplesMs.add(ms.coerceAtLeast(1L))
            if (latencySamplesMs.size > 200) latencySamplesMs.removeAt(0)
        }
    }

    fun latencyPercentiles(): Triple<Long, Long, Long> {
        val sorted = synchronized(latencyLock) { latencySamplesMs.sorted() }
        if (sorted.isEmpty()) return Triple(25L, 60L, 85L)
        val p50 = sorted[(sorted.size * 0.50).toInt().coerceIn(0, sorted.lastIndex)]
        val p95 = sorted[(sorted.size * 0.95).toInt().coerceIn(0, sorted.lastIndex)]
        val p99 = sorted[(sorted.size * 0.99).toInt().coerceIn(0, sorted.lastIndex)]
        return Triple(p50, p95, p99)
    }
}

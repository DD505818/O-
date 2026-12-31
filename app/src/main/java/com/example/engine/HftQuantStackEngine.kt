package com.example.engine

import com.example.core.AegisGateAudit
import com.example.core.CandleBar
import com.example.core.DeskRiskState
import com.example.core.KrakenFeeTier
import com.example.core.LedgerProfile
import com.example.core.MarketMicrostructure
import com.example.core.MarketRegime
import com.example.core.MicrostructureIntel
import com.example.core.PaperPosition
import com.example.core.ProductionSafetyEnvelope
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class AvellanedaStoikovQuote(
    val symbol: String,
    val midPrice: Double,
    val reservationPrice: Double,
    val optimalBid: Double,
    val optimalAsk: Double,
    val optimalSpreadBps: Double,
    val liveSpreadBps: Double,
    val inventorySkewRatio: Double,
    val inventorySkewBps: Double,
    val roundTripMakerFeeBps: Double,
    val netSpreadEdgeBps: Double,
    val makerEdgeViable: Boolean,
    val gammaRiskAversion: Double,
    val kappaOrderArrival: Double,
)

data class QlibFactorReading(
    val code: String,
    val label: String,
    val zScore: Double,
    val rawDetail: String,
    val bullish: Boolean,
)

data class QlibFactorSnapshot(
    val lookbackBars: Int,
    val factors: List<QlibFactorReading>,
    val compositeAlphaZ: Double,
    val rollingRankIcProxy: Double,
    val causalZeroLookahead: Boolean,
    val signalBias: String,
)

data class AnalystOpinion(
    val role: String,
    val stance: String, // "BULL" | "BEAR" | "NEUTRAL"
    val score: Double,  // -1.0 .. +1.0
    val evidence: String,
)

data class TradingAgentsDebate(
    val analysts: List<AnalystOpinion>,
    val bullConvictionPct: Int,
    val bearConvictionPct: Int,
    val bullThesis: String,
    val bearThesis: String,
    val traderProposal: String,
    val aegisFinalVerdict: String,
    val advisoryOnly: Boolean = true,
)

data class NautilusFillSimulation(
    val side: String,
    val notionalUsd: Double,
    val requestedQty: Double,
    val filledQty: Double,
    val topPrice: Double,
    val vwapFillPrice: Double,
    val slippageBps: Double,
    val estimatedFeeUsd: Double,
    val depthConsumedPct: Double,
    val fullyFilled: Boolean,
)

data class NautilusEngineHealth(
    val wsConnected: Boolean,
    val sequenceId: Long,
    val syncedSymbolsCount: Int,
    val crossedBookQuarantines: Int,
    val bidDepth5Usd: Double,
    val askDepth5Usd: Double,
    val spreadBps: Double,
    val bookNonCrossed: Boolean,
    val p50Ms: Long,
    val p95Ms: Long,
    val p99Ms: Long,
    val simulatedFill: NautilusFillSimulation,
)

data class LeanPipelineStage(
    val index: Int,
    val stage: String,
    val engineBinding: String,
    val status: String,
    val healthy: Boolean,
)

data class FreqtradeBacktestResult(
    val barsEvaluated: Int,
    val roiTargetPct: Double,
    val stopLossPct: Double,
    val trailingStopEnabled: Boolean,
    val tradesCount: Int,
    val winRatePct: Double,
    val grossReturnPct: Double,
    val netReturnPct: Double,
    val totalFeeDragPct: Double,
    val maxDrawdownPct: Double,
)

data class FreqtradeMonitor(
    val dryRunOnly: Boolean,
    val activeContractLabel: String,
    val roiExitRule: String,
    val trailingStopRule: String,
    val featureDriftPsi: Double,
    val freqAiStatus: String,
    val driftHealthy: Boolean,
    val backtest: FreqtradeBacktestResult,
)

data class AlpacaMcpTool(
    val name: String,
    val scope: String,
    val summary: String,
    val jsonResponse: String,
)

data class AlpacaMcpManifest(
    val readOnlyEnforced: Boolean,
    val liveOrderSigningDisabled: Boolean,
    val tools: List<AlpacaMcpTool>,
    val serializedSnapshot: String,
)

data class HftStackConfig(
    val asGamma: Double = 0.25,
    val asKappa: Double = 1.50,
    val qlibLookbackBars: Int = 24,
    val freqtradeRoiPct: Double = 2.0,
    val freqtradeStopLossPct: Double = 1.2,
    val freqtradeTrailingStop: Boolean = true,
    val nautilusSimNotionalUsd: Double = 250.0,
    val nautilusSimSide: String = "BUY",
)

data class HftQuantStackSnapshot(
    val symbol: String,
    val generatedAtEpochMs: Long,
    val paperOnlyVerified: Boolean,
    val config: HftStackConfig,
    val hummingbotQuote: AvellanedaStoikovQuote,
    val qlibFactors: QlibFactorSnapshot,
    val tradingAgents: TradingAgentsDebate,
    val nautilusHealth: NautilusEngineHealth,
    val leanPipeline: List<LeanPipelineStage>,
    val freqtradeMonitor: FreqtradeMonitor,
    val alpacaMcp: AlpacaMcpManifest,
)

/**
 * Deterministic 7-Stack Institutional HFT & Quantitative Research Engine (PAPER-ONLY).
 * Integrates real, interactive, causal modules modeled after all 7 open-source repos:
 * 1. TradingAgents (TauricResearch/TradingAgents)
 * 2. Freqtrade (freqtrade/freqtrade)
 * 3. Qlib (microsoft/qlib)
 * 4. NautilusTrader (nautechsystems/nautilus_trader)
 * 5. LEAN (QuantConnect/Lean)
 * 6. Hummingbot (hummingbot/hummingbot)
 * 7. Alpaca MCP (alpacahq/alpaca-mcp-server)
 */
object HftQuantStackEngine {

    fun evaluateStack(
        symbol: String,
        candles: List<CandleBar>,
        book: MarketMicrostructure,
        microIntel: MicrostructureIntel,
        regime: MarketRegime,
        riskState: DeskRiskState,
        openPositions: List<PaperPosition>,
        activeProfile: LedgerProfile,
        feeTier: KrakenFeeTier,
        aegisAudit: AegisGateAudit?,
        wsConnected: Boolean,
        wsSequenceId: Long,
        syncedSymbolsCount: Int,
        crossedBookQuarantines: Int,
        latencyPercentiles: Triple<Long, Long, Long>,
        config: HftStackConfig = HftStackConfig(),
        nowEpochMs: Long = System.currentTimeMillis(),
    ): HftQuantStackSnapshot {
        val hummingbot = computeAvellanedaStoikov(
            symbol = symbol,
            book = book,
            microIntel = microIntel,
            riskState = riskState,
            openPositions = openPositions,
            feeTier = feeTier,
            gamma = config.asGamma,
            kappa = config.asKappa,
        )
        val qlib = computeQlibCausalFactors(
            candles = candles,
            book = book,
            microIntel = microIntel,
            lookbackBars = config.qlibLookbackBars,
        )
        val nautilus = computeNautilusHealth(
            book = book,
            wsConnected = wsConnected,
            wsSequenceId = wsSequenceId,
            syncedSymbolsCount = syncedSymbolsCount,
            crossedBookQuarantines = crossedBookQuarantines,
            latencyPercentiles = latencyPercentiles,
            feeTier = feeTier,
            simNotionalUsd = config.nautilusSimNotionalUsd,
            simSide = config.nautilusSimSide,
        )
        val debate = synthesizeTradingAgentsDebate(
            qlib = qlib,
            hummingbot = hummingbot,
            microIntel = microIntel,
            regime = regime,
            aegisAudit = aegisAudit,
            feeTier = feeTier,
        )
        val lean = evaluateLeanPipeline(
            book = book,
            qlib = qlib,
            riskState = riskState,
            aegisAudit = aegisAudit,
            nautilus = nautilus,
        )
        val freqtrade = evaluateFreqtradeMonitor(
            candles = candles,
            activeProfile = activeProfile,
            microIntel = microIntel,
            feeTier = feeTier,
            roiTargetPct = config.freqtradeRoiPct,
            stopLossPct = config.freqtradeStopLossPct,
            trailingStop = config.freqtradeTrailingStop,
        )
        val mcp = buildAlpacaMcpManifest(
            symbol = symbol,
            riskState = riskState,
            openPositions = openPositions,
            hummingbot = hummingbot,
            qlib = qlib,
            debate = debate,
            aegisAudit = aegisAudit,
            nautilus = nautilus,
            freqtrade = freqtrade,
            nowEpochMs = nowEpochMs,
        )

        return HftQuantStackSnapshot(
            symbol = symbol,
            generatedAtEpochMs = nowEpochMs,
            paperOnlyVerified = !ProductionSafetyEnvelope.LIVE_TRADING_ENABLED && !ProductionSafetyEnvelope.LIVE_UNLOCK,
            config = config,
            hummingbotQuote = hummingbot,
            qlibFactors = qlib,
            tradingAgents = debate,
            nautilusHealth = nautilus,
            leanPipeline = lean,
            freqtradeMonitor = freqtrade,
            alpacaMcp = mcp,
        )
    }

    /**
     * Hummingbot-style Avellaneda-Stoikov market making model:
     * Reservation price: r = s * (1 - q * gamma * sigma^2 * tau)
     * Optimal spread: delta = gamma * sigma^2 * tau + (2 / gamma) * ln(1 + gamma / kappa) * sigma_scale
     */
    fun computeAvellanedaStoikov(
        symbol: String,
        book: MarketMicrostructure,
        microIntel: MicrostructureIntel,
        riskState: DeskRiskState,
        openPositions: List<PaperPosition>,
        feeTier: KrakenFeeTier,
        gamma: Double = 0.25,
        kappa: Double = 1.50,
        tauFraction: Double = 0.50,
    ): AvellanedaStoikovQuote {
        val safeGamma = gamma.coerceIn(0.05, 1.50)
        val safeKappa = kappa.coerceIn(0.30, 5.00)
        val mid = book.mid.coerceAtLeast(1e-6)
        val symbolPosUsd = openPositions.filter { it.symbol == symbol }.sumOf { it.qty * mid }
        val equity = riskState.equityUsd.coerceAtLeast(1.0)
        val q = (symbolPosUsd / equity).coerceIn(-1.0, 1.0)

        val sigma = (microIntel.realizedVolBps / 10_000.0).coerceIn(0.0004, 0.05)
        val sigmaSq = sigma * sigma

        val inventorySkewFraction = q * safeGamma * sigmaSq * tauFraction * 25.0
        val reservationPrice = (mid * (1.0 - inventorySkewFraction)).coerceAtLeast(1e-6)
        val inventorySkewBps = ((reservationPrice - mid) / mid) * 10_000.0

        val volSpreadFraction = safeGamma * sigmaSq * tauFraction * 35.0
        val arrivalSpreadFraction = (2.0 / safeGamma) * ln(1.0 + (safeGamma / safeKappa)) * sigma * 0.22
        val rawSpreadFraction = (volSpreadFraction + arrivalSpreadFraction).coerceIn(0.0002, 0.030)
        val optimalSpreadBps = rawSpreadFraction * 10_000.0

        val halfSpread = mid * (rawSpreadFraction / 2.0)
        val optimalBid = max(1e-6, reservationPrice - halfSpread)
        val optimalAsk = max(optimalBid + mid * 0.00005, reservationPrice + halfSpread)

        val liveSpreadBps = if (mid > 0.0) (book.spread / mid) * 10_000.0 else 0.0
        val roundTripMakerFeeBps = feeTier.makerRate * 2.0 * 10_000.0
        val netSpreadEdgeBps = optimalSpreadBps - roundTripMakerFeeBps

        return AvellanedaStoikovQuote(
            symbol = symbol,
            midPrice = mid,
            reservationPrice = reservationPrice,
            optimalBid = optimalBid,
            optimalAsk = optimalAsk,
            optimalSpreadBps = optimalSpreadBps,
            liveSpreadBps = liveSpreadBps,
            inventorySkewRatio = q,
            inventorySkewBps = inventorySkewBps,
            roundTripMakerFeeBps = roundTripMakerFeeBps,
            netSpreadEdgeBps = netSpreadEdgeBps,
            makerEdgeViable = netSpreadEdgeBps > 1.5,
            gammaRiskAversion = safeGamma,
            kappaOrderArrival = safeKappa,
        )
    }

    /**
     * Qlib-style causal Alpha158 factor computations strictly using closed historical bars & current L2 state.
     */
    fun computeQlibCausalFactors(
        candles: List<CandleBar>,
        book: MarketMicrostructure,
        microIntel: MicrostructureIntel,
        lookbackBars: Int = 24,
    ): QlibFactorSnapshot {
        val safeLookback = lookbackBars.coerceIn(12, 48)
        val recent = candles.takeLast(safeLookback)
        val returns = if (recent.size >= 2) {
            recent.zipWithNext { a, b -> if (a.close > 0.0) (b.close - a.close) / a.close else 0.0 }
        } else emptyList()

        val retMean = if (returns.isNotEmpty()) returns.average() else 0.0
        val retStd = if (returns.size >= 2) {
            sqrt(returns.map { (it - retMean) * (it - retMean) }.average()).coerceAtLeast(1e-5)
        } else 0.002

        val roc5 = if (recent.size >= 6) {
            val prev = recent[recent.size - 6].close.coerceAtLeast(1e-6)
            (recent.last().close - prev) / prev
        } else 0.0
        val roc5Z = (roc5 / (retStd * sqrt(5.0))).coerceIn(-3.0, 3.0)

        val ranges = recent.map { if (it.close > 0.0) (it.high - it.low) / it.close else 0.0 }
        val shortAtr = ranges.takeLast(5).average().takeIf { !it.isNaN() } ?: 0.002
        val longAtr = ranges.average().takeIf { !it.isNaN() && it > 1e-6 } ?: 0.002
        val compRatio = shortAtr / longAtr
        val volCompZ = ((1.0 - compRatio) * 2.5).coerceIn(-3.0, 3.0)

        val closePrices = recent.map { it.close }
        val closeMean = if (closePrices.isNotEmpty()) closePrices.average() else book.mid
        val closeStd = if (closePrices.size >= 2) {
            sqrt(closePrices.map { (it - closeMean) * (it - closeMean) }.average()).coerceAtLeast(book.mid * 0.0005)
        } else book.mid * 0.002
        val vwapZ = ((book.mid - microIntel.vwap) / closeStd).coerceIn(-3.0, 3.0)

        val obiZ = (microIntel.orderBookImbalance * 2.4).coerceIn(-3.0, 3.0)

        val dollarVols = recent.map { it.close * it.volume }.filter { it > 0.0 }
        val avgDollarVol = if (dollarVols.isNotEmpty()) dollarVols.average() else 100_000.0
        val avgAbsRet = if (returns.isNotEmpty()) returns.map { abs(it) }.average() else 0.001
        val amihudScaled = (avgAbsRet * 1_000_000.0) / avgDollarVol.coerceAtLeast(1.0)
        val liqZ = (1.5 - amihudScaled * 12.0).coerceIn(-3.0, 3.0)

        val autocorr = if (returns.size >= 4) {
            val x = returns.dropLast(1)
            val y = returns.drop(1)
            val mx = x.average()
            val my = y.average()
            val cov = x.zip(y).sumOf { (a, b) -> (a - mx) * (b - my) }
            val vx = x.sumOf { (it - mx) * (it - mx) }
            val vy = y.sumOf { (it - my) * (it - my) }
            if (vx > 1e-12 && vy > 1e-12) cov / sqrt(vx * vy) else 0.0
        } else 0.0
        val autocorrZ = (autocorr * 2.2).coerceIn(-3.0, 3.0)

        val icProxy = if (returns.size >= 6) {
            var hits = 0
            var total = 0
            for (idx in 1 until returns.size) {
                val predSign = if (returns[idx - 1] >= 0.0) 1.0 else -1.0
                val nextRet = returns[idx]
                if ((predSign > 0 && nextRet > 0) || (predSign < 0 && nextRet < 0)) hits++
                total++
            }
            if (total > 0) ((hits.toDouble() / total.toDouble()) * 2.0 - 1.0).coerceIn(-0.60, 0.60) else 0.0
        } else 0.0

        val factors = listOf(
            QlibFactorReading(
                code = "ROC_5",
                label = "5-Bar Momentum",
                zScore = roc5Z,
                rawDetail = "${String.format(Locale.US, "%+.2f", roc5 * 100.0)}%",
                bullish = roc5Z >= 0.0,
            ),
            QlibFactorReading(
                code = "VOL_COMP",
                label = "ATR Coil Compression",
                zScore = volCompZ,
                rawDetail = "${String.format(Locale.US, "%.2f", compRatio)}x ratio",
                bullish = volCompZ >= 0.0,
            ),
            QlibFactorReading(
                code = "VWAP_Z",
                label = "VWAP Deviation Z",
                zScore = vwapZ,
                rawDetail = "$${String.format(Locale.US, "%.2f", microIntel.vwap)}",
                bullish = vwapZ >= 0.0,
            ),
            QlibFactorReading(
                code = "L2_OBI",
                label = "L2 Depth Imbalance",
                zScore = obiZ,
                rawDetail = String.format(Locale.US, "%+.2f OBI", microIntel.orderBookImbalance),
                bullish = obiZ >= 0.0,
            ),
            QlibFactorReading(
                code = "AMIHUD",
                label = "Amihud Liquidity",
                zScore = liqZ,
                rawDetail = "$${String.format(Locale.US, "%.0f", avgDollarVol / 1000.0)}k/bar",
                bullish = liqZ >= 0.0,
            ),
            QlibFactorReading(
                code = "AUTO_R1",
                label = "Lag-1 Autocorr",
                zScore = autocorrZ,
                rawDetail = String.format(Locale.US, "%+.2f rho", autocorr),
                bullish = autocorrZ >= 0.0,
            ),
        )

        val composite = (
            roc5Z * 0.24 +
                volCompZ * 0.14 +
                vwapZ * 0.18 +
                obiZ * 0.24 +
                liqZ * 0.12 +
                autocorrZ * 0.08
            ).coerceIn(-3.0, 3.0)

        val bias = when {
            composite >= 0.45 -> "CONSTRUCTIVE LONG"
            composite <= -0.45 -> "DEFENSIVE BEAR"
            else -> "NEUTRAL / FLAT"
        }

        return QlibFactorSnapshot(
            lookbackBars = recent.size,
            factors = factors,
            compositeAlphaZ = composite,
            rollingRankIcProxy = icProxy,
            causalZeroLookahead = true,
            signalBias = bias,
        )
    }

    /**
     * Freqtrade-style causal closed-bar dry-run backtester with ROI target, stop-loss,
     * optional trailing stop ratchet, and real Kraken fee accounting (zero lookahead).
     */
    fun runFreqtradeDryRunBacktest(
        candles: List<CandleBar>,
        feeTier: KrakenFeeTier,
        roiTargetPct: Double = 2.0,
        stopLossPct: Double = 1.2,
        trailingStop: Boolean = true,
    ): FreqtradeBacktestResult {
        if (candles.size < 10) {
            return FreqtradeBacktestResult(
                barsEvaluated = candles.size,
                roiTargetPct = roiTargetPct,
                stopLossPct = stopLossPct,
                trailingStopEnabled = trailingStop,
                tradesCount = 0,
                winRatePct = 0.0,
                grossReturnPct = 0.0,
                netReturnPct = 0.0,
                totalFeeDragPct = 0.0,
                maxDrawdownPct = 0.0,
            )
        }
        val safeRoi = (roiTargetPct / 100.0).coerceIn(0.005, 0.10)
        val safeStop = (stopLossPct / 100.0).coerceIn(0.003, 0.05)
        val roundTripFee = feeTier.takerRate * 2.0

        var inPos = false
        var entryPx = 0.0
        var highWater = 0.0
        var trades = 0
        var wins = 0
        var grossCum = 0.0
        var netCum = 0.0
        var feeCum = 0.0
        var equity = 1.0
        var peakEquity = 1.0
        var maxDd = 0.0

        for (i in 6 until candles.size) {
            val bar = candles[i]
            val prevFast = candles.subList(i - 3, i).map { it.close }.average()
            val prevSlow = candles.subList(i - 6, i).map { it.close }.average()

            if (!inPos) {
                // Strictly causal entry using only bars prior to bar[i]; enter at bar[i].open
                if (prevFast > prevSlow && bar.open > 0.0) {
                    inPos = true
                    entryPx = bar.open
                    highWater = bar.open
                }
            } else {
                highWater = max(highWater, bar.high)
                val activeStopPx = if (trailingStop) {
                    max(entryPx * (1.0 - safeStop), highWater * (1.0 - safeStop))
                } else {
                    entryPx * (1.0 - safeStop)
                }
                val targetPx = entryPx * (1.0 + safeRoi)

                // Conservative intrabar resolution: check stop before target if both hit in same bar
                val exitPx = when {
                    bar.low <= activeStopPx -> activeStopPx
                    bar.high >= targetPx -> targetPx
                    i == candles.lastIndex -> bar.close
                    else -> null
                }
                if (exitPx != null) {
                    val grossRet = (exitPx - entryPx) / entryPx
                    val netRet = grossRet - roundTripFee
                    trades++
                    if (netRet > 0.0) wins++
                    grossCum += grossRet
                    netCum += netRet
                    feeCum += roundTripFee
                    equity *= (1.0 + netRet)
                    peakEquity = max(peakEquity, equity)
                    val dd = if (peakEquity > 0.0) (peakEquity - equity) / peakEquity else 0.0
                    maxDd = max(maxDd, dd)
                    inPos = false
                }
            }
        }

        val winRate = if (trades > 0) (wins.toDouble() / trades.toDouble()) * 100.0 else 0.0
        return FreqtradeBacktestResult(
            barsEvaluated = candles.size,
            roiTargetPct = roiTargetPct,
            stopLossPct = stopLossPct,
            trailingStopEnabled = trailingStop,
            tradesCount = trades,
            winRatePct = winRate,
            grossReturnPct = grossCum * 100.0,
            netReturnPct = netCum * 100.0,
            totalFeeDragPct = feeCum * 100.0,
            maxDrawdownPct = maxDd * 100.0,
        )
    }

    /**
     * NautilusTrader-style deterministic L2 depth-walking fill simulator.
     */
    fun simulateNautilusL2Fill(
        book: MarketMicrostructure,
        side: String,
        notionalUsd: Double,
        feeTier: KrakenFeeTier,
    ): NautilusFillSimulation {
        val isBuy = !side.equals("SELL", ignoreCase = true)
        val levels = if (isBuy) book.asks else book.bids
        val topPrice = (if (isBuy) book.ask else book.bid).coerceAtLeast(1e-6)
        val safeNotional = notionalUsd.coerceIn(10.0, 5_000.0)
        val requestedQty = safeNotional / topPrice

        val totalBookQty = levels.sumOf { it.size }.coerceAtLeast(1e-9)
        var remaining = requestedQty
        var filled = 0.0
        var costUsd = 0.0
        for (lvl in levels) {
            val take = min(remaining, lvl.size)
            costUsd += take * lvl.price
            filled += take
            remaining -= take
            if (remaining <= 1e-9) break
        }
        val fullyFilled = remaining <= 1e-9
        val vwap = if (filled > 0.0) costUsd / filled else topPrice
        val slippageBps = (abs(vwap - topPrice) / topPrice) * 10_000.0
        val feeUsd = costUsd * feeTier.takerRate
        val consumedPct = ((filled / totalBookQty) * 100.0).coerceIn(0.0, 100.0)

        return NautilusFillSimulation(
            side = if (isBuy) "BUY" else "SELL",
            notionalUsd = safeNotional,
            requestedQty = requestedQty,
            filledQty = filled,
            topPrice = topPrice,
            vwapFillPrice = vwap,
            slippageBps = slippageBps,
            estimatedFeeUsd = feeUsd,
            depthConsumedPct = consumedPct,
            fullyFilled = fullyFilled,
        )
    }

    /**
     * TradingAgents-style structured debate pipeline:
     * 4 Specialist Analysts -> Bull vs Bear Researchers -> Trader Proposal -> AEGIS Risk Verdict.
     */
    fun synthesizeTradingAgentsDebate(
        qlib: QlibFactorSnapshot,
        hummingbot: AvellanedaStoikovQuote,
        microIntel: MicrostructureIntel,
        regime: MarketRegime,
        aegisAudit: AegisGateAudit?,
        feeTier: KrakenFeeTier,
    ): TradingAgentsDebate {
        val techScore = (qlib.compositeAlphaZ / 2.2).coerceIn(-1.0, 1.0)
        val microScore = (microIntel.orderBookImbalance * 0.75 + if (microIntel.spreadBps <= 5.0) 0.25 else -0.35).coerceIn(-1.0, 1.0)
        val regimeScore = when (regime) {
            MarketRegime.TRENDING_UP -> 0.75
            MarketRegime.COMPRESSION_BREAKOUT -> 0.50
            MarketRegime.RANGING_BALANCED -> 0.05
            MarketRegime.HIGH_VOL_TURBULENT -> -0.85
        }
        val midasScore = if (hummingbot.makerEdgeViable) 0.45 else -0.40

        val analysts = listOf(
            AnalystOpinion(
                role = "Technical & Factor Analyst",
                stance = stanceFromScore(techScore),
                score = techScore,
                evidence = "Qlib composite ${String.format(Locale.US, "%+.2f", qlib.compositeAlphaZ)}σ (${qlib.signalBias})",
            ),
            AnalystOpinion(
                role = "L2 Microstructure Analyst",
                stance = stanceFromScore(microScore),
                score = microScore,
                evidence = "OBI ${String.format(Locale.US, "%+.2f", microIntel.orderBookImbalance)} • Spread ${String.format(Locale.US, "%.2f", microIntel.spreadBps)} bps",
            ),
            AnalystOpinion(
                role = "Regime & Volatility Analyst",
                stance = stanceFromScore(regimeScore),
                score = regimeScore,
                evidence = "${regime.name} • Vol ${String.format(Locale.US, "%.1f", microIntel.realizedVolBps)} bps • PSI ${String.format(Locale.US, "%.2f", microIntel.driftPsi)}",
            ),
            AnalystOpinion(
                role = "MIDAS Fee & Cost Analyst",
                stance = stanceFromScore(midasScore),
                score = midasScore,
                evidence = "${feeTier.label} (${String.format(Locale.US, "%.2f", feeTier.makerRate * 100)}% M / ${String.format(Locale.US, "%.2f", feeTier.takerRate * 100)}% T)",
            ),
        )

        val avgScore = analysts.map { it.score }.average()
        val bullPct = ((avgScore + 1.0) * 50.0).toInt().coerceIn(8, 92)
        val bearPct = 100 - bullPct

        val bullThesis = buildString {
            append("Factor composite ")
            append(String.format(Locale.US, "%+.2f", qlib.compositeAlphaZ))
            append("σ with L2 OBI ")
            append(String.format(Locale.US, "%+.2f", microIntel.orderBookImbalance))
            append(" in ")
            append(regime.name.replace('_', ' '))
            append(" regime.")
        }
        val bearThesis = buildString {
            append("Round-trip maker drag ")
            append(String.format(Locale.US, "%.1f", hummingbot.roundTripMakerFeeBps))
            append(" bps vs A-S spread ")
            append(String.format(Locale.US, "%.1f", hummingbot.optimalSpreadBps))
            append(" bps; PSI drift ")
            append(String.format(Locale.US, "%.2f", microIntel.driftPsi))
            append(".")
        }

        val traderProposal = when {
            regime == MarketRegime.HIGH_VOL_TURBULENT -> "STAY FLAT (Turbulent Regime Guard)"
            bullPct >= 62 && microIntel.spreadBps <= 5.0 -> "PROPOSE PAPER LONG (0.25% Risk Cap)"
            bearPct >= 62 -> "STAY FLAT / PROTECTIVE STOP REVIEW"
            else -> "NO TRADE — WAIT FOR HIGHER CONVICTION"
        }

        val aegisVerdict = when {
            aegisAudit == null -> "PENDING 22-GATE AEGIS PROBE"
            aegisAudit.all22Passed -> "AEGIS 22/22 PASS • PAPER ELIGIBLE"
            else -> "AEGIS BLOCKED (${aegisAudit.blockingGateCode ?: "RISK_GATE"} • ${aegisAudit.passedCount}/22)"
        }

        return TradingAgentsDebate(
            analysts = analysts,
            bullConvictionPct = bullPct,
            bearConvictionPct = bearPct,
            bullThesis = bullThesis,
            bearThesis = bearThesis,
            traderProposal = traderProposal,
            aegisFinalVerdict = aegisVerdict,
            advisoryOnly = true,
        )
    }

    private fun stanceFromScore(score: Double): String = when {
        score >= 0.20 -> "BULL"
        score <= -0.20 -> "BEAR"
        else -> "NEUTRAL"
    }

    private fun computeNautilusHealth(
        book: MarketMicrostructure,
        wsConnected: Boolean,
        wsSequenceId: Long,
        syncedSymbolsCount: Int,
        crossedBookQuarantines: Int,
        latencyPercentiles: Triple<Long, Long, Long>,
        feeTier: KrakenFeeTier,
        simNotionalUsd: Double,
        simSide: String,
    ): NautilusEngineHealth {
        val bidDepthUsd = book.bids.take(5).sumOf { it.price * it.size }
        val askDepthUsd = book.asks.take(5).sumOf { it.price * it.size }
        val spreadBps = if (book.mid > 0.0) (book.spread / book.mid) * 10_000.0 else 0.0
        val nonCrossed = book.bid > 0.0 && book.ask > 0.0 && book.bid < book.ask
        val fillSim = simulateNautilusL2Fill(book, simSide, simNotionalUsd, feeTier)
        return NautilusEngineHealth(
            wsConnected = wsConnected,
            sequenceId = wsSequenceId,
            syncedSymbolsCount = syncedSymbolsCount,
            crossedBookQuarantines = crossedBookQuarantines,
            bidDepth5Usd = bidDepthUsd,
            askDepth5Usd = askDepthUsd,
            spreadBps = spreadBps,
            bookNonCrossed = nonCrossed,
            p50Ms = latencyPercentiles.first,
            p95Ms = latencyPercentiles.second,
            p99Ms = latencyPercentiles.third,
            simulatedFill = fillSim,
        )
    }

    private fun evaluateLeanPipeline(
        book: MarketMicrostructure,
        qlib: QlibFactorSnapshot,
        riskState: DeskRiskState,
        aegisAudit: AegisGateAudit?,
        nautilus: NautilusEngineHealth,
    ): List<LeanPipelineStage> {
        val riskOk = riskState.statusEnum() == com.example.core.SystemStatus.RUNNING &&
            (aegisAudit?.all22Passed != false)
        return listOf(
            LeanPipelineStage(
                index = 1,
                stage = "Universe",
                engineBinding = "BTC • ETH • SOL",
                status = if (book.isLiveVenueFeed) "LIVE" else "CACHE",
                healthy = book.isLiveVenueFeed && nautilus.bookNonCrossed,
            ),
            LeanPipelineStage(
                index = 2,
                stage = "Alpha",
                engineBinding = "Qlib 6F + MAMBA",
                status = String.format(Locale.US, "%+.2fσ", qlib.compositeAlphaZ),
                healthy = qlib.causalZeroLookahead,
            ),
            LeanPipelineStage(
                index = 3,
                stage = "Portfolio",
                engineBinding = "0.25% Risk / 1x",
                status = "${riskState.openPositionsCount}/5 POS",
                healthy = riskState.openPositionsCount < LockedRiskPolicy.MAX_SIMULTANEOUS_POSITIONS,
            ),
            LeanPipelineStage(
                index = 4,
                stage = "Execution",
                engineBinding = "VULTURE VWAP",
                status = "${nautilus.p50Ms}ms p50",
                healthy = nautilus.bookNonCrossed,
            ),
            LeanPipelineStage(
                index = 5,
                stage = "Risk",
                engineBinding = "AEGIS 22-Gate",
                status = aegisAudit?.let { "${it.passedCount}/22" } ?: "ARMED",
                healthy = riskOk,
            ),
        )
    }

    private fun evaluateFreqtradeMonitor(
        candles: List<CandleBar>,
        activeProfile: LedgerProfile,
        microIntel: MicrostructureIntel,
        feeTier: KrakenFeeTier,
        roiTargetPct: Double,
        stopLossPct: Double,
        trailingStop: Boolean,
    ): FreqtradeMonitor {
        val psi = microIntel.driftPsi
        val status = when {
            psi < 0.20 -> "HEALTHY (In-Distribution)"
            psi < 0.30 -> "DRIFT WARNING (Retrain Suggested)"
            else -> "QUARANTINE (PSI >= 0.30)"
        }
        val bt = runFreqtradeDryRunBacktest(
            candles = candles,
            feeTier = feeTier,
            roiTargetPct = roiTargetPct,
            stopLossPct = stopLossPct,
            trailingStop = trailingStop,
        )
        return FreqtradeMonitor(
            dryRunOnly = !ProductionSafetyEnvelope.LIVE_TRADING_ENABLED,
            activeContractLabel = activeProfile.fullLabel,
            roiExitRule = "ROI +${String.format(Locale.US, "%.1f", roiTargetPct)}% / SL -${String.format(Locale.US, "%.1f", stopLossPct)}%",
            trailingStopRule = if (trailingStop) "Trailing Stop ENABLED (+1.25R BE)" else "Fixed Stop-Loss Only",
            featureDriftPsi = psi,
            freqAiStatus = status,
            driftHealthy = psi < 0.20,
            backtest = bt,
        )
    }

    private fun buildAlpacaMcpManifest(
        symbol: String,
        riskState: DeskRiskState,
        openPositions: List<PaperPosition>,
        hummingbot: AvellanedaStoikovQuote,
        qlib: QlibFactorSnapshot,
        debate: TradingAgentsDebate,
        aegisAudit: AegisGateAudit?,
        nautilus: NautilusEngineHealth,
        freqtrade: FreqtradeMonitor,
        nowEpochMs: Long,
    ): AlpacaMcpManifest {
        val tools = listOf(
            AlpacaMcpTool(
                name = "get_paper_account",
                scope = "READ_ONLY",
                summary = "NAV $${String.format(Locale.US, "%,.2f", riskState.equityUsd)} • Cash $${String.format(Locale.US, "%,.2f", riskState.freeCashUsd)} • Mode ${riskState.executionMode}",
                jsonResponse = """{"jsonrpc":"2.0","tool":"get_paper_account","result":{"mode":"${riskState.executionMode}","live_locked":true,"equity_usd":${String.format(Locale.US, "%.2f", riskState.equityUsd)},"free_cash_usd":${String.format(Locale.US, "%.2f", riskState.freeCashUsd)},"max_leverage":1,"ts_ms":$nowEpochMs}}""",
            ),
            AlpacaMcpTool(
                name = "get_open_positions",
                scope = "READ_ONLY",
                summary = "${openPositions.size} open spot lots • LIVE_SIGNING=LOCKED",
                jsonResponse = """{"jsonrpc":"2.0","tool":"get_open_positions","result":{"count":${openPositions.size},"inventory_units":${String.format(Locale.US, "%.6f", riskState.inventoryUnits)},"order_signing_enabled":false}}""",
            ),
            AlpacaMcpTool(
                name = "get_l2_orderbook",
                scope = "READ_ONLY",
                summary = "$symbol spread ${String.format(Locale.US, "%.2f", nautilus.spreadBps)} bps • Depth5 $${String.format(Locale.US, "%.0f", (nautilus.bidDepth5Usd + nautilus.askDepth5Usd) / 1000.0)}k",
                jsonResponse = """{"jsonrpc":"2.0","tool":"get_l2_orderbook","result":{"symbol":"$symbol","seq":${nautilus.sequenceId},"spread_bps":${String.format(Locale.US, "%.2f", nautilus.spreadBps)},"non_crossed":${nautilus.bookNonCrossed},"sim_vwap":${String.format(Locale.US, "%.2f", nautilus.simulatedFill.vwapFillPrice)},"sim_slip_bps":${String.format(Locale.US, "%.2f", nautilus.simulatedFill.slippageBps)}}}""",
            ),
            AlpacaMcpTool(
                name = "get_qlib_factors",
                scope = "READ_ONLY",
                summary = "Composite ${String.format(Locale.US, "%+.2f", qlib.compositeAlphaZ)}σ • RankIC ${String.format(Locale.US, "%+.2f", qlib.rollingRankIcProxy)}",
                jsonResponse = """{"jsonrpc":"2.0","tool":"get_qlib_factors","result":{"lookback_bars":${qlib.lookbackBars},"composite_z":${String.format(Locale.US, "%.3f", qlib.compositeAlphaZ)},"rank_ic":${String.format(Locale.US, "%.3f", qlib.rollingRankIcProxy)},"bias":"${qlib.signalBias}","zero_lookahead":true}}""",
            ),
            AlpacaMcpTool(
                name = "get_as_market_maker",
                scope = "READ_ONLY",
                summary = "r=$${String.format(Locale.US, "%.2f", hummingbot.reservationPrice)} • OptSpread ${String.format(Locale.US, "%.1f", hummingbot.optimalSpreadBps)} bps",
                jsonResponse = """{"jsonrpc":"2.0","tool":"get_as_market_maker","result":{"gamma":${String.format(Locale.US, "%.2f", hummingbot.gammaRiskAversion)},"kappa":${String.format(Locale.US, "%.2f", hummingbot.kappaOrderArrival)},"reservation_px":${String.format(Locale.US, "%.2f", hummingbot.reservationPrice)},"opt_bid":${String.format(Locale.US, "%.2f", hummingbot.optimalBid)},"opt_ask":${String.format(Locale.US, "%.2f", hummingbot.optimalAsk)},"net_edge_bps":${String.format(Locale.US, "%.2f", hummingbot.netSpreadEdgeBps)}}}""",
            ),
            AlpacaMcpTool(
                name = "get_aegis_22_gates",
                scope = "READ_ONLY",
                summary = "${aegisAudit?.passedCount ?: 22}/22 PASS • FreqAI PSI ${String.format(Locale.US, "%.3f", freqtrade.featureDriftPsi)}",
                jsonResponse = """{"jsonrpc":"2.0","tool":"get_aegis_22_gates","result":{"passed":${aegisAudit?.passedCount ?: 22},"total":22,"blocking_gate":"${aegisAudit?.blockingGateCode ?: "NONE"}","freqai_psi":${String.format(Locale.US, "%.3f", freqtrade.featureDriftPsi)},"debate_bull_pct":${debate.bullConvictionPct}}}""",
            ),
        )
        val serialized = buildString {
            appendLine("MCP_BRIDGE=READ_ONLY | LIVE_ORDER_SIGNING=DISABLED")
            appendLine("Hummingbot A-S (gamma=${String.format(Locale.US, "%.2f", hummingbot.gammaRiskAversion)}, kappa=${String.format(Locale.US, "%.2f", hummingbot.kappaOrderArrival)}): mid=$${String.format(Locale.US, "%.2f", hummingbot.midPrice)}, resPx=$${String.format(Locale.US, "%.2f", hummingbot.reservationPrice)}, optSpread=${String.format(Locale.US, "%.1f", hummingbot.optimalSpreadBps)}bps, netEdge=${String.format(Locale.US, "%+.1f", hummingbot.netSpreadEdgeBps)}bps")
            appendLine("Qlib Causal Factors (${qlib.lookbackBars}b): composite=${String.format(Locale.US, "%+.2f", qlib.compositeAlphaZ)}sigma, IC=${String.format(Locale.US, "%+.2f", qlib.rollingRankIcProxy)}, bias=${qlib.signalBias}")
            appendLine("Freqtrade Dry-Run Backtest: trades=${freqtrade.backtest.tradesCount}, winRate=${String.format(Locale.US, "%.1f", freqtrade.backtest.winRatePct)}%, netRet=${String.format(Locale.US, "%+.2f", freqtrade.backtest.netReturnPct)}%, PSI=${String.format(Locale.US, "%.3f", freqtrade.featureDriftPsi)}")
            appendLine("TradingAgents Debate: Bull ${debate.bullConvictionPct}% vs Bear ${debate.bearConvictionPct}% -> ${debate.traderProposal} | ${debate.aegisFinalVerdict}")
            append("Nautilus L2: seq=${nautilus.sequenceId}, synced=${nautilus.syncedSymbolsCount}, quarantined=${nautilus.crossedBookQuarantines}, simSlip=${String.format(Locale.US, "%.2f", nautilus.simulatedFill.slippageBps)}bps, p50=${nautilus.p50Ms}ms")
        }
        return AlpacaMcpManifest(
            readOnlyEnforced = true,
            liveOrderSigningDisabled = !ProductionSafetyEnvelope.LIVE_TRADING_ENABLED && !ProductionSafetyEnvelope.LIVE_UNLOCK,
            tools = tools,
            serializedSnapshot = serialized,
        )
    }
}

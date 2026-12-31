package com.example.core

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class SystemStatus {
    RUNNING, PAUSED, STOPPED, KILLED, LOSS_HALT
}

enum class StrategyStatus {
    PREREGISTERED, PAPER_ELIGIBLE, CERTIFIED, SUSPENDED, REJECTED
}

enum class MarketRegime {
    TRENDING_UP, RANGING_BALANCED, HIGH_VOL_TURBULENT, COMPRESSION_BREAKOUT
}

enum class OrderSide {
    BUY, SELL
}

enum class OrderType {
    LIMIT, MARKET
}

/**
 * Full VULTURE deterministic order lifecycle per ΩMEGA PRIME Δ 2027+ Section 08.
 */
enum class OrderState {
    PROPOSED,
    APPROVED,
    SUBMITTING,
    ACKNOWLEDGED,
    PARTIALLY_FILLED,
    FILLED,
    CLOSED,
    REJECTED,
    CANCELED,
    EXPIRED,
    UNKNOWN,
}

/**
 * Isolated PAPER capital contracts per Executive Mandate & Section 07.
 * Main PAPER ledger = $2,000; separate Diagnostic ledger = $250.
 * $5,000 eventual LIVE reserve is strictly locked and never deployed by UI.
 */
enum class LedgerProfile(
    val docId: String,
    val shortLabel: String,
    val fullLabel: String,
    val startingCapitalUsd: Double,
) {
    MAIN_2000(
        docId = "paper_main",
        shortLabel = "$2,000 MAIN",
        fullLabel = "Main PAPER ($2,000)",
        startingCapitalUsd = 2000.0,
    ),
    DIAG_250(
        docId = "paper_diag",
        shortLabel = "$250 DIAG",
        fullLabel = "Diagnostic ($250)",
        startingCapitalUsd = 250.0,
    );

    val maxPerTradeRiskUsd: Double get() = startingCapitalUsd * 0.0025
    val maxDailyLossUsd: Double get() = startingCapitalUsd * 0.015
    val maxOperationalDrawdownUsd: Double get() = startingCapitalUsd * 0.04
}

@Keep
@IgnoreExtraProperties
data class DeskRiskState(
    @DocumentId val id: String = LedgerProfile.MAIN_2000.docId,
    val userId: String = "",
    val systemStatus: String = SystemStatus.RUNNING.name,
    val haltReason: String? = null,
    val equityUsd: Double = LedgerProfile.MAIN_2000.startingCapitalUsd,
    val peakEquityUsd: Double = LedgerProfile.MAIN_2000.startingCapitalUsd,
    val freeCashUsd: Double = LedgerProfile.MAIN_2000.startingCapitalUsd,
    val reservedCashUsd: Double = 0.0,
    val inventoryUnits: Double = 0.0,
    val dailyRealizedPnlUsd: Double = 0.0,
    val consecutiveLosses: Int = 0,
    val openPositionsCount: Int = 0,
    val activeSymbol: String = "BTC/USD",
    val executionMode: String = "PAPER",
    val totalSimulatedTrades: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun statusEnum(): SystemStatus =
        enumValues<SystemStatus>().firstOrNull { it.name == systemStatus } ?: SystemStatus.PAUSED

    fun toCreateMap(uid: String): Map<String, Any> {
        val safeMode = if (executionMode == "SHADOW") "SHADOW" else "PAPER"
        val base = mutableMapOf<String, Any>(
            "userId" to uid,
            "systemStatus" to systemStatus,
            "equityUsd" to equityUsd,
            "peakEquityUsd" to peakEquityUsd,
            "freeCashUsd" to freeCashUsd,
            "reservedCashUsd" to reservedCashUsd,
            "inventoryUnits" to inventoryUnits,
            "dailyRealizedPnlUsd" to dailyRealizedPnlUsd,
            "consecutiveLosses" to consecutiveLosses,
            "openPositionsCount" to openPositionsCount,
            "activeSymbol" to activeSymbol,
            "executionMode" to safeMode,
            "totalSimulatedTrades" to totalSimulatedTrades,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (!haltReason.isNullOrBlank()) {
            base["haltReason"] = haltReason.take(160)
        }
        return base
    }
}

@Keep
@IgnoreExtraProperties
data class TruthCoreLedgerEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val traceId: String = "",
    val strategyId: String = "",
    val agentId: String = "",
    val symbol: String = "",
    val side: String = OrderSide.BUY.name,
    val qty: Double = 0.0,
    val fillPrice: Double = 0.0,
    val feeUsd: Double = 0.0,
    val netEdgeExpectedUsd: Double = 0.0,
    val realizedNetPnlUsd: Double = 0.0,
    val entryHash: String = "",
    val prevHash: String = "GENESIS",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "traceId" to traceId.take(64),
        "strategyId" to strategyId.take(64),
        "agentId" to agentId.take(64),
        "symbol" to symbol.take(32),
        "side" to side,
        "qty" to qty,
        "fillPrice" to fillPrice,
        "feeUsd" to feeUsd,
        "netEdgeExpectedUsd" to netEdgeExpectedUsd,
        "realizedNetPnlUsd" to realizedNetPnlUsd,
        "entryHash" to entryHash,
        "prevHash" to prevHash.take(64),
        "createdAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class AlphaStrategyRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val strategyId: String = "",
    val name: String = "",
    val status: String = StrategyStatus.PREREGISTERED.name,
    val oosTrades: Int = 0,
    val netExpectancyUsd: Double = 0.0,
    val netProfitFactor: Double = 0.0,
    val adjustedTStat: Double = 0.0,
    val oosSharpe: Double = 0.0,
    val deflatedSharpeProb: Double = 0.0,
    val maxDrawdownPct: Double = 0.0,
    val walkForwardPositivePct: Double = 0.0,
    val trialBudgetUsed: Int = 0,
    val trialBudgetMax: Int = 25,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun statusEnum(): StrategyStatus =
        enumValues<StrategyStatus>().firstOrNull { it.name == status } ?: StrategyStatus.PREREGISTERED

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "strategyId" to strategyId.take(64),
        "name" to name.take(80),
        "status" to status,
        "oosTrades" to oosTrades,
        "netExpectancyUsd" to netExpectancyUsd,
        "netProfitFactor" to netProfitFactor,
        "adjustedTStat" to adjustedTStat,
        "oosSharpe" to oosSharpe,
        "deflatedSharpeProb" to deflatedSharpeProb,
        "maxDrawdownPct" to maxDrawdownPct,
        "walkForwardPositivePct" to walkForwardPositivePct,
        "trialBudgetUsed" to trialBudgetUsed,
        "trialBudgetMax" to trialBudgetMax,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

/**
 * Immutable production safety envelope enforcing PAPER/SHADOW operation with LIVE disabled.
 */
object ProductionSafetyEnvelope {
    const val POLICY_REVISION = "OMEGA-2027-REV-221"
    const val TRADING_MODE = "PAPER"
    const val PAPER_MODE = true
    const val LIVE_TRADING_ENABLED = false
    const val LIVE_UNLOCK = false
    const val MAX_LEVERAGE = 1
    const val STALE_FEED_HALT_MS = 15_000L
    const val MAIN_PAPER_CAPITAL_USD = 2000.0
    const val DIAGNOSTIC_PAPER_CAPITAL_USD = 250.0
    const val EVENTUAL_LIVE_RESERVE_USD = 5000.0
}

@Keep
@IgnoreExtraProperties
data class PersistentPositionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val positionId: String = "",
    val ledgerProfile: String = LedgerProfile.MAIN_2000.name,
    val symbol: String = "BTC/USD",
    val strategyId: String = "",
    val agentId: String = "",
    val status: String = "OPEN", // OPEN | CLOSED
    val qty: Double = 0.0,
    val entryPrice: Double = 0.0,
    val entryFeeUsd: Double = 0.0,
    val stopLossPrice: Double = 0.0,
    val takeProfitPrice: Double = 0.0,
    val trailingHighPrice: Double = 0.0,
    val openedAtEpochMs: Long = 0L,
    val maxHoldMs: Long = 45L * 60_000L,
    val closeReason: String? = null,
    val realizedNetPnlUsd: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toPaperPosition(): PaperPosition = PaperPosition(
        positionId = positionId.ifBlank { id },
        symbol = symbol,
        strategyId = strategyId,
        agentId = agentId,
        qty = qty,
        entryPrice = entryPrice,
        entryFeeUsd = entryFeeUsd,
        stopLossPrice = stopLossPrice,
        takeProfitPrice = takeProfitPrice,
        trailingHighPrice = trailingHighPrice,
        openedAtEpochMs = openedAtEpochMs,
        maxHoldMs = maxHoldMs,
    )

    fun toCreateMap(uid: String): Map<String, Any> {
        val safeProfile = if (ledgerProfile == LedgerProfile.DIAG_250.name) {
            LedgerProfile.DIAG_250.name
        } else {
            LedgerProfile.MAIN_2000.name
        }
        val base = mutableMapOf<String, Any>(
            "userId" to uid,
            "positionId" to positionId.take(64),
            "ledgerProfile" to safeProfile,
            "symbol" to symbol,
            "strategyId" to strategyId.take(64),
            "agentId" to agentId.take(64),
            "status" to status,
            "qty" to qty,
            "entryPrice" to entryPrice,
            "entryFeeUsd" to entryFeeUsd,
            "stopLossPrice" to stopLossPrice,
            "takeProfitPrice" to takeProfitPrice,
            "trailingHighPrice" to trailingHighPrice,
            "openedAtEpochMs" to openedAtEpochMs,
            "maxHoldMs" to maxHoldMs,
            "realizedNetPnlUsd" to realizedNetPnlUsd,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (!closeReason.isNullOrBlank()) {
            base["closeReason"] = closeReason.take(120)
        }
        return base
    }
}

@Keep
@IgnoreExtraProperties
data class ShadowDecisionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mode: String = "SHADOW", // SHADOW | PAPER
    val symbol: String = "BTC/USD",
    val intervalKey: String = "",
    val regime: String = "",
    val strategyId: String = "",
    val decision: String = "",
    val reason: String = "",
    val spotPrice: Double = 0.0,
    val spreadBps: Double = 0.0,
    val midasNetEdgeUsd: Double = 0.0,
    val feedSource: String = "KRAKEN_WS_V2",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "mode" to mode,
        "symbol" to symbol.take(32),
        "intervalKey" to intervalKey.take(64),
        "regime" to regime.take(48),
        "strategyId" to strategyId.take(64),
        "decision" to decision.take(48),
        "reason" to reason.take(180),
        "spotPrice" to spotPrice,
        "spreadBps" to spreadBps,
        "midasNetEdgeUsd" to midasNetEdgeUsd,
        "feedSource" to feedSource.take(48),
        "createdAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class RuntimeAuditRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "RECONCILE_OK",
    val severity: String = "INFO",
    val summary: String = "",
    val equityUsd: Double = LedgerProfile.MAIN_2000.startingCapitalUsd,
    val dailyNetPnlUsd: Double = 0.0,
    val reconcileDeltaUsd: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "eventType" to eventType,
        "severity" to severity,
        "summary" to summary.take(240),
        "equityUsd" to equityUsd,
        "dailyNetPnlUsd" to dailyNetPnlUsd,
        "reconcileDeltaUsd" to reconcileDeltaUsd,
        "createdAt" to FieldValue.serverTimestamp(),
    )
}

data class PortfolioReconciliationResult(
    val reconciled: Boolean,
    val openPositionCount: Int,
    val inventoryDeltaUnits: Double,
    val navDeltaUsd: Double,
    val summary: String,
)

/**
 * Single gate verdict inside the mandatory 22-gate AEGIS risk matrix (G01–G22).
 */
data class AegisGateResult(
    val code: String,
    val name: String,
    val passed: Boolean,
    val detail: String,
    val entryOnly: Boolean = true,
)

data class AegisGateAudit(
    val policyRevision: String = ProductionSafetyEnvelope.POLICY_REVISION,
    val evaluatedAtEpochMs: Long = System.currentTimeMillis(),
    val gates: List<AegisGateResult> = emptyList(),
    val all22Passed: Boolean = false,
    val blockingGateCode: String? = null,
    val ticketHash: String = "",
    val utcBlackoutActive: Boolean = false,
) {
    val passedCount: Int get() = gates.count { it.passed }
}

/**
 * Executive Report Section 03: Six-authority hierarchy & operational team mapping.
 */
data class OperationalTeamAgent(
    val id: String,
    val name: String,
    val strategy: String,
    val allocationPct: Int,
    val permission: String,
    val status: String, // "Standby" | "Research" | "Active" | "Paused"
    val authorityCode: String,
)

data class AuthorityBoundary(
    val code: String,
    val roleTitle: String,
    val responsibility: String,
    val isSupportingModule: Boolean = false,
)

/**
 * Executive Report Section 05: 7 hypothesis families + uncertified historical evidence.
 */
data class StrategyFamilySpec(
    val family: String,
    val hypothesis: String,
    val entryVariant: String,
)

data class UncertifiedCandidateEvidence(
    val candidateId: String,
    val reportedExpectancy: String,
    val reportedPf: String,
    val reportedTrades: Int,
    val reportedDrawdown: String,
    val certificationBlocker: String,
    val certified: Boolean = false,
)

/**
 * Release Verification Report (29 Dec 2026): Exact 4-scenario × 2-fee replay & preflight proof.
 */
data class ReplayScenarioCheck(
    val scenario: String,
    val exitBid: Double,
    val grossPnl: Double?,
    val net20Bps: Double?,
    val expected20Bps: Double?,
    val net40Bps: Double?,
    val expected40Bps: Double?,
    val remainingOpenQty: Double,
    val passed: Boolean,
)

data class HistoricalAdmissionCheck(
    val index: Int,
    val inputName: String,
    val bound: Boolean,
    val statusNote: String,
)

data class StartupGuardResult(
    val passed: Boolean,
    val maxLeverageEnforced: Int,
    val liveFlagsRejected: Boolean,
    val reason: String,
)

data class ReleaseVerificationSnapshot(
    val replayChecks: List<ReplayScenarioCheck>,
    val admissionChecks: List<HistoricalAdmissionCheck>,
    val startupGuard: StartupGuardResult,
    val allReplayArithmeticPassed: Boolean,
    val missingAdmissionCount: Int,
    val verifiedAtEpochMs: Long = System.currentTimeMillis(),
)

data class CandleBar(
    val index: Int,
    val timeLabel: String,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
)

data class OrderBookLevel(
    val price: Double,
    val size: Double,
)

data class MarketMicrostructure(
    val symbol: String,
    val venue: String,
    val isLiveVenueFeed: Boolean,
    val bid: Double,
    val ask: Double,
    val bids: List<OrderBookLevel>,
    val asks: List<OrderBookLevel>,
    val dataAgeMs: Long,
    val provenanceHash: String,
) {
    val mid: Double get() = (bid + ask) / 2.0
    val spread: Double get() = ask - bid
}

data class MambaOverlay(
    val sweepLevel: Double,
    val msbLevel: Double,
    val fvgLow: Double,
    val fvgHigh: Double,
    val entryPrice: Double,
    val stopLossPrice: Double,
    val takeProfitPrice: Double,
)

data class TradeProposal(
    val proposalId: String,
    val traceId: String,
    val agentId: String,
    val strategyId: String,
    val symbol: String,
    val direction: String,
    val orderType: OrderType,
    val entryPrice: Double,
    val stopLossPrice: Double,
    val takeProfitPrice: Double,
    val expectedGrossAlphaBps: Double,
    val calibratedConfidence: Double,
    val protectiveExit: Boolean = false,
)

data class MidasAssessment(
    val assessmentId: String,
    val admitted: Boolean,
    val rejectionReason: String?,
    val grossAlphaUsd: Double,
    val commissionsUsd: Double,
    val spreadCostUsd: Double,
    val slippageUsd: Double,
    val marketImpactUsd: Double,
    val fundingUsd: Double,
    val latencyDecayUsd: Double,
    val missedFillCostUsd: Double,
    val adverseSelectionUsd: Double,
    val uncertaintyPenaltyUsd: Double,
    val netEdgeUsd: Double,
    val safetyMarginUsd: Double,
)

data class AegisAuthorizationToken(
    val authId: String,
    val idempotencyKey: String,
    val side: OrderSide,
    val approvedQty: Double,
    val reservedRiskUsd: Double,
    val reservedNotionalUsd: Double,
    val expiresAtEpochMs: Long,
    val hmacSignature: String,
    val ticketHash: String = "",
    val policyRevision: String = ProductionSafetyEnvelope.POLICY_REVISION,
)

data class VultureOrder(
    val orderId: String,
    val authId: String,
    val side: OrderSide,
    val requestedQty: Double,
    val filledQty: Double,
    val avgFillPrice: Double,
    val feeUsd: Double,
    val state: OrderState,
    val latencyMs: Long,
    val venueOrderRef: String = "PAPER-SIM",
)

data class PaperPosition(
    val positionId: String,
    val symbol: String,
    val strategyId: String,
    val agentId: String,
    val qty: Double,
    val entryPrice: Double,
    val entryFeeUsd: Double,
    val stopLossPrice: Double,
    val takeProfitPrice: Double,
    val trailingHighPrice: Double,
    val openedAtEpochMs: Long = System.currentTimeMillis(),
    val maxHoldMs: Long = 45L * 60_000L, // 9 x 5m bars deterministic time-stop
)

data class SpecialistAgent(
    val id: String,
    val domain: String,
    val objective: String,
    val confidence: Double,
    val netExpectancyUsd: Double,
    val heartbeatMs: Long,
    val quarantined: Boolean = false,
    val researchOnly: Boolean = false,
)

data class SurvivalScenario(
    val name: String,
    val stressSpec: String,
    val stressedNetPf: Double,
    val stressedMaxDdPct: Double,
    val survived: Boolean,
)

data class WalletCustodyAsset(
    val assetCode: String,
    val label: String,
    val venue: String,
    val availableUnits: Double,
    val reservedUnits: Double,
    val usdValuation: Double,
    val custodyPolicy: String,
)

enum class KrakenFeeTier(
    val label: String,
    val volumeReq: String,
    val makerRate: Double,
    val takerRate: Double,
) {
    TIER_1("Tier 1 ($0+)", "$0+", 0.0040, 0.0080),
    TIER_2("Tier 2 ($2.5k+)", "$2.5k+", 0.0030, 0.0060),
    TIER_3("Tier 3 ($10k+)", "$10k+", 0.0022, 0.0038),
    PRO_1("Pro 1 ($50k+)", "$50k+", 0.0014, 0.0024),
    PRO_5("Pro 5 ($10M+)", "$10M+", 0.0000, 0.0005),
}

data class ExchangeConnectorState(
    val venue: String = "KRAKEN",
    val publicFeedConnected: Boolean = false,
    val feedLatencyMs: Long = 0L,
    val feedError: String? = null,
    val apiKeyConfigured: Boolean = false,
    val maskedKeyPreview: String = "",
    val selectedFeeTier: KrakenFeeTier = KrakenFeeTier.TIER_1,
    val makerFeePct: Double = 0.40,
    val takerFeePct: Double = 0.80,
    val liveBalanceSyncTime: String? = null,
    val lastLiveOrderRef: String? = null,
)

data class PairTickerQuote(
    val symbol: String,
    val lastPrice: Double,
    val change24hPct: Double,
    val volume24hBase: Double,
    val isLive: Boolean,
)

data class OrganismPulseEvent(
    val id: String,
    val timeLabel: String,
    val layer: String,
    val message: String,
    val tone: String, // "OK", "WARN", "ALERT", "ALPHA"
)

data class MicrostructureIntel(
    val orderBookImbalance: Double, // -1.0 (ask heavy) .. +1.0 (bid heavy)
    val microprice: Double,
    val spreadBps: Double,
    val realizedVolBps: Double,
    val vwap: Double,
    val driftPsi: Double,
    val convictionScore: Double, // 0..100
)

data class PipelineCycleReport(
    val traceId: String,
    val regime: MarketRegime,
    val mambaOverlay: MambaOverlay?,
    val proposal: TradeProposal?,
    val midas: MidasAssessment?,
    val aegisApproved: Boolean,
    val aegisReason: String,
    val aegisAudit: AegisGateAudit? = null,
    val vultureOrder: VultureOrder?,
    val p50LatencyMs: Long,
    val p95LatencyMs: Long,
    val p99LatencyMs: Long,
    val summary: String,
)

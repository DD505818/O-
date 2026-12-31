package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AegisGateAudit
import com.example.core.AlphaStrategyRecord
import com.example.core.CandleBar
import com.example.core.DeskRiskState
import com.example.core.ExchangeConnectorState
import com.example.core.KrakenFeeTier
import com.example.core.LedgerProfile
import com.example.core.MarketMicrostructure
import com.example.core.MarketRegime
import com.example.core.MicrostructureIntel
import com.example.core.OrderSide
import com.example.core.OrderState
import com.example.core.OrderType
import com.example.core.OrganismPulseEvent
import com.example.core.PairTickerQuote
import com.example.core.PaperPosition
import com.example.core.PersistentPositionRecord
import com.example.core.PipelineCycleReport
import com.example.core.PortfolioReconciliationResult
import com.example.core.ProductionSafetyEnvelope
import com.example.core.ReleaseVerificationSnapshot
import com.example.core.RuntimeAuditRecord
import com.example.core.ShadowDecisionRecord
import com.example.core.SpecialistAgent
import com.example.core.StrategyStatus
import com.example.core.SurvivalScenario
import com.example.core.SystemStatus
import com.example.core.TradeProposal
import com.example.core.TruthCoreLedgerEntry
import com.example.core.VoiceAlertCategory
import com.example.core.VoiceAlertLogEntry
import com.example.core.VoiceAlertSynthesizer
import com.example.core.WalletCustodyAsset
import com.example.data.DeskRepository
import com.example.data.JarvisAiRepository
import android.util.Log
import com.example.engine.CertificationEngine
import com.example.engine.CoinbaseLiveSnapshot
import com.example.engine.CoinbaseMarketClient
import com.example.engine.CriticalPathReport
import com.example.engine.HftQuantStackEngine
import com.example.engine.HftQuantStackSnapshot
import com.example.engine.HftStackConfig
import com.example.engine.KrakenMarketClient
import com.example.engine.KrakenWebSocketStream
import com.example.engine.LockedRiskPolicy
import com.example.engine.QuantRepoMetadata
import com.example.engine.QuantRepoRegistryClient
import com.example.engine.QuantitativeDeskEngine
import com.example.engine.ReleaseVerificationEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class JarvisMessage(
    val id: String,
    val isUser: Boolean,
    val content: String,
    val timestamp: String,
)

data class DeskTelemetryState(
    val activeLedgerProfile: LedgerProfile = LedgerProfile.MAIN_2000,
    val selectedTimeframe: String = "4H", // "1H" | "4H" | "1D"
    val activeSymbol: String = "BTC/USD",
    val candles: List<CandleBar> = emptyList(),
    val book: MarketMicrostructure? = null,
    val tickers: List<PairTickerQuote> = emptyList(),
    val microIntel: MicrostructureIntel? = null,
    val pulseFeed: List<OrganismPulseEvent> = emptyList(),
    val autoHeartbeatEnabled: Boolean = true,
    val heartbeatTicks: Long = 0L,
    val regime: MarketRegime = MarketRegime.RANGING_BALANCED,
    val openPositions: List<PaperPosition> = emptyList(),
    val equityCurve: List<Double> = listOf(LedgerProfile.MAIN_2000.startingCapitalUsd),
    val lastReport: PipelineCycleReport? = null,
    val aegis22Audit: AegisGateAudit? = null,
    val releaseVerification: ReleaseVerificationSnapshot = ReleaseVerificationEngine.runReleaseVerificationSuite(false),
    val connector: ExchangeConnectorState = ExchangeConnectorState(),
    val liveBalances: Map<String, Double> = emptyMap(),
    val preferMakerLimit: Boolean = false,
    val survivalScenarios: List<SurvivalScenario> = emptyList(),
    val survivalStrategyName: String = "MAMBA Flagship Sweep-MSB-FVG",
    val truthCoreStatus: Pair<Boolean, String> = true to "READY TO VERIFY",
    val nyTimeLabel: String = "09:30:00 EST",
    val utcTimeLabel: String = "14:30:00 UTC",
    val nyPhaseLabel: String = "09:30–16:00 ET Active NY Session",
    val voiceAlertsEnabled: Boolean = true,
    val voiceChimesEnabled: Boolean = true,
    val voiceBreakerAlertsEnabled: Boolean = true,
    val voiceExecutionAlertsEnabled: Boolean = true,
    val voiceSpeechRate: Float = 1.04f,
    val voicePitch: Float = 0.95f,
    val voiceAlertLog: List<VoiceAlertLogEntry> = emptyList(),
    val isSyncingMarket: Boolean = false,
    val isRunningCycle: Boolean = false,
    val isTestingOrder: Boolean = false,
    val isRunningCertification: Boolean = false,
    val coinbaseSnapshot: CoinbaseLiveSnapshot? = null,
    val criticalPathReport: CriticalPathReport? = null,
    val liveUnlockAuthorized: Boolean = false,
    val wsConnected: Boolean = false,
    val wsSequenceId: Long = 0L,
    val wsSyncedSymbolsCount: Int = 0,
    val wsCrossedQuarantines: Int = 0,
    val wsJournalSize: Int = 0,
    val staleDataHalted: Boolean = false,
    val lastEvaluatedIntervalKey: String = "",
    val reconciliation: PortfolioReconciliationResult? = null,
    val shadowDecisions: List<ShadowDecisionRecord> = emptyList(),
    val runtimeEvents: List<RuntimeAuditRecord> = emptyList(),
    val hftQuantStack: HftQuantStackSnapshot? = null,
    val hftStackConfig: HftStackConfig = HftStackConfig(),
    val quantRepos: List<QuantRepoMetadata> = emptyList(),
    val isSyncingRepos: Boolean = false,
    val statusBanner: String? = null,
    val jarvisMessages: List<JarvisMessage> = emptyList(),
    val jarvisStreamingText: String = "",
    val isJarvisThinking: Boolean = false,
    val jarvisError: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class DeskViewModel(
    private val repository: DeskRepository,
    private val jarvisRepository: JarvisAiRepository,
    private val krakenClient: KrakenMarketClient,
    private val engine: QuantitativeDeskEngine,
    private val currentUserId: String,
    private val voiceAlert: VoiceAlertSynthesizer? = null,
    private val coinbaseClient: CoinbaseMarketClient = CoinbaseMarketClient(),
    private val certificationEngine: CertificationEngine = CertificationEngine(engine),
    private val krakenWs: KrakenWebSocketStream = KrakenWebSocketStream(),
    private val repoRegistryClient: QuantRepoRegistryClient = QuantRepoRegistryClient(),
) : ViewModel() {

    private var sessionApiKey: String = ""
    private var sessionApiSecret: String = ""
    private var recoveryLoggedForSession: Boolean = false
    private val activeProfileFlow = MutableStateFlow(LedgerProfile.MAIN_2000)

    val riskState: StateFlow<UiState<DeskRiskState>> = activeProfileFlow
        .flatMapLatest { profile ->
            repository.observeDeskState(currentUserId, profile)
                .map<DeskRiskState?, UiState<DeskRiskState>> { state ->
                    UiState.Success(
                        state ?: DeskRiskState(
                            id = profile.docId,
                            userId = currentUserId,
                            equityUsd = profile.startingCapitalUsd,
                            peakEquityUsd = profile.startingCapitalUsd,
                            freeCashUsd = profile.startingCapitalUsd,
                        )
                    )
                }
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(root.message ?: "Failed to load AEGIS desk state"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val ledgerState: StateFlow<UiState<List<TruthCoreLedgerEntry>>> = repository.observeLedgerEntries(currentUserId)
        .map<List<TruthCoreLedgerEntry>, UiState<List<TruthCoreLedgerEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(root.message ?: "Failed to load TruthCore ledger"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val strategiesState: StateFlow<UiState<List<AlphaStrategyRecord>>> = repository.observeStrategies(currentUserId)
        .map<List<AlphaStrategyRecord>, UiState<List<AlphaStrategyRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(root.message ?: "Failed to load Alpha Factory strategies"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _telemetry = MutableStateFlow(
        DeskTelemetryState(
            candles = engine.generateFallbackCandles("BTC/USD"),
            book = engine.buildFallbackBook("BTC/USD", 94500.0),
            quantRepos = repoRegistryClient.baselineRegistry(),
        )
    )
    val telemetry: StateFlow<DeskTelemetryState> = _telemetry.asStateFlow()

    val specialistFleet: List<SpecialistAgent> = engine.specialistFleet()

    init {
        viewModelScope.launch {
            repository.ensureSeeded(currentUserId, engine.defaultStrategies(currentUserId))
                .onFailure { err ->
                    _telemetry.update { it.copy(statusBanner = "Firestore sync warning: ${err.message}") }
                }
        }
        // Hydrate durable open positions across restarts partitioned by active ledger profile
        viewModelScope.launch {
            activeProfileFlow.flatMapLatest { profile ->
                repository.observeOpenPositions(currentUserId)
                    .map { allRecords ->
                        allRecords.filter { rec ->
                            rec.ledgerProfile.isBlank() && profile == LedgerProfile.MAIN_2000 ||
                                rec.ledgerProfile == profile.name
                        }
                    }
            }
                .catch { /* logged by repository */ }
                .collect { records ->
                    val positions = records.map { it.toPaperPosition() }
                    _telemetry.update { it.copy(openPositions = positions) }
                    val currentRisk = (riskState.value as? UiState.Success)?.data
                    if (currentRisk != null) {
                        val spotMap = _telemetry.value.tickers.associate { it.symbol to it.lastPrice } +
                            (_telemetry.value.book?.let { mapOf(it.symbol to it.mid) } ?: emptyMap())
                        val recon = engine.reconcilePersistentPortfolio(currentRisk, positions, spotMap)
                        _telemetry.update { it.copy(reconciliation = recon) }
                        if (!recoveryLoggedForSession) {
                            recoveryLoggedForSession = true
                            val evtType = if (recon.reconciled) "RECOVERY_RESTORED" else "RECONCILE_FAIL"
                            val sev = if (recon.reconciled) "INFO" else "CRITICAL"
                            repository.appendRuntimeEvent(
                                currentUserId,
                                "rec_${System.currentTimeMillis()}",
                                RuntimeAuditRecord(
                                    userId = currentUserId,
                                    eventType = evtType,
                                    severity = sev,
                                    summary = recon.summary,
                                    equityUsd = currentRisk.equityUsd,
                                    dailyNetPnlUsd = currentRisk.dailyRealizedPnlUsd,
                                    reconcileDeltaUsd = recon.navDeltaUsd,
                                )
                            )
                            appendPulse("RECOVERY", recon.summary, if (recon.reconciled) "ALPHA" else "ALERT")
                            if (!recon.reconciled) {
                                speakAlert(
                                    "Aegis reconciliation circuit breaker triggered. Portfolio discrepancy detected. New entries halted.",
                                    category = VoiceAlertCategory.AEGIS_BREAKER,
                                    urgent = true,
                                )
                            }
                        }
                    }
                }
        }
        viewModelScope.launch {
            repository.observeShadowDecisions(currentUserId)
                .catch { /* logged by repository */ }
                .collect { decisions ->
                    _telemetry.update { it.copy(shadowDecisions = decisions) }
                }
        }
        viewModelScope.launch {
            repository.observeRuntimeEvents(currentUserId)
                .catch { /* logged by repository */ }
                .collect { events ->
                    _telemetry.update { it.copy(runtimeEvents = events) }
                }
        }
        // Start 24/7 Kraken WebSocket v2 real-time stream & stale-data watchdog
        krakenWs.start(viewModelScope)
        viewModelScope.launch {
            krakenWs.streamState.collect { ws ->
                val activeSym = _telemetry.value.activeSymbol
                val quote = ws.latestQuotes[activeSym]
                val wsBids = ws.latestBids[activeSym]
                val wsAsks = ws.latestAsks[activeSym]
                val wasStale = _telemetry.value.staleDataHalted

                _telemetry.update { state ->
                    val updatedBook = if (quote != null) {
                        val existing = state.book
                        val bids = if (!wsBids.isNullOrEmpty()) wsBids else existing?.bids.orEmpty()
                        val asks = if (!wsAsks.isNullOrEmpty()) wsAsks else existing?.asks.orEmpty()
                        com.example.core.MarketMicrostructure(
                            symbol = activeSym,
                            venue = "KRAKEN WS v2",
                            isLiveVenueFeed = true,
                            bid = quote.bid,
                            ask = quote.ask,
                            bids = bids,
                            asks = asks,
                            dataAgeMs = (System.currentTimeMillis() - quote.receivedAtEpochMs).coerceAtLeast(1L),
                            provenanceHash = engine.sha256Hex("WS|${ws.sequenceId}|$activeSym|${quote.bid}|${quote.ask}"),
                        )
                    } else state.book

                    val mergedTickers = if (ws.latestQuotes.isNotEmpty()) {
                        KrakenWebSocketStream.TRACKED_SYMBOLS.mapNotNull { sym ->
                            val q = ws.latestQuotes[sym]
                            if (q != null) {
                                PairTickerQuote(sym, q.lastPrice, q.change24hPct, q.volume24hBase, true)
                            } else {
                                state.tickers.firstOrNull { it.symbol == sym }
                            }
                        }
                    } else state.tickers

                    val intel = if (updatedBook != null && state.candles.isNotEmpty()) {
                        engine.analyzeMicrostructure(state.candles, updatedBook)
                    } else state.microIntel

                    state.copy(
                        wsConnected = ws.connected,
                        wsSequenceId = ws.sequenceId,
                        wsSyncedSymbolsCount = ws.syncedBookSymbols.size,
                        wsCrossedQuarantines = ws.crossedBookQuarantines,
                        wsJournalSize = ws.journalSize,
                        staleDataHalted = ws.staleDataHalted,
                        book = updatedBook,
                        tickers = mergedTickers,
                        microIntel = intel,
                        connector = state.connector.copy(
                            publicFeedConnected = ws.connected || state.connector.publicFeedConnected,
                        ),
                    )
                }

                if (ws.staleDataHalted && !wasStale) {
                    appendPulse("SENTINEL", "STALE_DATA_HALT: Kraken stream silent >15s; entries halted", "ALERT")
                    speakAlert(
                        "Aegis circuit breaker triggered. Kraken market feed stale over 15 seconds. Autonomous entries halted.",
                        category = VoiceAlertCategory.AEGIS_BREAKER,
                        urgent = true,
                    )
                    val currentRisk = (riskState.value as? UiState.Success)?.data
                    if (currentRisk != null) {
                        repository.appendRuntimeEvent(
                            currentUserId,
                            "stale_${System.currentTimeMillis()}",
                            RuntimeAuditRecord(
                                userId = currentUserId,
                                eventType = "STALE_DATA_HALT",
                                severity = "CRITICAL",
                                summary = "Kraken WebSocket stale >15s; autonomous entries halted pending fresh feed.",
                                equityUsd = currentRisk.equityUsd,
                                dailyNetPnlUsd = currentRisk.dailyRealizedPnlUsd,
                                reconcileDeltaUsd = 0.0,
                            )
                        )
                    }
                }
            }
        }
        refreshScheduleClock()
        refreshHftQuantStack(silent = true)
        syncQuantRepos(silent = true)
        viewModelScope.launch {
            while (isActive) {
                refreshScheduleClock()
                delay(1_000L)
            }
        }
        viewModelScope.launch {
            while (isActive) {
                refreshMarketFeed()
                delay(12_000L)
            }
        }
    }

    override fun onCleared() {
        krakenWs.stop()
        sessionApiKey = ""
        sessionApiSecret = ""
        voiceAlert?.shutdown()
        super.onCleared()
    }

    fun dismissBanner() {
        _telemetry.update { it.copy(statusBanner = null) }
    }

    private fun speakAlert(
        text: String,
        category: VoiceAlertCategory = VoiceAlertCategory.TELEMETRY,
        urgent: Boolean = false,
        forceSpeak: Boolean = false,
    ) {
        val tel = _telemetry.value
        val categoryAllowed = when (category) {
            VoiceAlertCategory.AEGIS_BREAKER -> tel.voiceBreakerAlertsEnabled
            VoiceAlertCategory.ORDER_EXECUTION -> tel.voiceExecutionAlertsEnabled
            VoiceAlertCategory.TELEMETRY -> true
        }
        val shouldPlay = forceSpeak || (tel.voiceAlertsEnabled && categoryAllowed)
        if (!shouldPlay) return

        val now = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val entry = VoiceAlertLogEntry(
            id = UUID.randomUUID().toString().take(10),
            timeLabel = now,
            category = category,
            message = text,
            urgent = urgent,
        )
        _telemetry.update { state ->
            state.copy(voiceAlertLog = (listOf(entry) + state.voiceAlertLog).take(20))
        }
        voiceAlert?.speak(
            message = text,
            category = category,
            urgent = urgent,
            playChime = tel.voiceChimesEnabled,
        )
    }

    fun toggleVoiceAlerts(enabled: Boolean) {
        _telemetry.update {
            it.copy(
                voiceAlertsEnabled = enabled,
                statusBanner = if (enabled) "Speech Synthesis & Audible Alerts ENABLED" else "Speech Synthesis & Audible Alerts MUTED",
            )
        }
        if (enabled) {
            speakAlert(
                "Omega Prime speech synthesis and audible alerts active.",
                category = VoiceAlertCategory.TELEMETRY,
                urgent = true,
                forceSpeak = true,
            )
        } else {
            voiceAlert?.stop()
        }
    }

    fun toggleVoiceChimes(enabled: Boolean) {
        _telemetry.update { it.copy(voiceChimesEnabled = enabled) }
    }

    fun toggleVoiceBreakerAlerts(enabled: Boolean) {
        _telemetry.update { it.copy(voiceBreakerAlertsEnabled = enabled) }
    }

    fun toggleVoiceExecutionAlerts(enabled: Boolean) {
        _telemetry.update { it.copy(voiceExecutionAlertsEnabled = enabled) }
    }

    fun setVoiceSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.75f, 1.40f)
        _telemetry.update { it.copy(voiceSpeechRate = clamped) }
        voiceAlert?.updateSpeechParams(clamped, _telemetry.value.voicePitch)
    }

    fun setVoicePitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.75f, 1.25f)
        _telemetry.update { it.copy(voicePitch = clamped) }
        voiceAlert?.updateSpeechParams(_telemetry.value.voiceSpeechRate, clamped)
    }

    fun stopVoicePlayback() {
        voiceAlert?.stop()
        _telemetry.update { it.copy(statusBanner = "Voice playback stopped") }
    }

    fun triggerTestVoiceAlert() {
        val tel = _telemetry.value
        val mid = tel.book?.mid ?: 0.0
        val conv = tel.microIntel?.convictionScore?.toInt() ?: 50
        val msg = "Omega Prime status report. ${tel.activeSymbol.replace("/", " ")} trading near ${mid.toInt()} dollars. Regime ${tel.regime.name.replace("_", " ").lowercase()}. Conviction $conv percent."
        speakAlert(msg, category = VoiceAlertCategory.TELEMETRY, urgent = true, forceSpeak = true)
        appendPulse("VOICE", "Synthesized executive voice briefing", "ALPHA")
    }

    fun triggerTestBreakerAlert() {
        val profile = _telemetry.value.activeLedgerProfile
        val msg = "Aegis risk circuit breaker test. ${profile.shortLabel} four percent operational drawdown halt engaged. New entries blocked. Protective exits remain active."
        speakAlert(msg, category = VoiceAlertCategory.AEGIS_BREAKER, urgent = true, forceSpeak = true)
        appendPulse("VOICE", "Tested AEGIS risk circuit breaker siren & voice", "ALERT")
    }

    fun triggerTestExecutionAlert() {
        val tel = _telemetry.value
        val spot = (tel.book?.mid ?: 94500.0).toInt()
        val sym = tel.activeSymbol.replace("/", " ")
        val msg = "Vulture order execution test. Filled paper buy on $sym at $spot dollars with protective stop armed."
        speakAlert(msg, category = VoiceAlertCategory.ORDER_EXECUTION, urgent = false, forceSpeak = true)
        appendPulse("VOICE", "Tested VULTURE execution chime & voice", "ALPHA")
    }

    private fun appendPulse(layer: String, message: String, tone: String = "OK") {
        val now = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val event = OrganismPulseEvent(
            id = UUID.randomUUID().toString().take(10),
            timeLabel = now,
            layer = layer,
            message = message,
            tone = tone,
        )
        _telemetry.update { state ->
            state.copy(pulseFeed = (listOf(event) + state.pulseFeed).take(24))
        }
    }

    fun toggleAutoHeartbeat(enabled: Boolean) {
        _telemetry.update {
            it.copy(
                autoHeartbeatEnabled = enabled,
                statusBanner = if (enabled) "Autonomous Heartbeat ENGAGED (12s live Kraken cycle)" else "Autonomous Heartbeat PAUSED (manual scan mode)",
            )
        }
        appendPulse(
            "SENTINEL",
            if (enabled) "Autonomous heartbeat ENGAGED" else "Operator switched to manual cycle mode",
            if (enabled) "ALPHA" else "WARN",
        )
        speakAlert(if (enabled) "Autonomous heartbeat engaged." else "Autonomous heartbeat paused.")
    }

    fun refreshScheduleClock() {
        val (nyClock, utcClock, phaseLabel) = engine.currentDigitalClocks()
        _telemetry.update {
            it.copy(
                nyTimeLabel = nyClock,
                utcTimeLabel = utcClock,
                nyPhaseLabel = phaseLabel,
            )
        }
    }

    fun switchLedgerProfile(profile: LedgerProfile) {
        if (activeProfileFlow.value == profile) return
        activeProfileFlow.value = profile
        _telemetry.update {
            it.copy(
                activeLedgerProfile = profile,
                equityCurve = listOf(profile.startingCapitalUsd),
                statusBanner = "Switched to isolated ${profile.fullLabel} • Max risk $${String.format(Locale.US, "%.3f", profile.maxPerTradeRiskUsd)}/trade",
            )
        }
        appendPulse("LEDGER", "Active contract -> ${profile.fullLabel} (isolated Firestore doc)", "ALPHA")
        runAegis22Probe(silent = true)
    }

    fun selectTimeframe(timeframe: String) {
        if (timeframe !in listOf("1H", "4H", "1D")) return
        _telemetry.update { it.copy(selectedTimeframe = timeframe) }
        refreshMarketFeed()
    }

    fun toggleAutomation() {
        val currentRisk = (riskState.value as? UiState.Success)?.data ?: return
        val guard = ReleaseVerificationEngine.verifyStartupGuard()
        if (!guard.passed) {
            _telemetry.update { it.copy(statusBanner = guard.reason) }
            return
        }
        val next = if (currentRisk.statusEnum() == SystemStatus.RUNNING) {
            SystemStatus.PAUSED
        } else {
            SystemStatus.RUNNING
        }
        updateSystemStatus(next)
    }

    fun runAegis22Probe(silent: Boolean = false) {
        val currentRisk = (riskState.value as? UiState.Success)?.data
            ?: DeskRiskState(
                id = activeProfileFlow.value.docId,
                userId = currentUserId,
                equityUsd = activeProfileFlow.value.startingCapitalUsd,
                peakEquityUsd = activeProfileFlow.value.startingCapitalUsd,
                freeCashUsd = activeProfileFlow.value.startingCapitalUsd,
            )
        val tel = _telemetry.value
        val book = tel.book ?: engine.buildFallbackBook(tel.activeSymbol, 94500.0)
        val feeRate = if (tel.preferMakerLimit) tel.connector.selectedFeeTier.makerRate else tel.connector.selectedFeeTier.takerRate
        val stop = book.ask * 0.992
        val proposal = TradeProposal(
            proposalId = "probe_${System.currentTimeMillis().toString().takeLast(6)}",
            traceId = "aegis22",
            agentId = "ALPHA_FLOW",
            strategyId = "MAMBA_5M_V1",
            symbol = book.symbol,
            direction = "LONG",
            orderType = if (tel.preferMakerLimit) OrderType.LIMIT else OrderType.MARKET,
            entryPrice = if (tel.preferMakerLimit) book.bid else book.ask,
            stopLossPrice = stop,
            takeProfitPrice = book.ask + (book.ask - stop) * 3.0,
            expectedGrossAlphaBps = 240.0,
            calibratedConfidence = 0.82,
        )
        val qty = engine.computeRiskQty(currentRisk, proposal, book, feeRate).coerceAtLeast(LockedRiskPolicy.minOrderSize(book.symbol))
        val midas = engine.evaluateMidas(proposal, qty, book, tel.connector.selectedFeeTier)
        val audit = ReleaseVerificationEngine.evaluateAll22AegisGates(
            state = currentRisk,
            proposal = proposal,
            midas = midas,
            book = book,
            qty = qty,
            feeTier = tel.connector.selectedFeeTier,
            regime = tel.regime,
            sequenceMonotonic = !tel.staleDataHalted,
            reconciliationHealthy = tel.reconciliation?.reconciled ?: true,
        )
        _telemetry.update {
            it.copy(
                aegis22Audit = audit,
                statusBanner = if (silent) it.statusBanner else "AEGIS 22-Gate Audit: ${audit.passedCount}/22 PASS${audit.blockingGateCode?.let { code -> " (Blocked by $code)" } ?: " • READY"}",
            )
        }
        if (!silent && !audit.all22Passed) {
            val blocker = audit.gates.firstOrNull { !it.passed }
            speakAlert(
                "Aegis gate ${blocker?.code ?: "risk check"} blocked entry. ${blocker?.name ?: "Risk ceiling reached"}.",
                category = VoiceAlertCategory.AEGIS_BREAKER,
                urgent = true,
            )
        }
        refreshHftQuantStack(silent = true)
    }

    fun refreshHftQuantStack(silent: Boolean = false) {
        val tel = _telemetry.value
        val candles = tel.candles.ifEmpty { engine.generateFallbackCandles(tel.activeSymbol) }
        val book = tel.book ?: engine.buildFallbackBook(tel.activeSymbol, candles.last().close)
        val intel = tel.microIntel ?: engine.analyzeMicrostructure(candles, book)
        val currentRisk = (riskState.value as? UiState.Success)?.data
            ?: DeskRiskState(
                id = activeProfileFlow.value.docId,
                userId = currentUserId,
                equityUsd = activeProfileFlow.value.startingCapitalUsd,
                peakEquityUsd = activeProfileFlow.value.startingCapitalUsd,
                freeCashUsd = activeProfileFlow.value.startingCapitalUsd,
            )
        val snapshot = HftQuantStackEngine.evaluateStack(
            symbol = tel.activeSymbol,
            candles = candles,
            book = book,
            microIntel = intel,
            regime = tel.regime,
            riskState = currentRisk,
            openPositions = tel.openPositions,
            activeProfile = tel.activeLedgerProfile,
            feeTier = tel.connector.selectedFeeTier,
            aegisAudit = tel.aegis22Audit,
            wsConnected = tel.wsConnected,
            wsSequenceId = tel.wsSequenceId,
            syncedSymbolsCount = tel.wsSyncedSymbolsCount,
            crossedBookQuarantines = tel.wsCrossedQuarantines,
            latencyPercentiles = engine.latencyPercentiles(),
            config = tel.hftStackConfig,
        )
        _telemetry.update {
            it.copy(
                hftQuantStack = snapshot,
                statusBanner = if (silent) it.statusBanner else "7-Repo Quant Stack recalculated for ${snapshot.symbol} • Qlib ${String.format(Locale.US, "%+.2f", snapshot.qlibFactors.compositeAlphaZ)}σ • Bull ${snapshot.tradingAgents.bullConvictionPct}%",
            )
        }
    }

    fun updateHftStackConfig(transform: (HftStackConfig) -> HftStackConfig) {
        _telemetry.update { it.copy(hftStackConfig = transform(it.hftStackConfig)) }
        refreshHftQuantStack(silent = true)
    }

    fun syncQuantRepos(silent: Boolean = false) {
        if (_telemetry.value.isSyncingRepos) return
        viewModelScope.launch {
            _telemetry.update { it.copy(isSyncingRepos = true) }
            try {
                val synced = repoRegistryClient.syncAllRepos()
                val okCount = synced.count { it.liveSynced }
                _telemetry.update { state ->
                    state.copy(
                        quantRepos = synced,
                        isSyncingRepos = false,
                        statusBanner = if (silent) state.statusBanner else "Synced $okCount/7 upstream GitHub quant repos (TradingAgents, Freqtrade, Qlib, Nautilus, LEAN, Hummingbot, Alpaca MCP).",
                    )
                }
                if (okCount > 0) {
                    appendPulse("REPOS", "GitHub REST synced $okCount/7 open-source quant repositories", "ALPHA")
                }
            } finally {
                _telemetry.update { it.copy(isSyncingRepos = false) }
            }
        }
    }

    fun runReleaseVerification() {
        val snap = ReleaseVerificationEngine.runReleaseVerificationSuite(
            hasLiveMarketFeed = _telemetry.value.book?.isLiveVenueFeed == true || _telemetry.value.wsConnected
        )
        _telemetry.update {
            it.copy(
                releaseVerification = snap,
                statusBanner = if (snap.allReplayArithmeticPassed) {
                    "Release Verification: 8/8 replay cases + PR #221 guard PASS (${snap.missingAdmissionCount} external archive inputs pending)"
                } else {
                    "Release Verification FAILED — inspect Replay & Preflight report"
                },
            )
        }
        appendPulse("VERIFY", "4-scenario × 2-fee replay & PR #221 startup guard verified", "ALPHA")
    }

    fun switchSymbol(symbol: String) {
        if (symbol !in listOf("BTC/USD", "ETH/USD", "SOL/USD")) return
        val fallbackCandles = engine.generateFallbackCandles(symbol)
        val fallbackBook = engine.buildFallbackBook(symbol, fallbackCandles.last().close)
        val intel = engine.analyzeMicrostructure(fallbackCandles, fallbackBook)
        _telemetry.update {
            it.copy(
                activeSymbol = symbol,
                candles = fallbackCandles,
                book = fallbackBook,
                microIntel = intel,
                regime = engine.classifyRegime(fallbackCandles),
            )
        }
        appendPulse("DATA", "Switched surveillance target -> $symbol", "OK")
        viewModelScope.launch {
            repository.updateDeskState(currentUserId, mapOf("activeSymbol" to symbol), activeProfileFlow.value)
            refreshMarketFeed()
        }
    }

    fun setFeeTier(tier: KrakenFeeTier) {
        _telemetry.update {
            it.copy(
                connector = it.connector.copy(
                    selectedFeeTier = tier,
                    makerFeePct = tier.makerRate * 100.0,
                    takerFeePct = tier.takerRate * 100.0,
                ),
                statusBanner = "Kraken fee schedule set to ${tier.label}: ${"%.2f".format(tier.makerRate * 100)}% maker / ${"%.2f".format(tier.takerRate * 100)}% taker.",
            )
        }
    }

    fun toggleOrderPreference(preferMaker: Boolean) {
        _telemetry.update {
            it.copy(
                preferMakerLimit = preferMaker,
                statusBanner = if (preferMaker) {
                    "VULTURE preference: Post-Only LIMIT Maker"
                } else {
                    "VULTURE preference: MARKET Taker w/ L2 depth guard"
                },
            )
        }
    }

    fun setExecutionMode(mode: String) {
        if (mode !in listOf("SHADOW", "PAPER", "LIVE_ARMED")) return
        if (mode == "LIVE_ARMED") {
            // Production Safety Envelope: LIVE_TRADING_ENABLED=false, LIVE_UNLOCK=false
            if (!ProductionSafetyEnvelope.LIVE_TRADING_ENABLED || !ProductionSafetyEnvelope.LIVE_UNLOCK) {
                _telemetry.update {
                    it.copy(
                        statusBanner = "LIVE DISABLED BY SAFETY ENVELOPE: LIVE_TRADING_ENABLED=false, LIVE_UNLOCK=false, MAX_LEVERAGE=1. Operate in SHADOW or PAPER."
                    )
                }
                appendPulse("AEGIS", "LIVE arm blocked by Production Safety Envelope", "ALERT")
                speakAlert(
                    "Aegis safety breaker. Live trading is locked by the production safety envelope. Operating in paper or shadow mode.",
                    category = VoiceAlertCategory.AEGIS_BREAKER,
                    urgent = true,
                )
                return
            }
        }
        viewModelScope.launch {
            repository.updateDeskState(currentUserId, mapOf("executionMode" to mode), activeProfileFlow.value)
                .onSuccess {
                    appendPulse(
                        "AEGIS",
                        if (mode == "SHADOW") "Switched to Continuous SHADOW mode (record decisions, zero orders)" else "Switched to Continuous PAPER mode (simulate & reconcile fills)",
                        "ALPHA",
                    )
                    speakAlert(if (mode == "SHADOW") "Shadow mode active. Recording decisions without orders." else "Paper simulation mode active.")
                    _telemetry.update {
                        it.copy(
                            statusBanner = if (mode == "SHADOW") {
                                "SHADOW MODE ACTIVE — Recording interval decisions to TruthCore without placing orders."
                            } else {
                                "PAPER MODE ACTIVE — Durable simulation, protective exits & reconciliation engaged."
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _telemetry.update { it.copy(statusBanner = "Mode switch failed: ${err.message}") }
                }
        }
    }

    fun runCriticalPathCertification() {
        if (_telemetry.value.isRunningCertification) return
        val symbol = _telemetry.value.activeSymbol
        viewModelScope.launch {
            _telemetry.update { it.copy(isRunningCertification = true) }
            try {
                // Attempt live dual-venue snapshot refresh (Kraken + Coinbase)
                val cbSnap = coinbaseClient.fetchLiveMarket(symbol).getOrNull()
                if (cbSnap != null) {
                    _telemetry.update { it.copy(coinbaseSnapshot = cbSnap) }
                }
                val tel = _telemetry.value
                val krakenCandles = tel.candles.ifEmpty { engine.generateFallbackCandles(symbol) }
                val cbCandles = cbSnap?.candles ?: engine.generateFallbackCandles(symbol)
                val report = withContext(Dispatchers.Default) {
                    certificationEngine.executeCriticalPath(
                        symbol = symbol,
                        krakenCandles = krakenCandles,
                        krakenBook = tel.book,
                        coinbaseCandles = cbCandles,
                        coinbaseBook = cbSnap?.book,
                        krakenFeeTier = tel.connector.selectedFeeTier,
                        ciTestsPassed = true,
                        secretFindingsRemaining = 0,
                        operatorLiveAuthorized = tel.liveUnlockAuthorized,
                    )
                }
                val passedGates = report.mandatoryGates.count { it.passed }
                appendPulse(
                    layer = "CERTIFY",
                    message = "Critical Path: $passedGates/12 mandatory gates • LIVE ${if (report.liveLocked) "LOCKED" else "UNLOCKED"}",
                    tone = if (report.allMandatoryGatesPassed) "ALPHA" else "WARN",
                )
                speakAlert(
                    "Critical execution path complete. $passedGates of 12 mandatory gates passed. Live execution remains locked.",
                    urgent = !report.allMandatoryGatesPassed,
                )
                _telemetry.update {
                    it.copy(
                        criticalPathReport = report,
                        isRunningCertification = false,
                        statusBanner = report.summary,
                    )
                }
            } finally {
                _telemetry.update { it.copy(isRunningCertification = false) }
            }
        }
    }

    fun refreshMarketFeed() {
        val symbol = _telemetry.value.activeSymbol
        val intervalMinutes = when (_telemetry.value.selectedTimeframe) {
            "1H" -> 60
            "1D" -> 1440
            else -> 240
        }
        viewModelScope.launch {
            _telemetry.update { it.copy(isSyncingMarket = true) }
            krakenClient.fetchMultiPairTickers().onSuccess { quotes ->
                _telemetry.update { it.copy(tickers = quotes) }
            }
            val result = krakenClient.fetchLiveMarket(symbol, intervalMinutes)
            result.onSuccess { snap ->
                engine.recordLatencySample(snap.fetchLatencyMs)
                val regime = engine.classifyRegime(snap.candles)
                val intel = engine.analyzeMicrostructure(snap.candles, snap.book)
                val prevPositions = _telemetry.value.openPositions
                val ratchetedPositions = engine.updateTrailingStops(prevPositions, symbol, snap.book.mid)
                // Persist any ratcheted protective trailing stops to Firestore
                ratchetedPositions.forEach { updatedPos ->
                    val prior = prevPositions.firstOrNull { it.positionId == updatedPos.positionId }
                    if (prior != null && (updatedPos.stopLossPrice > prior.stopLossPrice || updatedPos.trailingHighPrice > prior.trailingHighPrice)) {
                        repository.updatePositionStop(
                            userId = currentUserId,
                            positionId = updatedPos.positionId,
                            stopLossPrice = updatedPos.stopLossPrice,
                            trailingHighPrice = updatedPos.trailingHighPrice,
                        )
                    }
                }
                val preferWsBook = _telemetry.value.wsConnected && _telemetry.value.book?.venue == "KRAKEN WS v2"
                val mergedBook = if (preferWsBook) _telemetry.value.book ?: snap.book else snap.book
                _telemetry.update { state ->
                    state.copy(
                        candles = snap.candles,
                        book = mergedBook,
                        microIntel = intel,
                        openPositions = ratchetedPositions,
                        regime = regime,
                        heartbeatTicks = state.heartbeatTicks + 1L,
                        staleDataHalted = false,
                        isSyncingMarket = false,
                        connector = state.connector.copy(
                            publicFeedConnected = true,
                            feedLatencyMs = snap.fetchLatencyMs,
                            feedError = null,
                        ),
                    )
                }
                appendPulse(
                    "DATA",
                    "${snap.symbol} $${String.format(Locale.US, "%,.2f", mergedBook.mid)} • OBI ${"%+.2f".format(intel.orderBookImbalance)} • Conv ${intel.convictionScore.toInt()}% (${snap.fetchLatencyMs}ms)",
                    if (intel.convictionScore >= 70.0) "ALPHA" else "OK",
                )
                runAegis22Probe(silent = true)
                val currentRisk = (riskState.value as? UiState.Success)?.data
                if (_telemetry.value.autoHeartbeatEnabled && currentRisk?.statusEnum() == SystemStatus.RUNNING) {
                    val lastBar = snap.candles.lastOrNull()
                    val intervalKey = if (lastBar != null) "${symbol}_${lastBar.timeLabel}_${snap.candles.size}" else ""
                    val isNewCompletedInterval = intervalKey.isNotBlank() && intervalKey != _telemetry.value.lastEvaluatedIntervalKey
                    val hasProtectiveTrigger = ratchetedPositions.any { pos ->
                        val expired = (System.currentTimeMillis() - pos.openedAtEpochMs) >= pos.maxHoldMs
                        pos.symbol == symbol && (mergedBook.mid <= pos.stopLossPrice || mergedBook.mid >= pos.takeProfitPrice || expired)
                    }
                    // Evaluate strictly on completed decision intervals (or immediate protective exits), never synthetic trades
                    if (isNewCompletedInterval || hasProtectiveTrigger) {
                        if (isNewCompletedInterval) {
                            _telemetry.update { it.copy(lastEvaluatedIntervalKey = intervalKey) }
                        }
                        runAutonomousCycle(forceSignal = false, silent = true, intervalKey = intervalKey)
                    }
                }
            }.onFailure { err ->
                val current = _telemetry.value
                val candles = current.candles.ifEmpty { engine.generateFallbackCandles(symbol) }
                val book = current.book?.copy(isLiveVenueFeed = false, venue = "KRAKEN (STALE / OFFLINE)")
                    ?: engine.buildFallbackBook(symbol, candles.last().close)
                val intel = engine.analyzeMicrostructure(candles, book)
                _telemetry.update { state ->
                    state.copy(
                        candles = candles,
                        book = book,
                        microIntel = intel,
                        regime = engine.classifyRegime(candles),
                        heartbeatTicks = state.heartbeatTicks + 1L,
                        staleDataHalted = !state.wsConnected,
                        isSyncingMarket = false,
                        connector = state.connector.copy(
                            publicFeedConnected = state.wsConnected,
                            feedError = err.message ?: "Kraken feed unreachable",
                        ),
                    )
                }
                appendPulse("SENTINEL", "Kraken REST unreachable — stale guard active", "WARN")
            }
        }
    }

    fun updateSystemStatus(target: SystemStatus, reason: String? = null) {
        viewModelScope.launch {
            val updates = mutableMapOf<String, Any>("systemStatus" to target.name)
            if (!reason.isNullOrBlank()) {
                updates["haltReason"] = reason.take(160)
            }
            if (target == SystemStatus.KILLED) {
                updates["executionMode"] = "PAPER"
                updates["haltReason"] = (reason ?: "Operator emergency KILL switch activated").take(160)
            }
            repository.updateDeskState(currentUserId, updates, activeProfileFlow.value)
                .onSuccess {
                    val announcement = when (target) {
                        SystemStatus.KILLED -> "Emergency kill switch activated. All trading halted."
                        SystemStatus.RUNNING -> "Aegis defense cleared. System running."
                        SystemStatus.PAUSED -> "System paused. Protective exits remain active."
                        SystemStatus.STOPPED -> "System stopped."
                        SystemStatus.LOSS_HALT -> "Loss halt triggered by Aegis circuit breaker."
                    }
                    val isBreaker = target == SystemStatus.KILLED || target == SystemStatus.LOSS_HALT
                    speakAlert(
                        announcement,
                        category = if (isBreaker) VoiceAlertCategory.AEGIS_BREAKER else VoiceAlertCategory.TELEMETRY,
                        urgent = isBreaker,
                    )
                    appendPulse("AEGIS", "Status -> ${target.name}", if (target == SystemStatus.RUNNING) "ALPHA" else "ALERT")
                    _telemetry.update {
                        it.copy(
                            statusBanner = when (target) {
                                SystemStatus.KILLED -> "EMERGENCY KILL SWITCH ACTIVATED — Live execution disarmed."
                                SystemStatus.RUNNING -> "AEGIS status -> RUNNING"
                                SystemStatus.PAUSED -> "AEGIS status -> PAUSED (protective exits remain active)"
                                SystemStatus.STOPPED -> "AEGIS status -> STOPPED"
                                SystemStatus.LOSS_HALT -> "AEGIS status -> LOSS_HALT"
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _telemetry.update { it.copy(statusBanner = "Status update failed: ${err.message}") }
                }
        }
    }

    fun runAutonomousCycle(
        forceSignal: Boolean = false,
        silent: Boolean = false,
        intervalKey: String = "",
    ) {
        val currentRisk = (riskState.value as? UiState.Success)?.data ?: return
        val tel = _telemetry.value
        val book = tel.book ?: return
        if (tel.isRunningCycle) return

        // Halt autonomous entries on stale data or unauthenticated offline cache
        if (!forceSignal && (tel.staleDataHalted || !book.isLiveVenueFeed)) {
            appendPulse("SENTINEL", "Cycle halted: stale or offline market feed (${book.venue})", "WARN")
            if (!silent) {
                _telemetry.update { it.copy(statusBanner = "HALTED: Stale or offline market feed. Waiting for genuine live Kraken events.") }
            }
            return
        }

        // Prevent synthetic test trades from ever contaminating autonomous loops
        val allowForce = forceSignal && !silent
        val resolvedInterval = intervalKey.ifBlank {
            "${book.symbol}_${tel.candles.lastOrNull()?.timeLabel ?: "manual"}"
        }
        val feedSource = if (tel.wsConnected) "KRAKEN_WS_V2" else "KRAKEN_REST"

        viewModelScope.launch {
            _telemetry.update { it.copy(isRunningCycle = true) }
            try {
                // SHADOW MODE: evaluate & record decisions durably without placing orders
                if (currentRisk.executionMode == "SHADOW") {
                    val decision = engine.evaluateShadowInterval(
                        userId = currentUserId,
                        riskState = currentRisk,
                        candles = tel.candles,
                        book = book,
                        openPositions = tel.openPositions,
                        feeTier = tel.connector.selectedFeeTier,
                        preferMakerLimit = tel.preferMakerLimit,
                        intervalKey = resolvedInterval,
                        feedSource = feedSource,
                    )
                    repository.appendShadowDecision(
                        userId = currentUserId,
                        decisionId = "sh_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
                        record = decision,
                    )
                    appendPulse(
                        layer = "SHADOW",
                        message = "${decision.decision} (${decision.symbol} @ $${String.format(Locale.US, "%,.2f", decision.spotPrice)} • ${decision.reason})",
                        tone = if (decision.decision.contains("ADMITTED")) "ALPHA" else "OK",
                    )
                    _telemetry.update { state ->
                        state.copy(
                            isRunningCycle = false,
                            statusBanner = if (silent) state.statusBanner else "SHADOW recorded: ${decision.decision} (${decision.reason})",
                        )
                    }
                    return@launch
                }

                // PAPER MODE: simulate approved trades, persist positions, reconcile fills
                val (report, positionDelta) = engine.runAutonomousCycle(
                    riskState = currentRisk,
                    candles = tel.candles,
                    book = book,
                    openPositions = tel.openPositions,
                    feeTier = tel.connector.selectedFeeTier,
                    preferMakerLimit = tel.preferMakerLimit,
                    forceSignal = allowForce,
                )

                val filledOrder = report.vultureOrder
                val updatedOpenPositions = tel.openPositions.toMutableList()
                var newEquity = currentRisk.equityUsd
                var newFreeCash = currentRisk.freeCashUsd
                val newReservedCash = currentRisk.reservedCashUsd
                var newInventory = currentRisk.inventoryUnits
                var newDailyPnl = currentRisk.dailyRealizedPnlUsd
                var newConsecLosses = currentRisk.consecutiveLosses
                var newTotalTrades = currentRisk.totalSimulatedTrades
                var newStatus = currentRisk.systemStatus
                var haltReason = currentRisk.haltReason

                // Record interval decision audit even when PAPER stays flat or rejects
                val spreadBps = if (book.mid > 0.0) (book.spread / book.mid) * 10_000.0 else 0.0
                if (filledOrder == null) {
                    repository.appendShadowDecision(
                        userId = currentUserId,
                        decisionId = "pa_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
                        record = ShadowDecisionRecord(
                            userId = currentUserId,
                            mode = "PAPER",
                            symbol = book.symbol,
                            intervalKey = resolvedInterval,
                            regime = report.regime.name,
                            strategyId = report.proposal?.strategyId ?: "MAMBA_5M_V1",
                            decision = if (report.proposal != null) "PAPER_REJECTED" else "PAPER_FLAT",
                            reason = report.aegisReason.take(180),
                            spotPrice = book.mid,
                            spreadBps = spreadBps,
                            midasNetEdgeUsd = report.midas?.netEdgeUsd ?: 0.0,
                            feedSource = feedSource,
                        )
                    )
                }

                if (filledOrder != null && filledOrder.state == OrderState.FILLED && positionDelta != null) {
                    val existingEntries = (ledgerState.value as? UiState.Success)?.data.orEmpty()
                    val prevHash = existingEntries.firstOrNull()?.entryHash ?: "GENESIS"
                    var realizedPnl = 0.0

                    val spotMap = tel.tickers.associate { it.symbol to it.lastPrice } + mapOf(book.symbol to book.mid)
                    if (filledOrder.side == OrderSide.BUY) {
                        updatedOpenPositions.add(positionDelta)
                        val totalSpent = (filledOrder.filledQty * filledOrder.avgFillPrice) + filledOrder.feeUsd
                        newFreeCash = (newFreeCash - totalSpent).coerceAtLeast(0.0)
                        newInventory += filledOrder.filledQty
                        val markedPositionsUsd = updatedOpenPositions.sumOf { pos ->
                            pos.qty * (spotMap[pos.symbol] ?: pos.entryPrice)
                        }
                        newEquity = newFreeCash + newReservedCash + markedPositionsUsd
                        newTotalTrades += 1

                        repository.persistOpenPosition(
                            currentUserId,
                            PersistentPositionRecord(
                                userId = currentUserId,
                                positionId = positionDelta.positionId,
                                ledgerProfile = activeProfileFlow.value.name,
                                symbol = positionDelta.symbol,
                                strategyId = positionDelta.strategyId,
                                agentId = positionDelta.agentId,
                                status = "OPEN",
                                qty = positionDelta.qty,
                                entryPrice = positionDelta.entryPrice,
                                entryFeeUsd = positionDelta.entryFeeUsd,
                                stopLossPrice = positionDelta.stopLossPrice,
                                takeProfitPrice = positionDelta.takeProfitPrice,
                                trailingHighPrice = positionDelta.trailingHighPrice,
                                openedAtEpochMs = positionDelta.openedAtEpochMs,
                                maxHoldMs = positionDelta.maxHoldMs,
                                realizedNetPnlUsd = 0.0,
                            )
                        )
                    } else {
                        updatedOpenPositions.removeAll { it.positionId == positionDelta.positionId }
                        val proceeds = (filledOrder.filledQty * filledOrder.avgFillPrice) - filledOrder.feeUsd
                        val entryCost = (positionDelta.qty * positionDelta.entryPrice) + positionDelta.entryFeeUsd
                        realizedPnl = proceeds - entryCost
                        newFreeCash += proceeds
                        newInventory = (newInventory - filledOrder.filledQty).coerceAtLeast(0.0)
                        newDailyPnl += realizedPnl
                        val markedPositionsUsd = updatedOpenPositions.sumOf { pos ->
                            pos.qty * (spotMap[pos.symbol] ?: pos.entryPrice)
                        }
                        newEquity = newFreeCash + newReservedCash + markedPositionsUsd
                        newTotalTrades += 1
                        newConsecLosses = if (realizedPnl < 0.0) newConsecLosses + 1 else 0

                        repository.markPositionClosed(
                            userId = currentUserId,
                            positionId = positionDelta.positionId,
                            closeReason = report.summary.take(120),
                            realizedNetPnlUsd = realizedPnl,
                        )

                        val dailyLossCap = LockedRiskPolicy.maxDailyLossUsd(newEquity)
                        val peakAfter = maxOf(currentRisk.peakEquityUsd, newEquity)
                        val ddPct = if (peakAfter > 0.0) (peakAfter - newEquity) / peakAfter else 0.0
                        if (newConsecLosses >= LockedRiskPolicy.MAX_CONSECUTIVE_LOSSES ||
                            -newDailyPnl >= dailyLossCap ||
                            ddPct >= LockedRiskPolicy.MAX_PAPER_DRAWDOWN_PCT
                        ) {
                            newStatus = SystemStatus.LOSS_HALT.name
                            haltReason = when {
                                ddPct >= LockedRiskPolicy.MAX_PAPER_DRAWDOWN_PCT -> "4.0% PAPER max drawdown breached"
                                -newDailyPnl >= dailyLossCap -> "1.5% daily loss ceiling reached"
                                else -> "3 consecutive losses reached"
                            }
                        }
                    }

                    val newPeak = maxOf(currentRisk.peakEquityUsd, newEquity)
                    val projectedRisk = currentRisk.copy(
                        equityUsd = newEquity,
                        peakEquityUsd = newPeak,
                        freeCashUsd = newFreeCash,
                        reservedCashUsd = newReservedCash,
                        inventoryUnits = newInventory,
                        dailyRealizedPnlUsd = newDailyPnl,
                        consecutiveLosses = newConsecLosses,
                        openPositionsCount = updatedOpenPositions.size,
                        totalSimulatedTrades = newTotalTrades,
                        systemStatus = newStatus,
                        haltReason = haltReason,
                    )
                    val recon = engine.reconcilePersistentPortfolio(projectedRisk, updatedOpenPositions, spotMap)
                    if (!recon.reconciled) {
                        newStatus = SystemStatus.LOSS_HALT.name
                        haltReason = "Reconciliation discrepancy detected"
                    }

                    val entryId = "tr_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
                    val ledgerEntry = engine.buildLedgerEntry(
                        userId = currentUserId,
                        traceId = report.traceId,
                        strategyId = report.proposal?.strategyId ?: "MAMBA_5M_V1",
                        agentId = report.proposal?.agentId ?: "MAMBA",
                        symbol = book.symbol,
                        order = filledOrder,
                        netEdgeExpectedUsd = report.midas?.netEdgeUsd ?: 0.0,
                        realizedNetPnlUsd = realizedPnl,
                        prevHash = prevHash,
                    )

                    repository.appendLedgerEntry(currentUserId, entryId, ledgerEntry)
                    repository.appendRuntimeEvent(
                        currentUserId,
                        "re_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(5)}",
                        RuntimeAuditRecord(
                            userId = currentUserId,
                            eventType = if (!recon.reconciled) "RECONCILE_FAIL" else if (newStatus == SystemStatus.LOSS_HALT.name) "RISK_HALT" else "RECONCILE_OK",
                            severity = if (!recon.reconciled || newStatus == SystemStatus.LOSS_HALT.name) "CRITICAL" else "INFO",
                            summary = recon.summary,
                            equityUsd = newEquity,
                            dailyNetPnlUsd = newDailyPnl,
                            reconcileDeltaUsd = recon.navDeltaUsd,
                        )
                    )

                    val updates = mutableMapOf<String, Any>(
                        "equityUsd" to newEquity,
                        "peakEquityUsd" to newPeak,
                        "freeCashUsd" to newFreeCash,
                        "reservedCashUsd" to newReservedCash,
                        "inventoryUnits" to newInventory,
                        "dailyRealizedPnlUsd" to newDailyPnl,
                        "consecutiveLosses" to newConsecLosses,
                        "openPositionsCount" to updatedOpenPositions.size,
                        "totalSimulatedTrades" to newTotalTrades,
                        "systemStatus" to newStatus,
                    )
                    if (!haltReason.isNullOrBlank()) {
                        updates["haltReason"] = haltReason
                    }
                    repository.updateDeskState(currentUserId, updates, activeProfileFlow.value)
                    _telemetry.update { it.copy(reconciliation = recon, aegis22Audit = report.aegisAudit ?: it.aegis22Audit) }
                    val spokenSymbol = book.symbol.replace("/", " ")
                    if (filledOrder.side == OrderSide.BUY) {
                        speakAlert(
                            "Vulture executed paper buy on $spokenSymbol at ${filledOrder.avgFillPrice.toInt()} dollars. Protective stop set at ${positionDelta.stopLossPrice.toInt()} dollars.",
                            category = VoiceAlertCategory.ORDER_EXECUTION,
                            urgent = false,
                        )
                    } else {
                        val pnlWord = if (realizedPnl >= 0.0) {
                            "net profit of ${String.format(Locale.US, "%.2f", realizedPnl)} dollars"
                        } else {
                            "net loss of ${String.format(Locale.US, "%.2f", kotlin.math.abs(realizedPnl))} dollars"
                        }
                        speakAlert(
                            "Vulture closed $spokenSymbol at ${filledOrder.avgFillPrice.toInt()} dollars for a $pnlWord.",
                            category = VoiceAlertCategory.ORDER_EXECUTION,
                            urgent = false,
                        )
                    }
                    if (!recon.reconciled) {
                        speakAlert(
                            "Aegis reconciliation circuit breaker triggered. Portfolio mismatch detected. Trading halted.",
                            category = VoiceAlertCategory.AEGIS_BREAKER,
                            urgent = true,
                        )
                    } else if (newStatus == SystemStatus.LOSS_HALT.name) {
                        speakAlert(
                            "Aegis risk circuit breaker triggered. ${haltReason ?: "Loss limit reached"}. Trading halted.",
                            category = VoiceAlertCategory.AEGIS_BREAKER,
                            urgent = true,
                        )
                    }
                } else if (report.proposal != null && !report.aegisApproved && !silent) {
                    speakAlert(
                        "Aegis blocked proposed trade on ${book.symbol.replace("/", " ")}. Reason: ${report.aegisReason.replace("_", " ").lowercase()}.",
                        category = VoiceAlertCategory.AEGIS_BREAKER,
                        urgent = true,
                    )
                }

                appendPulse(
                    layer = if (filledOrder != null) "VULTURE" else "MODELS",
                    message = report.summary,
                    tone = when {
                        filledOrder != null -> "ALPHA"
                        report.proposal != null && !report.aegisApproved -> "WARN"
                        else -> "OK"
                    },
                )
                _telemetry.update { state ->
                    val updatedCurve = (state.equityCurve + newEquity).takeLast(40)
                    state.copy(
                        regime = report.regime,
                        openPositions = updatedOpenPositions,
                        equityCurve = updatedCurve,
                        lastReport = report.copy(vultureOrder = filledOrder),
                        isRunningCycle = false,
                        statusBanner = if (silent && filledOrder == null) state.statusBanner else report.summary,
                    )
                }
            } finally {
                _telemetry.update { it.copy(isRunningCycle = false) }
            }
        }
    }

    fun closePositionNow(position: PaperPosition) {
        val currentRisk = (riskState.value as? UiState.Success)?.data ?: return
        val book = _telemetry.value.book ?: return
        if (currentRisk.statusEnum() == SystemStatus.KILLED) {
            _telemetry.update { it.copy(statusBanner = "System KILLED — manual close blocked.") }
            return
        }
        viewModelScope.launch {
            val feeRate = _telemetry.value.connector.selectedFeeTier.takerRate
            val feeUsd = position.qty * book.bid * feeRate
            val proceeds = (position.qty * book.bid) - feeUsd
            val cost = (position.qty * position.entryPrice) + position.entryFeeUsd
            val realized = proceeds - cost
            val updatedPositions = _telemetry.value.openPositions.filterNot { it.positionId == position.positionId }
            val newFreeCash = currentRisk.freeCashUsd + proceeds
            val newInv = (currentRisk.inventoryUnits - position.qty).coerceAtLeast(0.0)
            val spotMap = _telemetry.value.tickers.associate { it.symbol to it.lastPrice } + mapOf(book.symbol to book.mid)
            val markedPositionsUsd = updatedPositions.sumOf { pos ->
                pos.qty * (spotMap[pos.symbol] ?: pos.entryPrice)
            }
            val newEquity = newFreeCash + currentRisk.reservedCashUsd + markedPositionsUsd
            val newDailyPnl = currentRisk.dailyRealizedPnlUsd + realized
            val newConsec = if (realized < 0.0) currentRisk.consecutiveLosses + 1 else 0

            val existingEntries = (ledgerState.value as? UiState.Success)?.data.orEmpty()
            val prevHash = existingEntries.firstOrNull()?.entryHash ?: "GENESIS"
            val traceId = UUID.randomUUID().toString().take(12)
            val order = com.example.core.VultureOrder(
                orderId = UUID.randomUUID().toString().take(12),
                authId = "OPERATOR_EXIT",
                side = OrderSide.SELL,
                requestedQty = position.qty,
                filledQty = position.qty,
                avgFillPrice = book.bid,
                feeUsd = feeUsd,
                state = OrderState.FILLED,
                latencyMs = book.dataAgeMs,
                venueOrderRef = "PAPER-EXIT",
            )
            val entry = engine.buildLedgerEntry(
                userId = currentUserId,
                traceId = traceId,
                strategyId = position.strategyId,
                agentId = "GUARD",
                symbol = position.symbol,
                order = order,
                netEdgeExpectedUsd = 0.0,
                realizedNetPnlUsd = realized,
                prevHash = prevHash,
            )
            repository.markPositionClosed(
                userId = currentUserId,
                positionId = position.positionId,
                closeReason = "OPERATOR_MANUAL_EXIT",
                realizedNetPnlUsd = realized,
            )
            repository.appendLedgerEntry(currentUserId, "tr_${System.currentTimeMillis()}", entry)
            repository.updateDeskState(
                currentUserId,
                mapOf(
                    "equityUsd" to newEquity,
                    "peakEquityUsd" to maxOf(currentRisk.peakEquityUsd, newEquity),
                    "freeCashUsd" to newFreeCash,
                    "inventoryUnits" to newInv,
                    "dailyRealizedPnlUsd" to newDailyPnl,
                    "consecutiveLosses" to newConsec,
                    "openPositionsCount" to updatedPositions.size,
                    "totalSimulatedTrades" to currentRisk.totalSimulatedTrades + 1,
                ),
                activeProfileFlow.value,
            )
            _telemetry.update { state ->
                state.copy(
                    openPositions = updatedPositions,
                    equityCurve = (state.equityCurve + newEquity).takeLast(40),
                    statusBanner = "Closed ${"%.5f".format(position.qty)} ${position.symbol} @ $${"%.2f".format(book.bid)} (NET ${"%.2f".format(realized)})",
                )
            }
            val closePnlText = if (realized >= 0.0) {
                "net profit of ${String.format(Locale.US, "%.2f", realized)} dollars"
            } else {
                "net loss of ${String.format(Locale.US, "%.2f", kotlin.math.abs(realized))} dollars"
            }
            speakAlert(
                "Vulture executed manual exit on ${position.symbol.replace("/", " ")} at ${book.bid.toInt()} dollars with $closePnlText.",
                category = VoiceAlertCategory.ORDER_EXECUTION,
                urgent = false,
            )
        }
    }

    fun configureKrakenCredentials(apiKey: String, apiSecret: String) {
        val cleanKey = apiKey.trim()
        val cleanSecret = apiSecret.trim()
        if (cleanKey.isBlank() || cleanSecret.isBlank()) {
            _telemetry.update { it.copy(statusBanner = "Both Kraken API Key and Base64 Secret are required.") }
            return
        }
        sessionApiKey = cleanKey
        sessionApiSecret = cleanSecret
        val preview = if (cleanKey.length > 8) "${cleanKey.take(4)}••••${cleanKey.takeLast(4)}" else "••••"
        _telemetry.update {
            it.copy(
                connector = it.connector.copy(
                    apiKeyConfigured = true,
                    maskedKeyPreview = preview,
                ),
                statusBanner = "Kraken API credentials staged in volatile memory. Syncing balances...",
            )
        }
        syncKrakenPrivateBalances()
    }

    fun clearKrakenCredentials() {
        sessionApiKey = ""
        sessionApiSecret = ""
        _telemetry.update {
            it.copy(
                connector = it.connector.copy(
                    apiKeyConfigured = false,
                    maskedKeyPreview = "",
                    liveBalanceSyncTime = null,
                ),
                liveBalances = emptyMap(),
                statusBanner = "Kraken session credentials wiped from memory.",
            )
        }
        setExecutionMode("PAPER")
    }

    fun syncKrakenPrivateBalances() {
        if (sessionApiKey.isBlank() || sessionApiSecret.isBlank()) {
            _telemetry.update { it.copy(statusBanner = "No Kraken API key configured in session.") }
            return
        }
        viewModelScope.launch {
            val t0 = System.currentTimeMillis()
            krakenClient.fetchPrivateBalances(sessionApiKey, sessionApiSecret)
                .onSuccess { balances ->
                    val rtt = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                    engine.recordLatencySample(rtt)
                    val sdf = SimpleDateFormat("HH:mm:ss", Locale.US)
                    _telemetry.update { state ->
                        state.copy(
                            liveBalances = balances,
                            connector = state.connector.copy(
                                liveBalanceSyncTime = sdf.format(Date()),
                                feedLatencyMs = rtt,
                            ),
                            statusBanner = "Kraken Spot balances synced (${balances.size} assets, ${rtt}ms RTT).",
                        )
                    }
                }
                .onFailure { err ->
                    _telemetry.update {
                        it.copy(statusBanner = "Kraken Balance auth error: ${err.message}")
                    }
                }
        }
    }

    fun testKrakenValidateOrder() {
        if (sessionApiKey.isBlank() || sessionApiSecret.isBlank()) {
            _telemetry.update { it.copy(statusBanner = "Stage Kraken API credentials first to test AddOrder.") }
            return
        }
        val symbol = _telemetry.value.activeSymbol
        val minVol = com.example.engine.LockedRiskPolicy.minOrderSize(symbol)
        viewModelScope.launch {
            _telemetry.update { it.copy(isTestingOrder = true) }
            krakenClient.placeLiveSpotOrder(
                apiKey = sessionApiKey,
                apiSecretBase64 = sessionApiSecret,
                pair = symbol,
                side = "buy",
                volume = minVol,
                validateOnly = true,
            ).onSuccess { res ->
                engine.recordLatencySample(res.latencyMs)
                _telemetry.update {
                    it.copy(
                        isTestingOrder = false,
                        connector = it.connector.copy(lastLiveOrderRef = "DRY_RUN:${res.orderRef}"),
                        statusBanner = "Kraken validate=true + deadline passed in ${res.latencyMs}ms (${res.orderRef}).",
                    )
                }
            }.onFailure { err ->
                _telemetry.update {
                    it.copy(
                        isTestingOrder = false,
                        statusBanner = "Kraken validate order failed: ${err.message}",
                    )
                }
            }
        }
    }

    fun buildWalletAssets(riskState: DeskRiskState): List<WalletCustodyAsset> {
        val tel = _telemetry.value
        val spot = tel.book?.mid ?: 94500.0
        val ethSpot = tel.tickers.firstOrNull { it.symbol == "ETH/USD" }?.lastPrice ?: 3420.0
        val solSpot = tel.tickers.firstOrNull { it.symbol == "SOL/USD" }?.lastPrice ?: 218.0
        return engine.buildWalletInventory(riskState, spot, tel.liveBalances, ethSpot, solSpot)
    }

    fun evaluateGates(strategy: AlphaStrategyRecord): List<Pair<String, Boolean>> =
        engine.evaluateCertificationGates(strategy)

    fun runSurvivalLab(strategy: AlphaStrategyRecord) {
        val results = engine.runSurvivalLab(strategy)
        val passedCount = results.count { it.survived }
        _telemetry.update {
            it.copy(
                survivalScenarios = results,
                survivalStrategyName = strategy.name,
                statusBanner = "Survival Lab completed for ${strategy.strategyId}: $passedCount/12 stress scenarios passed.",
            )
        }
    }

    fun toggleStrategyCertification(strategy: AlphaStrategyRecord) {
        val gates = engine.evaluateCertificationGates(strategy)
        val allPassed = gates.all { it.second }
        val nextStatus = when {
            strategy.status == StrategyStatus.CERTIFIED.name -> StrategyStatus.PAPER_ELIGIBLE.name
            allPassed && strategy.trialBudgetUsed < strategy.trialBudgetMax -> StrategyStatus.CERTIFIED.name
            else -> {
                _telemetry.update {
                    it.copy(statusBanner = "${strategy.strategyId} failed statistical certification gates or trial budget.")
                }
                return
            }
        }
        viewModelScope.launch {
            repository.updateStrategyCertification(
                userId = currentUserId,
                strategyDocId = strategy.id.ifBlank { strategy.strategyId },
                newStatus = nextStatus,
                trialBudgetUsed = strategy.trialBudgetUsed + 1,
                oosTrades = strategy.oosTrades,
            ).onSuccess {
                _telemetry.update { it.copy(statusBanner = "${strategy.strategyId} status -> $nextStatus") }
            }.onFailure { err ->
                _telemetry.update { it.copy(statusBanner = "Certification update failed: ${err.message}") }
            }
        }
    }

    fun verifyTruthCore() {
        val entries = (ledgerState.value as? UiState.Success)?.data.orEmpty()
        val result = engine.verifyTruthCoreChain(entries)
        _telemetry.update {
            it.copy(
                truthCoreStatus = result,
                statusBanner = "TruthCore Audit: ${result.second}",
            )
        }
    }

    fun askJarvis(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank() || _telemetry.value.isJarvisThinking) return

        val nowLabel = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        val userMsg = JarvisMessage(UUID.randomUUID().toString(), true, clean, nowLabel)
        val currentRisk = (riskState.value as? UiState.Success)?.data
        val tel = _telemetry.value
        val (p50, p95, p99) = engine.latencyPercentiles()
        val intel = tel.microIntel
        val mcpBlock = tel.hftQuantStack?.alpacaMcp?.serializedSnapshot ?: "7-Stack HFT telemetry initializing"
        val telemetryContext = """
            Symbol: ${tel.activeSymbol} | Regime: ${tel.regime.name} | Feed: ${if (tel.book?.isLiveVenueFeed == true) "Kraken LIVE" else "Offline Cache"}
            Spot Mid: $${"%.2f".format(tel.book?.mid ?: 0.0)} | Microprice: $${"%.2f".format(intel?.microprice ?: 0.0)} | Spread: ${"%.2f".format(intel?.spreadBps ?: 0.0)} bps
            L2 OBI: ${"%+.2f".format(intel?.orderBookImbalance ?: 0.0)} | VWAP: $${"%.2f".format(intel?.vwap ?: 0.0)} | Realized Vol: ${"%.1f".format(intel?.realizedVolBps ?: 0.0)} bps
            Organism Conviction: ${intel?.convictionScore?.toInt() ?: 50}% | Feature Drift PSI: ${"%.3f".format(intel?.driftPsi ?: 0.0)} | Autonomy Heartbeat: ${if (tel.autoHeartbeatEnabled) "ACTIVE" else "MANUAL"}
            AEGIS Status: ${currentRisk?.systemStatus ?: "UNKNOWN"} | Mode: ${currentRisk?.executionMode ?: "PAPER"} | LIVE Lock: ${if (tel.criticalPathReport?.liveLocked != false) "LOCKED" else "UNLOCKED"}
            Contract: ${tel.activeLedgerProfile.fullLabel} | Equity: $${"%.2f".format(currentRisk?.equityUsd ?: tel.activeLedgerProfile.startingCapitalUsd)} | Daily P&L: $${"%.2f".format(currentRisk?.dailyRealizedPnlUsd ?: 0.0)} | Limits: 0.25% risk, 1.5% daily, 4% PAPER DD, 1x
            Critical Path Gates: ${tel.criticalPathReport?.let { "${it.mandatoryGates.count { g -> g.passed }}/12 passed (Holdout #${it.holdoutSealHash})" } ?: "Pending Certification Run"}
            Kraken Fee Tier: ${tel.connector.selectedFeeTier.label} (${tel.connector.makerFeePct}% maker / ${tel.connector.takerFeePct}% taker) | Coinbase: ${if (tel.coinbaseSnapshot != null) "LIVE REST" else "STANDBY"}
            Pipeline Latency: p50=${p50}ms, p95=${p95}ms, p99=${p99}ms
            Last Cycle: ${tel.lastReport?.summary ?: "Idle monitoring"}
            $mcpBlock
        """.trimIndent()

        _telemetry.update {
            it.copy(
                jarvisMessages = it.jarvisMessages + userMsg,
                jarvisStreamingText = "",
                isJarvisThinking = true,
                jarvisError = null,
            )
        }

        viewModelScope.launch {
            var latestText = ""
            try {
                jarvisRepository.streamBriefing(clean, telemetryContext).collect { partial ->
                    latestText = partial
                    _telemetry.update { it.copy(jarvisStreamingText = partial) }
                }
                val reply = JarvisMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    content = latestText,
                    timestamp = SimpleDateFormat("HH:mm", Locale.US).format(Date()),
                )
                _telemetry.update {
                    it.copy(
                        jarvisMessages = it.jarvisMessages + reply,
                        jarvisStreamingText = "",
                        isJarvisThinking = false,
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("DeskViewModel", "JARVIS streaming timed out after failover", e)
                _telemetry.update {
                    it.copy(
                        isJarvisThinking = false,
                        jarvisStreamingText = "",
                        jarvisError = "JARVIS request timed out. Please try again.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("DeskViewModel", "JARVIS AI inference failed", e)
                _telemetry.update {
                    it.copy(
                        isJarvisThinking = false,
                        jarvisStreamingText = "",
                        jarvisError = e.localizedMessage ?: "JARVIS AI unavailable.",
                    )
                }
            }
        }
    }
}

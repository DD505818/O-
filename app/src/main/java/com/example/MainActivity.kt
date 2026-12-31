package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.DeskRiskState
import com.example.core.LedgerProfile
import com.example.core.SystemStatus
import com.example.core.VoiceAlertSynthesizer
import com.example.core.configureAppCheck
import com.example.data.DeskRepository
import com.example.data.JarvisAiRepository
import com.example.engine.KrakenMarketClient
import com.example.engine.QuantitativeDeskEngine
import com.example.ui.AuthScreen
import com.example.ui.DeskViewModel
import com.example.ui.OmegaCommandHeader
import com.example.ui.UiState
import com.example.ui.performSignOut
import com.example.ui.screens.CoreAgentsScreen
import com.example.ui.screens.DeskOverviewScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.TerminalExecutionScreen
import com.example.ui.screens.WalletsTreasuryScreen
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.ElectricLimeDim
import com.example.ui.theme.GraphiteBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.OmegaPrimeTheme
import com.example.ui.theme.RoseRisk
import com.example.ui.theme.SlateMuted
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private const val ROUTE_HOME = "home"
private const val ROUTE_MARKETS = "markets"
private const val ROUTE_CORE = "core"
private const val ROUTE_WALLET = "wallet"
private const val ROUTE_MORE = "more"

private data class DeskDestination(
    val route: String,
    val labelResId: Int,
    val icon: ImageVector,
    val testTag: String,
)

private val deskDestinations = listOf(
    DeskDestination(ROUTE_HOME, R.string.nav_home, Icons.Filled.Home, "nav_home"),
    DeskDestination(ROUTE_MARKETS, R.string.nav_markets, Icons.Filled.BarChart, "nav_markets"),
    DeskDestination(ROUTE_CORE, R.string.nav_core, Icons.Filled.Adjust, "nav_core"),
    DeskDestination(ROUTE_WALLET, R.string.nav_wallet, Icons.Filled.AccountBalanceWallet, "nav_wallet"),
    DeskDestination(ROUTE_MORE, R.string.nav_more, Icons.Filled.MoreHoriz, "nav_more"),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            OmegaPrimeTheme {
                OmegaPrimeRoot()
            }
        }
    }
}

@Composable
private fun OmegaPrimeRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(signedInUser.uid) {
            OmegaDeskShell(
                currentUserId = signedInUser.uid,
                userEmail = signedInUser.email,
                onSignedOut = { currentUser = null },
            )
        }
    }
}

@Composable
private fun OmegaDeskShell(
    currentUserId: String,
    userEmail: String?,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: DeskViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                DeskViewModel(
                    repository = DeskRepository(context.applicationContext),
                    jarvisRepository = JarvisAiRepository(),
                    krakenClient = KrakenMarketClient(),
                    engine = QuantitativeDeskEngine(),
                    currentUserId = currentUserId,
                    voiceAlert = VoiceAlertSynthesizer(context.applicationContext),
                )
            }
        }
    )

    val riskUi by viewModel.riskState.collectAsStateWithLifecycle()
    val ledgerUi by viewModel.ledgerState.collectAsStateWithLifecycle()
    val strategiesUi by viewModel.strategiesState.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(telemetry.statusBanner) {
        val msg = telemetry.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME

    val activeRisk = (riskUi as? UiState.Success)?.data ?: DeskRiskState(userId = currentUserId)

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 840.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    Column {
                        HorizontalDivider(color = GraphiteBorder.copy(alpha = 0.6f))
                        NavigationBar(containerColor = ObsidianDeep) {
                            deskDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = dest.icon,
                                            contentDescription = stringResource(dest.labelResId),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelResId),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = ElectricLime,
                                        selectedTextColor = ElectricLime,
                                        indicatorColor = Color.Transparent,
                                        unselectedIconColor = SlateMuted,
                                        unselectedTextColor = SlateMuted,
                                    ),
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = ObsidianDeep,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        deskDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = stringResource(dest.labelResId),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelResId),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricLime,
                                    selectedTextColor = ElectricLime,
                                    indicatorColor = ElectricLimeDim,
                                    unselectedIconColor = SlateMuted,
                                    unselectedTextColor = SlateMuted,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp),
                    ) {
                        OmegaCommandHeader(
                            activeLedgerProfile = telemetry.activeLedgerProfile,
                            isLiveFeed = telemetry.book?.isLiveVenueFeed == true || telemetry.wsConnected,
                            executionMode = activeRisk.executionMode,
                            systemStatus = activeRisk.statusEnum(),
                            nyDigitalClock = telemetry.nyTimeLabel,
                            utcDigitalClock = telemetry.utcTimeLabel,
                            voiceAlertsEnabled = telemetry.voiceAlertsEnabled,
                            isSyncing = telemetry.isSyncingMarket,
                            onToggleLedgerProfile = {
                                val next = if (telemetry.activeLedgerProfile == LedgerProfile.MAIN_2000) {
                                    LedgerProfile.DIAG_250
                                } else {
                                    LedgerProfile.MAIN_2000
                                }
                                viewModel.switchLedgerProfile(next)
                            },
                            onToggleVoiceAlerts = { viewModel.toggleVoiceAlerts(!telemetry.voiceAlertsEnabled) },
                            onRefreshFeed = { viewModel.refreshMarketFeed() },
                            onEmergencyKill = {
                                viewModel.updateSystemStatus(
                                    SystemStatus.KILLED,
                                    "Operator emergency KILL switch triggered"
                                )
                            },
                        )

                        when (val rState = riskUi) {
                            is UiState.Loading -> {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = ElectricLime)
                                }
                            }
                            is UiState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "AEGIS Sync Error: ${rState.message}",
                                        color = RoseRisk,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                            is UiState.Success -> {
                                NavHost(
                                    navController = navController,
                                    startDestination = ROUTE_HOME,
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    composable(ROUTE_HOME) {
                                        DeskOverviewScreen(
                                            risk = rState.data,
                                            telemetry = telemetry,
                                            onToggleAutomation = { viewModel.toggleAutomation() },
                                            onSwitchLedgerProfile = { lp -> viewModel.switchLedgerProfile(lp) },
                                            onSetExecutionMode = { mode -> viewModel.setExecutionMode(mode) },
                                            onToggleHeartbeat = { enabled -> viewModel.toggleAutoHeartbeat(enabled) },
                                            onRunCycle = { force -> viewModel.runAutonomousCycle(force) },
                                        )
                                    }
                                    composable(ROUTE_MARKETS) {
                                        TerminalExecutionScreen(
                                            telemetry = telemetry,
                                            onSwitchSymbol = { sym -> viewModel.switchSymbol(sym) },
                                            onSelectTimeframe = { tf -> viewModel.selectTimeframe(tf) },
                                            onToggleOrderPref = { maker -> viewModel.toggleOrderPreference(maker) },
                                            onRunCycle = { force -> viewModel.runAutonomousCycle(force) },
                                            onClosePosition = { pos -> viewModel.closePositionNow(pos) },
                                        )
                                    }
                                    composable(ROUTE_CORE) {
                                        CoreAgentsScreen(
                                            risk = rState.data,
                                            telemetry = telemetry,
                                            onToggleAutomation = { viewModel.toggleAutomation() },
                                        )
                                    }
                                    composable(ROUTE_WALLET) {
                                        val entries = (ledgerUi as? UiState.Success)?.data.orEmpty()
                                        WalletsTreasuryScreen(
                                            risk = rState.data,
                                            telemetry = telemetry,
                                            ledgerEntries = entries,
                                            onClosePosition = { pos -> viewModel.closePositionNow(pos) },
                                            onVerifyTruthCore = { viewModel.verifyTruthCore() },
                                            onConfigureKraken = { key, secret -> viewModel.configureKrakenCredentials(key, secret) },
                                            onClearKraken = { viewModel.clearKrakenCredentials() },
                                            onSyncKrakenBalances = { viewModel.syncKrakenPrivateBalances() },
                                            onTestKrakenOrder = { viewModel.testKrakenValidateOrder() },
                                            onSelectFeeTier = { tier -> viewModel.setFeeTier(tier) },
                                        )
                                    }
                                    composable(ROUTE_MORE) {
                                        val strats = (strategiesUi as? UiState.Success)?.data.orEmpty()
                                        MoreHubScreen(
                                            risk = rState.data,
                                            strategies = strats,
                                            telemetry = telemetry,
                                            userEmail = userEmail,
                                            evaluateGates = { viewModel.evaluateGates(it) },
                                            onRunAegis22Probe = { viewModel.runAegis22Probe() },
                                            onSetSystemStatus = { status -> viewModel.updateSystemStatus(status) },
                                            onRunSurvivalLab = { viewModel.runSurvivalLab(it) },
                                            onToggleCertification = { viewModel.toggleStrategyCertification(it) },
                                            onRefreshHftStack = { viewModel.refreshHftQuantStack() },
                                            onSyncQuantRepos = { viewModel.syncQuantRepos() },
                                            onUpdateHftConfig = { transform -> viewModel.updateHftStackConfig(transform) },
                                            onRunReleaseVerification = { viewModel.runReleaseVerification() },
                                            onRunCriticalPathCertification = { viewModel.runCriticalPathCertification() },
                                            onAskJarvis = { prompt -> viewModel.askJarvis(prompt) },
                                            onToggleVoiceAlerts = { enabled -> viewModel.toggleVoiceAlerts(enabled) },
                                            onToggleVoiceChimes = { enabled -> viewModel.toggleVoiceChimes(enabled) },
                                            onToggleVoiceBreakerAlerts = { enabled -> viewModel.toggleVoiceBreakerAlerts(enabled) },
                                            onToggleVoiceExecutionAlerts = { enabled -> viewModel.toggleVoiceExecutionAlerts(enabled) },
                                            onSetVoiceSpeechRate = { rate -> viewModel.setVoiceSpeechRate(rate) },
                                            onSetVoicePitch = { pitch -> viewModel.setVoicePitch(pitch) },
                                            onStopVoicePlayback = { viewModel.stopVoicePlayback() },
                                            onTestVoiceAlert = { viewModel.triggerTestVoiceAlert() },
                                            onTestBreakerAlert = { viewModel.triggerTestBreakerAlert() },
                                            onTestExecutionAlert = { viewModel.triggerTestExecutionAlert() },
                                            onSignOut = {
                                                performSignOut(
                                                    credentialManager = credentialManager,
                                                    scope = scope,
                                                    onSignOutComplete = onSignedOut,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AlphaStrategyRecord
import com.example.core.DeskRiskState
import com.example.core.SystemStatus
import com.example.core.VoiceAlertCategory
import com.example.engine.HftStackConfig
import com.example.engine.ReleaseVerificationEngine
import com.example.ui.DeskSectionCard
import com.example.ui.DeskTelemetryState
import com.example.ui.StatusPill
import com.example.ui.theme.AmberDim
import com.example.ui.theme.AmberPaper
import com.example.ui.theme.CrispText
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.ElectricLimeDim
import com.example.ui.theme.EmeraldDim
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.GraphiteBorder
import com.example.ui.theme.GraphiteCard
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.MonoStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.RoseDim
import com.example.ui.theme.RoseRisk
import com.example.ui.theme.SlateMuted
import java.util.Locale

private enum class MoreSegment(val label: String, val tag: String) {
    RISK_22("Risk", "more_seg_risk"),
    STRATEGY("Alpha", "more_seg_strategy"),
    HFT_LAB("HFT 7", "more_seg_hft"),
    VERIFY_LAB("Verify", "more_seg_verify"),
    JARVIS_OPS("Jarvis", "more_seg_jarvis"),
}

@Composable
fun MoreHubScreen(
    risk: DeskRiskState,
    strategies: List<AlphaStrategyRecord>,
    telemetry: DeskTelemetryState,
    userEmail: String?,
    evaluateGates: (AlphaStrategyRecord) -> List<Pair<String, Boolean>>,
    onRunAegis22Probe: () -> Unit,
    onSetSystemStatus: (SystemStatus) -> Unit,
    onRunSurvivalLab: (AlphaStrategyRecord) -> Unit,
    onToggleCertification: (AlphaStrategyRecord) -> Unit,
    onRefreshHftStack: () -> Unit,
    onSyncQuantRepos: () -> Unit,
    onUpdateHftConfig: ((HftStackConfig) -> HftStackConfig) -> Unit,
    onRunReleaseVerification: () -> Unit,
    onRunCriticalPathCertification: () -> Unit,
    onAskJarvis: (String) -> Unit,
    onToggleVoiceAlerts: (Boolean) -> Unit,
    onToggleVoiceChimes: (Boolean) -> Unit,
    onToggleVoiceBreakerAlerts: (Boolean) -> Unit,
    onToggleVoiceExecutionAlerts: (Boolean) -> Unit,
    onSetVoiceSpeechRate: (Float) -> Unit,
    onSetVoicePitch: (Float) -> Unit,
    onStopVoicePlayback: () -> Unit,
    onTestVoiceAlert: () -> Unit,
    onTestBreakerAlert: () -> Unit,
    onTestExecutionAlert: () -> Unit,
    onSignOut: () -> Unit,
) {
    var selectedSegment by rememberSaveable { mutableStateOf(MoreSegment.RISK_22) }

    BackHandler(enabled = selectedSegment != MoreSegment.RISK_22) {
        selectedSegment = MoreSegment.RISK_22
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("more_hub_screen"),
    ) {
        // Segmented Pill Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .background(GraphiteSurface, RoundedCornerShape(50))
                .border(1.dp, GraphiteBorder, RoundedCornerShape(50))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MoreSegment.entries.forEach { seg ->
                val selected = seg == selectedSegment
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) ElectricLime else GraphiteSurface)
                        .clickable { selectedSegment = seg }
                        .padding(horizontal = 6.dp)
                        .testTag(seg.tag),
                ) {
                    Text(
                        text = seg.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) ObsidianBg else PlatinumText,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }

        when (selectedSegment) {
            MoreSegment.RISK_22 -> Risk22CenterContent(
                risk = risk,
                telemetry = telemetry,
                onRunProbe = onRunAegis22Probe,
                onSetSystemStatus = onSetSystemStatus,
            )
            MoreSegment.STRATEGY -> StrategyArenaContent(
                strategies = strategies,
                telemetry = telemetry,
                evaluateGates = evaluateGates,
                onRunSurvivalLab = onRunSurvivalLab,
                onToggleCertification = onToggleCertification,
            )
            MoreSegment.HFT_LAB -> HftQuantLabContent(
                telemetry = telemetry,
                onRefreshStack = onRefreshHftStack,
                onSyncRepos = onSyncQuantRepos,
                onUpdateConfig = onUpdateHftConfig,
                onAuditWithJarvis = { prompt ->
                    onAskJarvis(prompt)
                    selectedSegment = MoreSegment.JARVIS_OPS
                },
            )
            MoreSegment.VERIFY_LAB -> VerifyResearchLabContent(
                telemetry = telemetry,
                onRunReleaseVerification = onRunReleaseVerification,
                onRunCriticalPathCertification = onRunCriticalPathCertification,
            )
            MoreSegment.JARVIS_OPS -> JarvisAndOpsContent(
                telemetry = telemetry,
                userEmail = userEmail,
                onAskJarvis = onAskJarvis,
                onToggleVoiceAlerts = onToggleVoiceAlerts,
                onToggleVoiceChimes = onToggleVoiceChimes,
                onToggleVoiceBreakerAlerts = onToggleVoiceBreakerAlerts,
                onToggleVoiceExecutionAlerts = onToggleVoiceExecutionAlerts,
                onSetVoiceSpeechRate = onSetVoiceSpeechRate,
                onSetVoicePitch = onSetVoicePitch,
                onStopVoicePlayback = onStopVoicePlayback,
                onTestVoiceAlert = onTestVoiceAlert,
                onTestBreakerAlert = onTestBreakerAlert,
                onTestExecutionAlert = onTestExecutionAlert,
                onSignOut = onSignOut,
            )
        }
    }
}

@Composable
private fun Risk22CenterContent(
    risk: DeskRiskState,
    telemetry: DeskTelemetryState,
    onRunProbe: () -> Unit,
    onSetSystemStatus: (SystemStatus) -> Unit,
) {
    val audit = telemetry.aegis22Audit
    val profile = telemetry.activeLedgerProfile

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            DeskSectionCard(
                title = "AEGIS Independent Risk Authority",
                subtitle = "${profile.fullLabel} • 0.25% Risk • 1.5% Daily • 4% Halt • 3-Loss • 1x",
                sovereignAccent = true,
                trailing = {
                    StatusPill(
                        label = audit?.let { "${it.passedCount}/22 PASS" } ?: "PENDING",
                        textColor = if (audit?.all22Passed == true) EmeraldProfit else AmberPaper,
                        containerColor = if (audit?.all22Passed == true) EmeraldDim else AmberDim,
                    )
                },
            ) {
                Text(
                    text = "Requires exactly 22 unique PASS results bound to ticket hash, quantity, venue, mode, and policy revision. Blocks new entries 22:00–00:30 UTC; protective exits remain enabled.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onRunProbe,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = ObsidianBg),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("run_aegis22_probe_button"),
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Probe 22 Gates", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            val next = if (risk.statusEnum() == SystemStatus.KILLED) SystemStatus.PAUSED else SystemStatus.KILLED
                            onSetSystemStatus(next)
                        },
                        border = androidx.compose.foundation.BorderStroke(1.dp, RoseRisk),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = RoseDim, contentColor = RoseRisk),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("risk_kill_toggle_button"),
                    ) {
                        Icon(Icons.Filled.Dangerous, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (risk.statusEnum() == SystemStatus.KILLED) "Reset" else "KILL")
                    }
                }
            }
        }

        if (audit != null) {
            item {
                Text(
                    text = "TICKET #${audit.ticketHash.take(16)} • ${if (audit.utcBlackoutActive) "UTC BLACKOUT ACTIVE" else "WINDOW OPEN"}",
                    style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                    color = if (audit.utcBlackoutActive) AmberPaper else ElectricLime,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            items(audit.gates, key = { it.code }) { gate ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GraphiteSurface, RoundedCornerShape(12.dp))
                        .border(1.dp, if (gate.passed) GraphiteBorder else RoseRisk.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${gate.code} • ${gate.name}",
                            style = MaterialTheme.typography.labelLarge.merge(MonoStyle),
                            color = if (gate.passed) CrispText else RoseRisk,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = gate.detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateMuted,
                        )
                    }
                    StatusPill(
                        label = if (gate.passed) "PASS" else "FAIL",
                        textColor = if (gate.passed) EmeraldProfit else RoseRisk,
                        containerColor = if (gate.passed) EmeraldDim else RoseDim,
                    )
                }
            }
        }
    }
}

@Composable
private fun StrategyArenaContent(
    strategies: List<AlphaStrategyRecord>,
    telemetry: DeskTelemetryState,
    evaluateGates: (AlphaStrategyRecord) -> List<Pair<String, Boolean>>,
    onRunSurvivalLab: (AlphaStrategyRecord) -> Unit,
    onToggleCertification: (AlphaStrategyRecord) -> Unit,
) {
    val families = remember { ReleaseVerificationEngine.sevenStrategyFamilies() }
    val uncertified = remember { ReleaseVerificationEngine.uncertifiedHistoricalCandidates() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Historical Uncertified Candidates (T-048, T-065, SAEED M2)
        item {
            DeskSectionCard(
                title = "Historical Candidate Evidence — UNCERTIFIED",
                subtitle = "Previously reported, not independently reproduced • Certification withheld",
                sovereignAccent = true,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uncertified.forEach { cand ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(GraphiteElevated, RoundedCornerShape(12.dp))
                                .border(1.dp, RoseRisk.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${cand.candidateId} • ${cand.reportedExpectancy}",
                                    style = MaterialTheme.typography.titleSmall.merge(MonoStyle),
                                    color = CrispText,
                                    fontWeight = FontWeight.Bold,
                                )
                                StatusPill(label = "UNCERTIFIED", textColor = RoseRisk, containerColor = RoseDim)
                            }
                            Text(
                                text = "${cand.reportedPf} • ${cand.reportedTrades} OOS trades • DD ${cand.reportedDrawdown}",
                                style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                                color = PlatinumText,
                            )
                            Text(
                                text = "Blocker: ${cand.certificationBlocker}",
                                style = MaterialTheme.typography.bodySmall,
                                color = RoseRisk,
                            )
                        }
                    }
                }
            }
        }

        // 7 Strategy Hypothesis Families (Executive Report Section 05)
        item {
            DeskSectionCard(
                title = "7 Strategy Hypothesis Families",
                subtitle = "Causal entry variants A / B / C • Spot cannot short without borrowing",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    families.forEach { fam ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(GraphiteElevated, RoundedCornerShape(10.dp))
                                .border(1.dp, GraphiteBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(fam.family, style = MaterialTheme.typography.titleSmall, color = ElectricLime, fontWeight = FontWeight.SemiBold)
                                Text(fam.entryVariant, style = MaterialTheme.typography.labelSmall.merge(MonoStyle), color = SlateMuted)
                            }
                            Text(fam.hypothesis, style = MaterialTheme.typography.bodySmall, color = PlatinumText)
                        }
                    }
                }
            }
        }

        // Active Firestore Alpha Factory Strategies + 12-Scenario Survival Lab
        if (strategies.isNotEmpty()) {
            item {
                Text(
                    text = "ALPHA FACTORY REGISTRY & SURVIVAL LAB",
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateMuted,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            items(strategies, key = { it.strategyId }) { strat ->
                val gates = evaluateGates(strat)
                val passed = gates.count { it.second }
                DeskSectionCard(
                    title = strat.name,
                    subtitle = "${strat.strategyId} • PF ${String.format(Locale.US, "%.2f", strat.netProfitFactor)} • OOS ${strat.oosTrades} • Trials ${strat.trialBudgetUsed}/${strat.trialBudgetMax}",
                    trailing = {
                        StatusPill(
                            label = strat.status,
                            textColor = if (strat.status == "CERTIFIED") EmeraldProfit else AmberPaper,
                            containerColor = if (strat.status == "CERTIFIED") EmeraldDim else AmberDim,
                        )
                    },
                ) {
                    Text(
                        text = "Gates $passed/${gates.size} • Sharpe ${String.format(Locale.US, "%.2f", strat.oosSharpe)} • Max DD ${String.format(Locale.US, "%.1f", strat.maxDrawdownPct)}%",
                        style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                        color = PlatinumText,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onRunSurvivalLab(strat) },
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ElectricLime.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricLime),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text("12-Stress Lab")
                        }
                        OutlinedButton(
                            onClick = { onToggleCertification(strat) },
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, GraphiteBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrispText),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text(if (strat.status == "CERTIFIED") "Demote" else "Check Cert")
                        }
                    }
                }
            }
        }

        if (telemetry.survivalScenarios.isNotEmpty()) {
            item {
                DeskSectionCard(
                    title = "Survival Lab: ${telemetry.survivalStrategyName}",
                    subtitle = "${telemetry.survivalScenarios.count { it.survived }}/${telemetry.survivalScenarios.size} scenarios survived",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        telemetry.survivalScenarios.forEach { sc ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(sc.name, style = MaterialTheme.typography.bodySmall, color = PlatinumText, modifier = Modifier.weight(1f))
                                Text(
                                    text = "${if (sc.survived) "PASS" else "FAIL"} (${String.format(Locale.US, "%.1f", sc.stressedMaxDdPct)}% DD)",
                                    style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                                    color = if (sc.survived) EmeraldProfit else RoseRisk,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VerifyResearchLabContent(
    telemetry: DeskTelemetryState,
    onRunReleaseVerification: () -> Unit,
    onRunCriticalPathCertification: () -> Unit,
) {
    val snap = telemetry.releaseVerification

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // PR #221 Startup Guard + 4-Scenario × 2-Fee Replay Verifier
        item {
            DeskSectionCard(
                title = "Release Verification • Replay & Guard",
                subtitle = "PR #221 MAX_LEVERAGE=1 • Exact 4-Scenario × 2-Fee Arithmetic",
                sovereignAccent = true,
                trailing = {
                    StatusPill(
                        label = if (snap.allReplayArithmeticPassed) "8/8 PASS" else "FAIL",
                        textColor = if (snap.allReplayArithmeticPassed) EmeraldProfit else RoseRisk,
                        containerColor = if (snap.allReplayArithmeticPassed) EmeraldDim else RoseDim,
                    )
                },
            ) {
                Text(
                    text = snap.startupGuard.reason,
                    style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                    color = ElectricLime,
                )
                Text(
                    text = "net = q × (exit bid − entry ask) − q × (entry ask + exit bid) × b / 10,000\nCausal latency: signal 100ms → send 101ms + 5ms = 106ms ask (100.00)",
                    style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                    color = SlateMuted,
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    snap.replayChecks.forEach { chk ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(GraphiteElevated, RoundedCornerShape(10.dp))
                                .border(1.dp, GraphiteBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(chk.scenario, style = MaterialTheme.typography.labelLarge, color = CrispText, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (chk.passed) "PASS" else "FAIL",
                                    style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                                    color = if (chk.passed) EmeraldProfit else RoseRisk,
                                )
                            }
                            if (chk.net20Bps != null && chk.net40Bps != null && chk.grossPnl != null) {
                                Text(
                                    text = "Exit ${String.format(Locale.US, "%.2f", chk.exitBid)} • Gross ${String.format(Locale.US, "%+.2f", chk.grossPnl)} • 20bps ${String.format(Locale.US, "%+.4f", chk.net20Bps)} • 40bps ${String.format(Locale.US, "%+.4f", chk.net40Bps)}",
                                    style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                                    color = PlatinumText,
                                )
                            } else {
                                Text(
                                    text = "Exit ${String.format(Locale.US, "%.2f", chk.exitBid)} • Remaining ${String.format(Locale.US, "%.1f", chk.remainingOpenQty)} open • Net P&L withheld",
                                    style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                                    color = AmberPaper,
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onRunReleaseVerification,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("rerun_release_verify_button"),
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Re-run 8-Case Replay & Guard Suite", fontWeight = FontWeight.Bold)
                }
            }
        }

        // 7-Input Historical Admission Preflight (Zero Fabrication)
        item {
            DeskSectionCard(
                title = "7-Input Historical Admission Preflight",
                subtitle = "${7 - snap.missingAdmissionCount}/7 bound on device • ${snap.missingAdmissionCount} external inputs pending",
                trailing = {
                    StatusPill(
                        label = "${snap.missingAdmissionCount} EXTERNAL",
                        textColor = AmberPaper,
                        containerColor = AmberDim,
                    )
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    snap.admissionChecks.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (item.bound) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = if (item.bound) EmeraldProfit else AmberPaper,
                                    modifier = Modifier.size(15.dp),
                                )
                                Column {
                                    Text("${item.index}. ${item.inputName}", style = MaterialTheme.typography.labelMedium, color = CrispText)
                                    Text(item.statusNote, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Campaign 3 Historical Certification (50k MC + 10k Matched-Null + BNF 3x2 + Capital Tiers)
        criticalPathItems(
            telemetry = telemetry,
            onRunCertification = onRunCriticalPathCertification,
        )
    }
}

@Composable
private fun JarvisAndOpsContent(
    telemetry: DeskTelemetryState,
    userEmail: String?,
    onAskJarvis: (String) -> Unit,
    onToggleVoiceAlerts: (Boolean) -> Unit,
    onToggleVoiceChimes: (Boolean) -> Unit,
    onToggleVoiceBreakerAlerts: (Boolean) -> Unit,
    onToggleVoiceExecutionAlerts: (Boolean) -> Unit,
    onSetVoiceSpeechRate: (Float) -> Unit,
    onSetVoicePitch: (Float) -> Unit,
    onStopVoicePlayback: () -> Unit,
    onTestVoiceAlert: () -> Unit,
    onTestBreakerAlert: () -> Unit,
    onTestExecutionAlert: () -> Unit,
    onSignOut: () -> Unit,
) {
    var promptInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Explicit Read-Only Observer Boundary Card
        item {
            DeskSectionCard(
                title = "JARVIS Quantitative Desk Observer",
                subtitle = "Read-only Firebase AI Logic analyst • Zero execution or sizing authority",
                sovereignAccent = true,
                trailing = {
                    StatusPill(label = "READ-ONLY", textColor = ElectricLime, containerColor = ElectricLimeDim)
                },
            ) {
                Text(
                    text = "Governance Rule (Section 03): LLMs may interpret telemetry and research evidence, but never calculate authoritative order quantities, sign orders, bypass AEGIS gates, or promote unvalidated models.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "Audit AEGIS 22-gate status",
                        "Explain current market regime",
                    ).forEach { quick ->
                        OutlinedButton(
                            onClick = { onAskJarvis(quick) },
                            enabled = !telemetry.isJarvisThinking,
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, GraphiteBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = PlatinumText),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text(quick, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = promptInput,
                        onValueChange = { promptInput = it },
                        placeholder = { Text("Ask Jarvis to analyze live telemetry...") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricLime,
                            unfocusedBorderColor = GraphiteBorder,
                            focusedTextColor = CrispText,
                            unfocusedTextColor = CrispText,
                        ),
                        modifier = Modifier.weight(1f).testTag("jarvis_prompt_input"),
                    )
                    Button(
                        onClick = {
                            if (promptInput.isNotBlank()) {
                                onAskJarvis(promptInput)
                                promptInput = ""
                            }
                        },
                        enabled = !telemetry.isJarvisThinking && promptInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = ObsidianBg),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 52.dp).testTag("jarvis_send_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send to Jarvis")
                    }
                }

                telemetry.jarvisError?.let { err ->
                    Text(text = err, style = MaterialTheme.typography.bodySmall, color = RoseRisk)
                }

                if (telemetry.jarvisStreamingText.isNotBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(GraphiteElevated, RoundedCornerShape(12.dp))
                            .border(1.dp, ElectricLime.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                    ) {
                        Text("JARVIS (Streaming...)", style = MaterialTheme.typography.labelSmall, color = ElectricLime)
                        Text(telemetry.jarvisStreamingText, style = MaterialTheme.typography.bodySmall, color = CrispText)
                    }
                }
            }
        }

        items(telemetry.jarvisMessages.reversed(), key = { it.id }) { msg ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (msg.isUser) GraphiteCard else GraphiteSurface, RoundedCornerShape(12.dp))
                    .border(1.dp, if (msg.isUser) ElectricLime.copy(alpha = 0.35f) else GraphiteBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (msg.isUser) "OPERATOR" else "JARVIS OBSERVER",
                        style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                        color = if (msg.isUser) ElectricLime else PlatinumText,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(msg.timestamp, style = MaterialTheme.typography.labelSmall.merge(MonoStyle), color = SlateMuted)
                }
                Text(msg.content, style = MaterialTheme.typography.bodySmall, color = CrispText)
            }
        }

        // Speech Synthesis & Audible Alert Console (AEGIS Circuit Breakers + VULTURE Fills)
        item {
            DeskSectionCard(
                title = "Speech Synthesis & Audible Alerts",
                subtitle = "On-device TTS & PCM chimes for AEGIS breakers and VULTURE fills",
                sovereignAccent = true,
                trailing = {
                    StatusPill(
                        label = if (telemetry.voiceAlertsEnabled) "VOICE ON" else "MUTED",
                        textColor = if (telemetry.voiceAlertsEnabled) ElectricLime else SlateMuted,
                        containerColor = if (telemetry.voiceAlertsEnabled) ElectricLimeDim else GraphiteCard,
                    )
                },
            ) {
                VoiceToggleRow(
                    title = "Master Voice Synthesis",
                    subtitle = "Speak critical telemetry and execution alerts aloud",
                    checked = telemetry.voiceAlertsEnabled,
                    onCheckedChange = onToggleVoiceAlerts,
                    tag = "voice_master_switch",
                )
                VoiceToggleRow(
                    title = "Audible Alert Chimes",
                    subtitle = "Distinct alarm siren for breakers & harmonic chime for fills",
                    checked = telemetry.voiceChimesEnabled,
                    onCheckedChange = onToggleVoiceChimes,
                    tag = "voice_chimes_switch",
                )
                VoiceToggleRow(
                    title = "AEGIS Risk Circuit Breakers",
                    subtitle = "Kill switch, 4% DD, 1.5% daily, 3-loss, stale feed & gate halts",
                    checked = telemetry.voiceBreakerAlertsEnabled,
                    onCheckedChange = onToggleVoiceBreakerAlerts,
                    tag = "voice_breakers_switch",
                )
                VoiceToggleRow(
                    title = "VULTURE Order Executions",
                    subtitle = "Paper entries, protective stop/TP exits & realized NET P&L",
                    checked = telemetry.voiceExecutionAlertsEnabled,
                    onCheckedChange = onToggleVoiceExecutionAlerts,
                    tag = "voice_executions_switch",
                )

                // Speech Rate & Pitch Sliders (SpeechSynthesisUtterance parity)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Speech Rate", style = MaterialTheme.typography.labelMedium, color = PlatinumText)
                        Text(
                            text = "${String.format(Locale.US, "%.2f", telemetry.voiceSpeechRate)}x",
                            style = MaterialTheme.typography.labelMedium.merge(MonoStyle),
                            color = ElectricLime,
                        )
                    }
                    Slider(
                        value = telemetry.voiceSpeechRate,
                        onValueChange = onSetVoiceSpeechRate,
                        valueRange = 0.75f..1.40f,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricLime,
                            activeTrackColor = ElectricLime,
                            inactiveTrackColor = GraphiteCard,
                        ),
                        modifier = Modifier.testTag("voice_rate_slider"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Voice Pitch", style = MaterialTheme.typography.labelMedium, color = PlatinumText)
                        Text(
                            text = String.format(Locale.US, "%.2f", telemetry.voicePitch),
                            style = MaterialTheme.typography.labelMedium.merge(MonoStyle),
                            color = ElectricLime,
                        )
                    }
                    Slider(
                        value = telemetry.voicePitch,
                        onValueChange = onSetVoicePitch,
                        valueRange = 0.75f..1.25f,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricLime,
                            activeTrackColor = ElectricLime,
                            inactiveTrackColor = GraphiteCard,
                        ),
                        modifier = Modifier.testTag("voice_pitch_slider"),
                    )
                }

                // Audible Test Triggers
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onTestBreakerAlert,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, RoseRisk.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = RoseDim, contentColor = RoseRisk),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("test_breaker_voice_button"),
                    ) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Test Breaker", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onTestExecutionAlert,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ElectricLime.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = ElectricLimeDim, contentColor = ElectricLime),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("test_execution_voice_button"),
                    ) {
                        Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Test Fill", maxLines = 1)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onTestVoiceAlert,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, GraphiteBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PlatinumText),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("test_voice_button"),
                    ) {
                        Text("Briefing", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onStopVoicePlayback,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, GraphiteBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PlatinumText),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("stop_voice_button"),
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Stop", maxLines = 1)
                    }
                }

                // Live Spoken Alert Audit Log
                if (telemetry.voiceAlertLog.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "RECENT SPOKEN ALERTS (${telemetry.voiceAlertLog.size})",
                            style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                            color = SlateMuted,
                        )
                        telemetry.voiceAlertLog.take(5).forEach { logEntry ->
                            val (pillColor, pillBg) = when (logEntry.category) {
                                VoiceAlertCategory.AEGIS_BREAKER -> RoseRisk to RoseDim
                                VoiceAlertCategory.ORDER_EXECUTION -> EmeraldProfit to EmeraldDim
                                VoiceAlertCategory.TELEMETRY -> ElectricLime to ElectricLimeDim
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(GraphiteElevated, RoundedCornerShape(10.dp))
                                    .border(1.dp, GraphiteBorder, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                StatusPill(label = logEntry.category.badge, textColor = pillColor, containerColor = pillBg)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(logEntry.message, style = MaterialTheme.typography.bodySmall, color = CrispText)
                                    Text(logEntry.timeLabel, style = MaterialTheme.typography.labelSmall.merge(MonoStyle), color = SlateMuted)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Operator Session Sign Out
        item {
            DeskSectionCard(
                title = "Operator Session",
                subtitle = userEmail ?: "Authenticated Operator",
            ) {
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, RoseRisk.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = RoseDim, contentColor = RoseRisk),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sign Out")
                }
            }
        }
    }
}

@Composable
private fun VoiceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = CrispText)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBg,
                checkedTrackColor = ElectricLime,
                uncheckedThumbColor = PlatinumText,
                uncheckedTrackColor = GraphiteCard,
            ),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag(tag),
        )
    }
}

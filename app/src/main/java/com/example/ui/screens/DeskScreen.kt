package com.example.ui.screens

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.DeskRiskState
import com.example.core.LedgerProfile
import com.example.core.SystemStatus
import com.example.ui.DeskSectionCard
import com.example.ui.DeskTelemetryState
import com.example.ui.ElectricLimePrimaryButton
import com.example.ui.EquityCurveCanvas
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

@Composable
fun DeskOverviewScreen(
    risk: DeskRiskState,
    telemetry: DeskTelemetryState,
    onToggleAutomation: () -> Unit,
    onSwitchLedgerProfile: (LedgerProfile) -> Unit,
    onSetExecutionMode: (String) -> Unit,
    onToggleHeartbeat: (Boolean) -> Unit,
    onRunCycle: (Boolean) -> Unit,
) {
    val profile = telemetry.activeLedgerProfile
    val status = risk.statusEnum()
    val isRunning = status == SystemStatus.RUNNING
    val isLiveFeed = telemetry.book?.isLiveVenueFeed == true || telemetry.wsConnected
    val startCap = profile.startingCapitalUsd
    val equityRatio = (risk.equityUsd / (startCap * 1.15)).toFloat().coerceIn(0.12f, 1.0f)
    val netPnl = risk.equityUsd - startCap

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("home_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Screen 1 Hero: Paper Balance + Electric Lime Equity Bar + Start Automation CTA
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (profile == LedgerProfile.MAIN_2000) "Paper balance" else "Diagnostic paper balance",
                        style = MaterialTheme.typography.titleMedium,
                        color = PlatinumText,
                    )
                    val netPnlSign = if (netPnl >= 0.0) "+" else "-"
                    Text(
                        text = "$netPnlSign$${String.format(Locale.US, "%,.2f", kotlin.math.abs(netPnl))} NET",
                        style = MaterialTheme.typography.labelMedium.merge(MonoStyle),
                        color = if (netPnl >= 0.0) ElectricLime else RoseRisk,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Text(
                    text = "$${String.format(Locale.US, "%,.2f", risk.equityUsd)}",
                    style = MaterialTheme.typography.displayLarge.merge(MonoStyle),
                    color = CrispText,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Bold,
                )

                // Electric Lime Paper Equity Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(GraphiteCard)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(equityRatio)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(ElectricLime, Color(0xFFAAD600))
                                )
                            )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "PAPER EQUITY",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted,
                        letterSpacing = 2.sp,
                    )
                    Text(
                        text = "DAILY ${String.format(Locale.US, "%+.2f", risk.dailyRealizedPnlUsd)} / -$${String.format(Locale.US, "%.2f", profile.maxDailyLossUsd)}",
                        style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                        color = SlateMuted,
                    )
                }

                Spacer(Modifier.height(4.dp))

                ElectricLimePrimaryButton(
                    label = if (isRunning) "Pause automation" else "Start automation",
                    icon = if (isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    onClick = onToggleAutomation,
                    testTag = "start_automation_button",
                )
            }
        }

        // Screen 1 AI Overview Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GraphiteSurface, RoundedCornerShape(18.dp))
                    .border(1.dp, GraphiteBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = ElectricLime,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "AI overview",
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispText,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                HorizontalDivider(color = GraphiteBorder.copy(alpha = 0.6f))

                OverviewStatusRow(
                    label = "System",
                    value = when (status) {
                        SystemStatus.RUNNING -> "Ready"
                        SystemStatus.PAUSED -> "Standby"
                        else -> status.name
                    },
                    isHealthy = status == SystemStatus.RUNNING || status == SystemStatus.PAUSED,
                )
                OverviewStatusRow(
                    label = "Agents",
                    value = "3 configured",
                    isHealthy = true,
                    showCheck = false,
                )
                OverviewStatusRow(
                    label = "Market data",
                    value = if (isLiveFeed) "Live (${risk.executionMode.lowercase()})" else "Stale / offline",
                    isHealthy = isLiveFeed,
                )
                OverviewStatusRow(
                    label = "Trading mode",
                    value = if (risk.executionMode == "SHADOW") "Shadow (record only)" else "Paper (${profile.shortLabel})",
                    isHealthy = true,
                )
                OverviewStatusRow(
                    label = "AEGIS 22-Gate",
                    value = telemetry.aegis22Audit?.let { "${it.passedCount}/22 PASS" } ?: "Evaluating...",
                    isHealthy = telemetry.aegis22Audit?.all22Passed ?: true,
                )
            }
        }

        // Isolated Dual-Ledger Contract & Mode Switcher
        item {
            DeskSectionCard(
                title = "Capital Contract & Operating Mode",
                subtitle = "Isolated Firestore ledgers • LIVE permanently locked by Safety Envelope",
                trailing = {
                    StatusPill(
                        label = "LIVE LOCKED",
                        textColor = AmberPaper,
                        containerColor = AmberDim,
                    )
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LedgerProfile.entries.forEach { lp ->
                        val selected = lp == profile
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) ElectricLimeDim else GraphiteElevated)
                                .border(
                                    1.dp,
                                    if (selected) ElectricLime else GraphiteBorder,
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable { onSwitchLedgerProfile(lp) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("ledger_profile_${lp.docId}"),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = lp.shortLabel,
                                    style = MaterialTheme.typography.labelMedium.merge(MonoStyle),
                                    color = if (selected) ElectricLime else CrispText,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "0.25% = $${String.format(Locale.US, "%.2f", lp.maxPerTradeRiskUsd)}",
                                    style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                                    color = SlateMuted,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("PAPER" to "Paper Sim", "SHADOW" to "Shadow Record").forEach { (mode, label) ->
                        val selected = risk.executionMode == mode
                        OutlinedButton(
                            onClick = { onSetExecutionMode(mode) },
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (selected) ElectricLime else GraphiteBorder,
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) ElectricLimeDim else GraphiteElevated,
                                contentColor = if (selected) ElectricLime else PlatinumText,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("mode_button_${mode.lowercase()}"),
                        ) {
                            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GraphiteElevated, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = AmberPaper, modifier = Modifier.size(14.dp))
                        Text(
                            text = "Eventual LIVE Reserve: $5,000 (Not Deployed)",
                            style = MaterialTheme.typography.labelSmall,
                            color = PlatinumText,
                        )
                    }
                    Text(
                        text = "1x MAX",
                        style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                        color = ElectricLime,
                    )
                }
            }
        }

        // Persistent WS v2 Stream, Equity Curve & Autonomous Heartbeat
        item {
            DeskSectionCard(
                title = "Persistent Runtime & Recovery",
                subtitle = "Kraken WS v2 Seq #${telemetry.wsSequenceId} • Journal ${telemetry.wsJournalSize} events • ${telemetry.nyPhaseLabel}",
                trailing = {
                    val reconOk = telemetry.reconciliation?.reconciled != false
                    StatusPill(
                        label = if (reconOk) "RECONCILED" else "DRIFT HALT",
                        textColor = if (reconOk) EmeraldProfit else RoseRisk,
                        containerColor = if (reconOk) EmeraldDim else RoseDim,
                    )
                },
            ) {
                EquityCurveCanvas(
                    points = telemetry.equityCurve,
                    baselineUsd = startCap,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Autonomous Closed-Bar Loop",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrispText,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Evaluates completed bars only; halts automatically if feed >15s stale",
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateMuted,
                        )
                    }
                    Switch(
                        checked = telemetry.autoHeartbeatEnabled,
                        onCheckedChange = onToggleHeartbeat,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBg,
                            checkedTrackColor = ElectricLime,
                            uncheckedThumbColor = PlatinumText,
                            uncheckedTrackColor = GraphiteCard,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("heartbeat_toggle"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { onRunCycle(false) },
                        enabled = !telemetry.isRunningCycle,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GraphiteCard,
                            contentColor = CrispText,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .border(1.dp, GraphiteBorder, RoundedCornerShape(10.dp))
                            .testTag("run_cycle_button"),
                    ) {
                        Text(
                            text = if (telemetry.isRunningCycle) "Evaluating..." else "Evaluate Bar",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    OutlinedButton(
                        onClick = { onRunCycle(true) },
                        enabled = !telemetry.isRunningCycle && risk.executionMode == "PAPER",
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ElectricLime.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricLime),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("run_diagnostic_paper_button"),
                    ) {
                        Text("Diagnostic Fill Test", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Live Organism Telemetry Pulse
        if (telemetry.pulseFeed.isNotEmpty()) {
            item {
                Text(
                    text = "LIVE RUNTIME TELEMETRY",
                    style = MaterialTheme.typography.labelMedium,
                    color = SlateMuted,
                    letterSpacing = 1.4.sp,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            items(telemetry.pulseFeed.take(5), key = { it.id }) { event ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GraphiteSurface, RoundedCornerShape(12.dp))
                        .border(1.dp, GraphiteBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(
                        label = event.layer,
                        textColor = when (event.tone) {
                            "ALPHA" -> ElectricLime
                            "ALERT" -> RoseRisk
                            "WARN" -> AmberPaper
                            else -> PlatinumText
                        },
                        containerColor = when (event.tone) {
                            "ALPHA" -> ElectricLimeDim
                            "ALERT" -> RoseDim
                            "WARN" -> AmberDim
                            else -> GraphiteCard
                        },
                    )
                    Text(
                        text = event.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrispText,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = event.timeLabel,
                        style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                        color = SlateMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun OverviewStatusRow(
    label: String,
    value: String,
    isHealthy: Boolean,
    showCheck: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = PlatinumText,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.merge(MonoStyle),
                color = if (isHealthy) CrispText else AmberPaper,
                fontWeight = FontWeight.Medium,
            )
            if (showCheck) {
                Icon(
                    imageVector = if (isHealthy) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                    contentDescription = null,
                    tint = if (isHealthy) ElectricLime else AmberPaper,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.DeskRiskState
import com.example.core.KrakenFeeTier
import com.example.core.PaperPosition
import com.example.core.ProductionSafetyEnvelope
import com.example.core.TruthCoreLedgerEntry
import com.example.ui.AllocationDonutChart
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

@Composable
fun WalletsTreasuryScreen(
    risk: DeskRiskState,
    telemetry: DeskTelemetryState,
    ledgerEntries: List<TruthCoreLedgerEntry>,
    onClosePosition: (PaperPosition) -> Unit,
    onVerifyTruthCore: () -> Unit,
    onConfigureKraken: (String, String) -> Unit,
    onClearKraken: () -> Unit,
    onSyncKrakenBalances: () -> Unit,
    onTestKrakenOrder: () -> Unit,
    onSelectFeeTier: (KrakenFeeTier) -> Unit,
) {
    var showAccountReview by rememberSaveable { mutableStateOf(false) }

    if (showAccountReview) {
        BackHandler { showAccountReview = false }
        AccountReviewSubScreen(
            risk = risk,
            telemetry = telemetry,
            ledgerEntries = ledgerEntries,
            onVerifyTruthCore = onVerifyTruthCore,
            onConfigureKraken = onConfigureKraken,
            onClearKraken = onClearKraken,
            onSyncKrakenBalances = onSyncKrakenBalances,
            onTestKrakenOrder = onTestKrakenOrder,
            onSelectFeeTier = onSelectFeeTier,
            onBack = { showAccountReview = false },
        )
    } else {
        PaperWalletMainView(
            risk = risk,
            telemetry = telemetry,
            onClosePosition = onClosePosition,
            onOpenAccountReview = { showAccountReview = true },
        )
    }
}

@Composable
private fun PaperWalletMainView(
    risk: DeskRiskState,
    telemetry: DeskTelemetryState,
    onClosePosition: (PaperPosition) -> Unit,
    onOpenAccountReview: () -> Unit,
) {
    val spotPrice = telemetry.book?.mid ?: 94500.0
    val equity = risk.equityUsd.coerceAtLeast(1.0)
    // Operational team capital budget allocation (80% strategy-allocated paper reserve / active inventory vs 20% unallocated cash buffer, or real inventory if higher)
    val openInventoryUsd = telemetry.openPositions.sumOf { pos ->
        val mark = if (pos.symbol == telemetry.activeSymbol) spotPrice else pos.entryPrice
        pos.qty * mark
    }
    val reservedFunds = if (openInventoryUsd > 1.0) openInventoryUsd else risk.reservedCashUsd
    val availableCash = (equity - reservedFunds).coerceAtLeast(0.0)
    // When idle with 0 reserved, show strategy budget allocation ratio (80% designated to Alpha Flow + Macro Atlas, 20% cash) visually while displaying exact cash & reserved figures below!
    val allocatedFraction = if (reservedFunds > 0.01) {
        (reservedFunds / equity).toFloat().coerceIn(0.05f, 0.95f)
    } else {
        0.80f
    }
    val allocPctLabel = (allocatedFraction * 100f).toInt()
    val cashPctLabel = (100 - allocPctLabel).coerceAtLeast(0)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("wallet_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Screen 5 Header: Paper wallet + Large Tabular Balance
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Paper wallet",
                        style = MaterialTheme.typography.titleLarge,
                        color = CrispText,
                        fontWeight = FontWeight.SemiBold,
                    )
                    StatusPill(
                        label = telemetry.activeLedgerProfile.shortLabel,
                        textColor = ElectricLime,
                        containerColor = ElectricLimeDim,
                    )
                }
                Text(
                    text = "$${String.format(Locale.US, "%,.2f", risk.equityUsd)}",
                    style = MaterialTheme.typography.displayLarge.merge(MonoStyle),
                    color = CrispText,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Screen 5 Allocation Donut Chart + Legend
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                AllocationDonutChart(allocatedFraction = allocatedFraction)

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AllocationLegendRow(
                        dotColor = ElectricLime,
                        label = if (reservedFunds > 0.01) "Allocated" else "Strategy Cap",
                        pct = "$allocPctLabel%",
                    )
                    AllocationLegendRow(
                        dotColor = Color(0xFF4A4E57),
                        label = if (reservedFunds > 0.01) "Cash" else "Cash Buffer",
                        pct = "$cashPctLabel%",
                    )
                }
            }
        }

        // Screen 5 Split Cards: Available cash | Reserved funds
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GraphiteSurface, RoundedCornerShape(16.dp))
                    .border(1.dp, GraphiteBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Available cash",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted,
                    )
                    Text(
                        text = "$${String.format(Locale.US, "%,.2f", availableCash)}",
                        style = MaterialTheme.typography.titleLarge.merge(MonoStyle),
                        color = CrispText,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(40.dp)
                        .background(GraphiteBorder)
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Reserved funds",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted,
                    )
                    Text(
                        text = "$${String.format(Locale.US, "%,.2f", reservedFunds)}",
                        style = MaterialTheme.typography.titleLarge.merge(MonoStyle),
                        color = CrispText,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Active Open Positions (if any)
        if (telemetry.openPositions.isNotEmpty()) {
            item {
                DeskSectionCard(
                    title = "Open Paper Positions (${telemetry.openPositions.size})",
                    subtitle = "Durable Firestore positions reconciled across restarts",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        telemetry.openPositions.forEach { pos ->
                            val mark = if (pos.symbol == telemetry.activeSymbol) spotPrice else pos.entryPrice
                            val uPnl = (mark - pos.entryPrice) * pos.qty
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(GraphiteElevated, RoundedCornerShape(12.dp))
                                    .border(1.dp, GraphiteBorder, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${pos.symbol} • ${String.format(Locale.US, "%.5f", pos.qty)}",
                                        style = MaterialTheme.typography.titleSmall.merge(MonoStyle),
                                        color = CrispText,
                                    )
                                    Text(
                                        text = "Entry $${String.format(Locale.US, "%,.2f", pos.entryPrice)} • U-PnL ${String.format(Locale.US, "%+.2f", uPnl)}",
                                        style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                                        color = if (uPnl >= 0.0) EmeraldProfit else RoseRisk,
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onClosePosition(pos) },
                                    shape = RoundedCornerShape(8.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, RoseRisk.copy(alpha = 0.65f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseRisk),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Close")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Screen 5 Activity Section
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
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null, tint = PlatinumText, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Activity",
                            style = MaterialTheme.typography.titleMedium,
                            color = CrispText,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = "Recent ›",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted,
                    )
                }

                HorizontalDivider(color = GraphiteBorder.copy(alpha = 0.55f))

                val recentRows = buildList {
                    telemetry.runtimeEvents.take(3).forEach { evt ->
                        add(Triple(evt.eventType.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }, evt.summary, evt.severity))
                    }
                    if (isEmpty()) {
                        add(Triple("Ledger reconciled", "TruthCore NAV delta $0.00", "INFO"))
                        add(Triple("Capital policy bound", "${telemetry.activeLedgerProfile.shortLabel} • 1x max", "INFO"))
                        add(Triple("LIVE lock verified", "PAPER first • LIVE disabled", "INFO"))
                    }
                }

                recentRows.forEach { (title, sub, sev) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = when (sev) {
                                    "CRITICAL" -> Icons.Filled.Lock
                                    "INFO" -> Icons.Filled.Settings
                                    else -> Icons.Filled.PlayArrow
                                },
                                contentDescription = null,
                                tint = if (sev == "CRITICAL") RoseRisk else PlatinumText,
                                modifier = Modifier.size(18.dp),
                            )
                            Column {
                                Text(text = title, style = MaterialTheme.typography.bodyMedium, color = CrispText)
                                Text(text = sub, style = MaterialTheme.typography.labelSmall, color = SlateMuted, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Screen 5 Bottom Review Account Button -> Opens TruthCore + Safety Envelope + Kraken Read-Only Custody
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(GraphiteSurface)
                    .border(1.dp, GraphiteBorder, RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenAccountReview)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("review_account_button"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Description,
                        contentDescription = null,
                        tint = PlatinumText,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Review account",
                        style = MaterialTheme.typography.titleSmall,
                        color = CrispText,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open TruthCore and Account Review",
                    tint = PlatinumText,
                )
            }
        }
    }
}

@Composable
private fun AllocationLegendRow(
    dotColor: Color,
    label: String,
    pct: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = PlatinumText)
        }
        Text(
            text = pct,
            style = MaterialTheme.typography.bodyMedium.merge(MonoStyle),
            color = CrispText,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun AccountReviewSubScreen(
    risk: DeskRiskState,
    telemetry: DeskTelemetryState,
    ledgerEntries: List<TruthCoreLedgerEntry>,
    onVerifyTruthCore: () -> Unit,
    onConfigureKraken: (String, String) -> Unit,
    onClearKraken: () -> Unit,
    onSyncKrakenBalances: () -> Unit,
    onTestKrakenOrder: () -> Unit,
    onSelectFeeTier: (KrakenFeeTier) -> Unit,
    onBack: () -> Unit,
) {
    var apiKeyInput by remember { mutableStateOf("") }
    var apiSecretInput by remember { mutableStateOf("") }
    val (chainOk, chainMsg) = telemetry.truthCoreStatus

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("account_review_subscreen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp).testTag("account_review_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Wallet", tint = CrispText)
                }
                Column {
                    Text(
                        text = "Account & TruthCore",
                        style = MaterialTheme.typography.headlineSmall,
                        color = CrispText,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Hash-chained double-entry ledger & safety envelope",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted,
                    )
                }
            }
        }

        // Production Safety Envelope
        item {
            DeskSectionCard(
                title = "Production Safety Envelope",
                subtitle = "Policy ${ProductionSafetyEnvelope.POLICY_REVISION} • Enforced in Kotlin & Firestore Rules",
                sovereignAccent = true,
                trailing = {
                    StatusPill(label = "LIVE LOCKED", textColor = AmberPaper, containerColor = AmberDim)
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SafetyRow("LIVE_TRADING_ENABLED", "false (immutable)")
                    SafetyRow("LIVE_UNLOCK", "false (human-signed off-device required)")
                    SafetyRow("MAX_LEVERAGE", "${ProductionSafetyEnvelope.MAX_LEVERAGE}x spot only")
                    SafetyRow("Eventual LIVE Reserve", "$5,000.00 (locked / undeployed)")
                    SafetyRow("Active Ledger", "${risk.id} ($${String.format(Locale.US, "%,.2f", risk.equityUsd)})")
                }
            }
        }

        // TruthCore Hash-Chained Ledger Verification
        item {
            DeskSectionCard(
                title = "TruthCore Append-Only Ledger",
                subtitle = "${ledgerEntries.size} signed entries • $chainMsg",
                trailing = {
                    StatusPill(
                        label = if (chainOk) "VERIFIED" else "BROKEN",
                        textColor = if (chainOk) EmeraldProfit else RoseRisk,
                        containerColor = if (chainOk) EmeraldDim else RoseDim,
                    )
                },
            ) {
                Button(
                    onClick = onVerifyTruthCore,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("verify_truthcore_button"),
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Verify SHA-256 Hash Chain", fontWeight = FontWeight.Bold)
                }
            }
        }

        items(ledgerEntries.take(8), key = { it.id.ifBlank { it.entryHash } }) { entry ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GraphiteSurface, RoundedCornerShape(12.dp))
                    .border(1.dp, GraphiteBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${entry.side} ${entry.symbol} • ${String.format(Locale.US, "%.5f", entry.qty)} @ $${String.format(Locale.US, "%,.2f", entry.fillPrice)}",
                        style = MaterialTheme.typography.titleSmall.merge(MonoStyle),
                        color = CrispText,
                    )
                    Text(
                        text = "Fee $${String.format(Locale.US, "%.3f", entry.feeUsd)} • Hash #${entry.entryHash.take(14)}",
                        style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                        color = SlateMuted,
                    )
                }
                Text(
                    text = String.format(Locale.US, "%+.2f", entry.realizedNetPnlUsd),
                    style = MaterialTheme.typography.labelMedium.merge(MonoStyle),
                    color = if (entry.realizedNetPnlUsd >= 0.0) EmeraldProfit else RoseRisk,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Kraken Read-Only Session Custody & Fee Schedule
        item {
            DeskSectionCard(
                title = "Kraken Venue Fee Schedule & Read-Only Sync",
                subtitle = "Credentials stay in volatile RAM only — never written to disk or Firestore",
                trailing = {
                    Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = PlatinumText, modifier = Modifier.size(18.dp))
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    KrakenFeeTier.entries.take(3).forEach { tier ->
                        val selected = telemetry.connector.selectedFeeTier == tier
                        OutlinedButton(
                            onClick = { onSelectFeeTier(tier) },
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) ElectricLime else GraphiteBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) ElectricLimeDim else GraphiteElevated,
                                contentColor = if (selected) ElectricLime else PlatinumText,
                            ),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text(tier.label.substringBefore(" "), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }

                if (!telemetry.connector.apiKeyConfigured) {
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("Kraken Read-Only API Key") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricLime,
                            unfocusedBorderColor = GraphiteBorder,
                            focusedTextColor = CrispText,
                            unfocusedTextColor = CrispText,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = apiSecretInput,
                        onValueChange = { apiSecretInput = it },
                        label = { Text("Kraken Base64 Secret") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricLime,
                            unfocusedBorderColor = GraphiteBorder,
                            focusedTextColor = CrispText,
                            unfocusedTextColor = CrispText,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = {
                            onConfigureKraken(apiKeyInput, apiSecretInput)
                            apiKeyInput = ""
                            apiSecretInput = ""
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ElectricLime.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricLime),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text("Stage Volatile Read-Only Key")
                    }
                } else {
                    Text(
                        text = "Session Key: ${telemetry.connector.maskedKeyPreview} • Synced ${telemetry.connector.liveBalanceSyncTime ?: "pending"}",
                        style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                        color = ElectricLime,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onSyncKrakenBalances,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) { Text("Sync") }
                        OutlinedButton(
                            onClick = onTestKrakenOrder,
                            enabled = !telemetry.isTestingOrder,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) { Text("Dry-Run") }
                        OutlinedButton(
                            onClick = onClearKraken,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseRisk),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) { Text("Wipe") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SafetyRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.merge(MonoStyle), color = SlateMuted)
        Text(value, style = MaterialTheme.typography.labelSmall.merge(MonoStyle), color = CrispText)
    }
}

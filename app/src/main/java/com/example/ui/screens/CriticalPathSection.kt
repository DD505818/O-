package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.BnfVariantEvaluation
import com.example.engine.CapitalTierCertification
import com.example.engine.CriticalStageStatus
import com.example.ui.DeskSectionCard
import com.example.ui.DeskTelemetryState
import com.example.ui.StatusPill
import com.example.ui.theme.AmberDim
import com.example.ui.theme.AmberPaper
import com.example.ui.theme.EmeraldDim
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.GraphiteBorder
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.MonoStyle
import com.example.ui.theme.RoseDim
import com.example.ui.theme.RoseRisk
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SovereignGoldBright
import com.example.ui.theme.SovereignGoldDim
import com.example.ui.theme.VioletPrimary
import java.util.Locale

fun LazyListScope.criticalPathItems(
    telemetry: DeskTelemetryState,
    onRunCertification: () -> Unit,
) {
    val report = telemetry.criticalPathReport

    item {
        DeskSectionCard(
            title = "Campaign 3 Historical NET-Edge Certification",
            subtitle = "50,000 Monte Carlo • 10,000 Matched-Null • 3.2yr Protocol • Isolated from Live",
            sovereignAccent = true,
            trailing = {
                StatusPill(
                    label = "LIVE DISABLED",
                    textColor = AmberPaper,
                    containerColor = AmberDim,
                )
            }
        ) {
            Text(
                text = report?.summary
                    ?: "Run Campaign 3 independent historical NET-edge certification: 50,000 Monte Carlo block-bootstrap + 10,000 matched-null simulations, purged 70/30 OOS walk-forward across Kraken & Coinbase, $500–$5,000 capital checks, and immutable post-failure modification lock.",
                style = MaterialTheme.typography.bodySmall,
                color = SlateMuted,
            )

            Button(
                onClick = onRunCertification,
                enabled = !telemetry.isRunningCertification,
                colors = ButtonDefaults.buttonColors(containerColor = VioletPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("run_critical_path_button"),
            ) {
                Text(
                    text = if (telemetry.isRunningCertification) {
                        "Running 50,000 MC & 10,000 Matched-Null..."
                    } else {
                        "Run Campaign 3 Historical Certification"
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }

    if (report != null) {
        item {
            DeskSectionCard(
                title = "Dependency-Ordered Stages",
                subtitle = "No bypassing failed gates • Holdout Sealed #${report.holdoutSealHash.take(12)}",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.stages.forEach { stage ->
                        StageRow(stage)
                    }
                }
            }
        }

        item {
            DeskSectionCard(
                title = "Dual-Venue Data Provenance & Governance",
                subtitle = "Kraken + Coinbase L2 • ${report.preregisteredHypotheses.size} Frozen Hypotheses",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.venues.forEach { v ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(GraphiteElevated, RoundedCornerShape(10.dp))
                                .border(1.dp, GraphiteBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${v.venue} • ${v.symbol} (${v.liveCandleCount} bars)",
                                    style = MaterialTheme.typography.titleSmall.merge(MonoStyle),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Fee ${String.format(Locale.US, "%.2f", v.feeMakerPct)}%/${String.format(Locale.US, "%.2f", v.feeTakerPct)}% • RTT ${v.latencyMs}ms",
                                    style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                                    color = VioletPrimary,
                                )
                                Text(
                                    text = "SHA256 #${v.datasetHash.take(14)} • Seal #${v.holdoutSealHash.take(10)}",
                                    style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                                    color = SlateMuted,
                                )
                            }
                            StatusPill(
                                label = if (v.connected) "LIVE REST" else "CALIBRATED",
                                textColor = if (v.connected) EmeraldProfit else AmberPaper,
                                containerColor = if (v.connected) EmeraldDim else AmberDim,
                            )
                        }
                    }
                }
            }
        }

        item {
            val passedCount = report.mandatoryGates.count { it.passed }
            DeskSectionCard(
                title = "12 Mandatory Campaign 3 Gates",
                subtitle = "${report.bootstrapIterations} MC • ${report.matchedNullIterations} Matched-Null • ${report.historicalCoverageYears}yr Coverage",
                trailing = {
                    StatusPill(
                        label = "$passedCount / ${report.mandatoryGates.size} PASS",
                        textColor = if (report.allMandatoryGatesPassed) EmeraldProfit else RoseRisk,
                        containerColor = if (report.allMandatoryGatesPassed) EmeraldDim else RoseDim,
                    )
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    report.mandatoryGates.forEach { gate ->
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
                                    imageVector = if (gate.passed) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = if (gate.passed) EmeraldProfit else RoseRisk,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "${gate.name} (${gate.threshold})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (gate.passed) MaterialTheme.colorScheme.onSurface else RoseRisk,
                                )
                            }
                            Text(
                                text = gate.observed,
                                style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                                color = if (gate.passed) EmeraldProfit else RoseRisk,
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "BNF 3-VARIANT × 2-VENUE INDEPENDENT BACKTEST",
                style = MaterialTheme.typography.labelMedium,
                color = SovereignGoldBright,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp),
            )
        }

        items(report.bnfEvaluations, key = { "${it.variantId}_${it.venue}" }) { eval ->
            BnfEvaluationCard(eval)
        }

        item {
            DeskSectionCard(
                title = "Stage 5: $500 – $5,000 Capital Tier Certification",
                subtitle = "0.25% Risk • 1.5% Daily Loss • 4% PAPER DD • 1x Leverage",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.capitalTiers.forEach { tier ->
                        CapitalTierRow(tier)
                    }
                }
            }
        }
    }
}

@Composable
private fun StageRow(stage: CriticalStageStatus) {
    val (color, bg, label) = when {
        stage.blockedByPrevious -> Triple(RoseRisk, RoseDim, "BLOCKED")
        stage.passed -> Triple(EmeraldProfit, EmeraldDim, "PASS")
        else -> Triple(AmberPaper, AmberDim, "HALTED")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(GraphiteElevated, RoundedCornerShape(10.dp))
            .border(1.dp, GraphiteBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (stage.blockedByPrevious) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = RoseRisk, modifier = Modifier.size(14.dp))
                }
                Text(
                    text = "${stage.stageNumber}. ${stage.code} • ${stage.title}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = stage.details,
                style = MaterialTheme.typography.bodySmall,
                color = SlateMuted,
            )
        }
        StatusPill(label = label, textColor = color, containerColor = bg)
    }
}

@Composable
private fun BnfEvaluationCard(eval: BnfVariantEvaluation) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(GraphiteElevated, RoundedCornerShape(12.dp))
            .border(1.dp, GraphiteBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${eval.variantId} • ${eval.venue}",
                    style = MaterialTheme.typography.titleSmall.merge(MonoStyle),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = eval.variantLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted,
                )
            }
            StatusPill(
                label = if (eval.passedAllGates) "SURVIVOR" else "REJECTED",
                textColor = if (eval.passedAllGates) EmeraldProfit else RoseRisk,
                containerColor = if (eval.passedAllGates) EmeraldDim else RoseDim,
            )
        }

        Text(
            text = "OOS: ${eval.oosTrades} trd • NET ${String.format(Locale.US, "%+.2f", eval.netExpectancyUsd)} • PF ${String.format(Locale.US, "%.2f", eval.profitFactor)} • Sharpe ${String.format(Locale.US, "%.2f", eval.oosSharpe)}",
            style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "2x Cost ${String.format(Locale.US, "%+.2f", eval.doubleCostExpectancyUsd)} • WFO ${String.format(Locale.US, "%.0f", eval.walkForwardFoldPassPct)}% • Ablation ΔPF ${String.format(Locale.US, "%+.2f", eval.ablationDeltaPf)}",
            style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
            color = VioletPrimary,
        )
        Text(
            text = "50k MC: Ruin ${String.format(Locale.US, "%.2f", eval.ruinProbPct)}% • NegRet ${String.format(Locale.US, "%.1f", eval.negReturnProbPct)}% • P95DD ${String.format(Locale.US, "%.2f", eval.p95DrawdownPct)}% • 10k Null p=${String.format(Locale.US, "%.4f", eval.matchedNullPValue)}",
            style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
            color = SlateMuted,
        )
        if (!eval.rejectionReason.isNullOrBlank()) {
            Text(
                text = "Rejected (Modification Locked): ${eval.rejectionReason}",
                style = MaterialTheme.typography.labelSmall,
                color = RoseRisk,
            )
        }
    }
}

@Composable
private fun CapitalTierRow(tier: CapitalTierCertification) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(GraphiteElevated, RoundedCornerShape(10.dp))
            .border(1.dp, GraphiteBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "$${String.format(Locale.US, "%,.0f", tier.startingCapitalUsd)} Capital Tier",
                style = MaterialTheme.typography.titleSmall.merge(MonoStyle),
                color = SovereignGoldBright,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Risk $${String.format(Locale.US, "%.2f", tier.perTradeRiskUsd)} (0.25%) • Daily $${String.format(Locale.US, "%.2f", tier.dailyLossCapUsd)} • PAPER DD $${String.format(Locale.US, "%.2f", tier.paperDrawdownCapUsd)}",
                style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                color = SlateMuted,
            )
            Text(
                text = "Reconcile Δ $${String.format(Locale.US, "%.4f", tier.reconciliationDeltaUsd)} • Kill Halt ${if (tier.emergencyHaltVerified) "OK" else "FAIL"}",
                style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        StatusPill(
            label = if (tier.passed) "CERTIFIED" else "FAIL",
            textColor = if (tier.passed) EmeraldProfit else RoseRisk,
            containerColor = if (tier.passed) EmeraldDim else RoseDim,
        )
    }
}

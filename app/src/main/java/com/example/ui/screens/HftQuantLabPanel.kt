package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.HftQuantStackSnapshot
import com.example.engine.HftStackConfig
import com.example.engine.QuantRepoId
import com.example.engine.QuantRepoMetadata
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
fun HftQuantLabContent(
    telemetry: DeskTelemetryState,
    onRefreshStack: () -> Unit,
    onSyncRepos: () -> Unit,
    onUpdateConfig: ((HftStackConfig) -> HftStackConfig) -> Unit,
    onAuditWithJarvis: (String) -> Unit,
) {
    val context = LocalContext.current
    val stack = telemetry.hftQuantStack
    val reposById = remember(telemetry.quantRepos) {
        telemetry.quantRepos.associateBy { it.id }
    }
    var selectedRepoFilter by rememberSaveable { mutableStateOf("ALL") }
    var activeMcpToolName by rememberSaveable { mutableStateOf("get_paper_account") }

    fun openExternalRepo(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }
    }

    val syncedCount = telemetry.quantRepos.count { it.liveSynced }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("hft_quant_lab_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            DeskSectionCard(
                title = "7-Repo Open-Source Quant Stack",
                subtitle = "PAPER TESTING ONLY • $syncedCount/7 GitHub Upstream Synced • LIVE Locked",
                sovereignAccent = true,
                trailing = {
                    StatusPill(
                        label = "7/7 ACTIVE",
                        textColor = ElectricLime,
                        containerColor = ElectricLimeDim,
                    )
                },
            ) {
                Text(
                    text = "All 7 repositories integrated natively for PAPER testing on live Kraken candles & L2 order books: TradingAgents, Freqtrade, Qlib, NautilusTrader, LEAN, Hummingbot, and Alpaca MCP.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onSyncRepos,
                        enabled = !telemetry.isSyncingRepos,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = ObsidianBg),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("sync_github_repos_button"),
                    ) {
                        if (telemetry.isSyncingRepos) {
                            CircularProgressIndicator(
                                color = ObsidianBg,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (telemetry.isSyncingRepos) "Syncing..." else "Sync 7 Repos", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            onAuditWithJarvis(
                                "Audit our live 7-Repo Quant Stack for ${telemetry.activeSymbol}: review Hummingbot Avellaneda-Stoikov spread edge, Freqtrade dry-run backtest, Qlib Alpha158 factors, TradingAgents Bull vs Bear debate, NautilusTrader L2 fill simulation, LEAN pipeline, and Alpaca MCP read-only telemetry."
                            )
                        },
                        border = BorderStroke(1.dp, ElectricLime),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricLime),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("audit_hft_jarvis_button"),
                    ) {
                        Icon(Icons.Filled.AutoGraph, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Audit w/ Jarvis", fontWeight = FontWeight.SemiBold)
                    }
                }

                // Interactive 7-Repo Selector Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RepoFilterPill(
                        label = "All 7",
                        selected = selectedRepoFilter == "ALL",
                        tag = "repo_filter_all",
                        onClick = { selectedRepoFilter = "ALL" },
                    )
                    QuantRepoId.entries.forEach { repoId ->
                        val meta = reposById[repoId]
                        val starSuffix = meta?.stars?.let { " ★${formatCompactCount(it)}" } ?: ""
                        RepoFilterPill(
                            label = "${repoId.displayName}$starSuffix",
                            selected = selectedRepoFilter == repoId.name,
                            tag = "repo_filter_${repoId.name.lowercase(Locale.US)}",
                            onClick = { selectedRepoFilter = repoId.name },
                        )
                    }
                }
            }
        }

        if (stack == null) {
            item {
                DeskSectionCard(
                    title = "Initializing 7-Repo Engines",
                    subtitle = "Tap Recalculate to run all 7 PAPER modules on live Kraken telemetry.",
                ) {
                    Button(
                        onClick = onRefreshStack,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = ObsidianBg),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Recalculate All 7 Engines", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            val showAll = selectedRepoFilter == "ALL"

            if (showAll || selectedRepoFilter == QuantRepoId.TRADING_AGENTS.name) {
                item {
                    TradingAgentsRepoCard(
                        stack = stack,
                        meta = reposById[QuantRepoId.TRADING_AGENTS],
                        onOpenGitHub = { openExternalRepo(reposById[QuantRepoId.TRADING_AGENTS]?.htmlUrl ?: QuantRepoId.TRADING_AGENTS.htmlUrl) },
                        onRunAiDebate = {
                            onAuditWithJarvis(
                                "Act as the TradingAgents debate coordinator for ${stack.symbol}. Compare the Bull thesis (${stack.tradingAgents.bullThesis}) against the Bear thesis (${stack.tradingAgents.bearThesis}), weigh our 4 specialist analysts, and conclude whether a PAPER-only entry makes sense under AEGIS (${stack.tradingAgents.aegisFinalVerdict})."
                            )
                        },
                    )
                }
            }

            if (showAll || selectedRepoFilter == QuantRepoId.FREQTRADE.name) {
                item {
                    FreqtradeRepoCard(
                        stack = stack,
                        meta = reposById[QuantRepoId.FREQTRADE],
                        onOpenGitHub = { openExternalRepo(reposById[QuantRepoId.FREQTRADE]?.htmlUrl ?: QuantRepoId.FREQTRADE.htmlUrl) },
                        onUpdateConfig = onUpdateConfig,
                    )
                }
            }

            if (showAll || selectedRepoFilter == QuantRepoId.QLIB.name) {
                item {
                    QlibRepoCard(
                        stack = stack,
                        meta = reposById[QuantRepoId.QLIB],
                        onOpenGitHub = { openExternalRepo(reposById[QuantRepoId.QLIB]?.htmlUrl ?: QuantRepoId.QLIB.htmlUrl) },
                        onUpdateConfig = onUpdateConfig,
                    )
                }
            }

            if (showAll || selectedRepoFilter == QuantRepoId.NAUTILUS_TRADER.name) {
                item {
                    NautilusRepoCard(
                        stack = stack,
                        meta = reposById[QuantRepoId.NAUTILUS_TRADER],
                        onOpenGitHub = { openExternalRepo(reposById[QuantRepoId.NAUTILUS_TRADER]?.htmlUrl ?: QuantRepoId.NAUTILUS_TRADER.htmlUrl) },
                        onUpdateConfig = onUpdateConfig,
                    )
                }
            }

            if (showAll || selectedRepoFilter == QuantRepoId.LEAN.name) {
                item {
                    LeanRepoCard(
                        stack = stack,
                        meta = reposById[QuantRepoId.LEAN],
                        onOpenGitHub = { openExternalRepo(reposById[QuantRepoId.LEAN]?.htmlUrl ?: QuantRepoId.LEAN.htmlUrl) },
                        onRefreshStack = onRefreshStack,
                    )
                }
            }

            if (showAll || selectedRepoFilter == QuantRepoId.HUMMINGBOT.name) {
                item {
                    HummingbotRepoCard(
                        stack = stack,
                        meta = reposById[QuantRepoId.HUMMINGBOT],
                        onOpenGitHub = { openExternalRepo(reposById[QuantRepoId.HUMMINGBOT]?.htmlUrl ?: QuantRepoId.HUMMINGBOT.htmlUrl) },
                        onUpdateConfig = onUpdateConfig,
                    )
                }
            }

            if (showAll || selectedRepoFilter == QuantRepoId.ALPACA_MCP.name) {
                item {
                    AlpacaMcpRepoCard(
                        stack = stack,
                        meta = reposById[QuantRepoId.ALPACA_MCP],
                        activeToolName = activeMcpToolName,
                        onSelectTool = { activeMcpToolName = it },
                        onOpenGitHub = { openExternalRepo(reposById[QuantRepoId.ALPACA_MCP]?.htmlUrl ?: QuantRepoId.ALPACA_MCP.htmlUrl) },
                        onSendPayloadToJarvis = { toolName, jsonPayload ->
                            onAuditWithJarvis(
                                "Interpret this live Alpaca MCP read-only JSON-RPC response from tool `$toolName` and highlight any risk or edge implications: $jsonPayload"
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RepoMetadataBanner(
    repoId: QuantRepoId,
    meta: QuantRepoMetadata?,
    onOpenGitHub: () -> Unit,
) {
    val starsText = meta?.stars?.let { "★ ${formatCompactCount(it)}" } ?: "OSS"
    val langText = meta?.language ?: repoId.defaultLanguage
    val branchText = meta?.defaultBranch ?: "main"
    val syncLabel = if (meta?.liveSynced == true) "GITHUB LIVE" else "BUILT-IN ENGINE"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(GraphiteSurface, RoundedCornerShape(10.dp))
            .border(1.dp, GraphiteBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = repoId.fullSlug,
                style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = ElectricLime,
            )
            Text(
                text = "$starsText • $langText • $branchText • $syncLabel",
                style = MonoStyle.copy(fontSize = 10.sp),
                color = SlateMuted,
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onOpenGitHub)
                .padding(horizontal = 10.dp)
                .testTag("open_repo_${repoId.name.lowercase(Locale.US)}"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("GitHub", style = MaterialTheme.typography.labelSmall, color = PlatinumText, fontWeight = FontWeight.SemiBold)
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Open ${repoId.displayName} on GitHub",
                    tint = ElectricLime,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun TradingAgentsRepoCard(
    stack: HftQuantStackSnapshot,
    meta: QuantRepoMetadata?,
    onOpenGitHub: () -> Unit,
    onRunAiDebate: () -> Unit,
) {
    val debate = stack.tradingAgents
    DeskSectionCard(
        title = "1. TradingAgents • Multi-Agent Debate",
        subtitle = "Analysts -> Bull vs Bear -> Trader -> AEGIS (Advisory Only)",
        trailing = {
            StatusPill(
                label = "BULL ${debate.bullConvictionPct}%",
                textColor = if (debate.bullConvictionPct >= 55) EmeraldProfit else AmberPaper,
                containerColor = if (debate.bullConvictionPct >= 55) EmeraldDim else AmberDim,
            )
        },
    ) {
        RepoMetadataBanner(QuantRepoId.TRADING_AGENTS, meta, onOpenGitHub)

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("BULL ${debate.bullConvictionPct}%", style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = EmeraldProfit)
                Text("BEAR ${debate.bearConvictionPct}%", style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = RoseRisk)
            }
            LinearProgressIndicator(
                progress = { (debate.bullConvictionPct / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = EmeraldProfit,
                trackColor = RoseRisk.copy(alpha = 0.65f),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("BULL: ${debate.bullThesis}", style = MaterialTheme.typography.bodySmall, color = PlatinumText)
            Text("BEAR: ${debate.bearThesis}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
        }

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            debate.analysts.forEach { analyst ->
                val tone = when (analyst.stance) {
                    "BULL" -> EmeraldProfit
                    "BEAR" -> RoseRisk
                    else -> AmberPaper
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GraphiteCard, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(analyst.role, style = MaterialTheme.typography.labelSmall, color = CrispText, fontWeight = FontWeight.SemiBold)
                        Text(analyst.evidence, style = MonoStyle.copy(fontSize = 10.sp), color = SlateMuted)
                    }
                    StatusPill(
                        label = analyst.stance,
                        textColor = tone,
                        containerColor = if (analyst.stance == "BULL") EmeraldDim else if (analyst.stance == "BEAR") RoseDim else AmberDim,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(GraphiteElevated, RoundedCornerShape(10.dp))
                .border(1.dp, GraphiteBorder, RoundedCornerShape(10.dp))
                .padding(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("TRADER: ${debate.traderProposal}", style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = ElectricLime)
                Text("AEGIS: ${debate.aegisFinalVerdict}", style = MonoStyle.copy(fontSize = 11.sp), color = PlatinumText)
            }
        }

        OutlinedButton(
            onClick = onRunAiDebate,
            border = BorderStroke(1.dp, ElectricLime),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricLime),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("run_trading_agents_ai_debate"),
        ) {
            Icon(Icons.Filled.AutoGraph, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Stream Live LLM Bull/Bear Debate in Jarvis", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun FreqtradeRepoCard(
    stack: HftQuantStackSnapshot,
    meta: QuantRepoMetadata?,
    onOpenGitHub: () -> Unit,
    onUpdateConfig: ((HftStackConfig) -> HftStackConfig) -> Unit,
) {
    val ft = stack.freqtradeMonitor
    val bt = ft.backtest
    val cfg = stack.config
    val netColor = if (bt.netReturnPct >= 0.0) EmeraldProfit else RoseRisk

    DeskSectionCard(
        title = "2. Freqtrade • Dry-Run Backtester & FreqAI",
        subtitle = "${ft.activeContractLabel} • ${bt.barsEvaluated} Closed Bars • PSI ${String.format(Locale.US, "%.3f", ft.featureDriftPsi)}",
        trailing = {
            StatusPill(
                label = if (ft.driftHealthy) "FREQAI OK" else "PSI DRIFT",
                textColor = if (ft.driftHealthy) EmeraldProfit else AmberPaper,
                containerColor = if (ft.driftHealthy) EmeraldDim else AmberDim,
            )
        },
    ) {
        RepoMetadataBanner(QuantRepoId.FREQTRADE, meta, onOpenGitHub)

        // Interactive ROI Target Selector
        Text("ROI Target & Stop-Loss (Causal Closed-Bar Dry-Run)", style = MaterialTheme.typography.labelSmall, color = PlatinumText)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1.5, 2.0, 3.5).forEach { roi ->
                val active = kotlin.math.abs(cfg.freqtradeRoiPct - roi) < 0.05
                CompactSelectChip(
                    label = "ROI +${String.format(Locale.US, "%.1f", roi)}%",
                    selected = active,
                    modifier = Modifier.weight(1f),
                    onClick = { onUpdateConfig { it.copy(freqtradeRoiPct = roi) } },
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0.8, 1.2, 2.0).forEach { sl ->
                val active = kotlin.math.abs(cfg.freqtradeStopLossPct - sl) < 0.05
                CompactSelectChip(
                    label = "SL -${String.format(Locale.US, "%.1f", sl)}%",
                    selected = active,
                    modifier = Modifier.weight(1f),
                    onClick = { onUpdateConfig { it.copy(freqtradeStopLossPct = sl) } },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Trailing Stop Ratchet", style = MaterialTheme.typography.bodySmall, color = CrispText)
            Switch(
                checked = cfg.freqtradeTrailingStop,
                onCheckedChange = { enabled -> onUpdateConfig { it.copy(freqtradeTrailingStop = enabled) } },
                colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBg, checkedTrackColor = ElectricLime),
                modifier = Modifier.testTag("freqtrade_trailing_switch"),
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuantStatBox("TRADES / WIN%", "${bt.tradesCount} / ${String.format(Locale.US, "%.0f", bt.winRatePct)}%", CrispText, Modifier.weight(1f))
            QuantStatBox("GROSS RET", "${String.format(Locale.US, "%+.2f", bt.grossReturnPct)}%", PlatinumText, Modifier.weight(1f))
            QuantStatBox("NET (AFTER FEE)", "${String.format(Locale.US, "%+.2f", bt.netReturnPct)}%", netColor, Modifier.weight(1f))
        }
        Text(
            text = "Kraken Fee Drag: -${String.format(Locale.US, "%.2f", bt.totalFeeDragPct)}% • Max DD: ${String.format(Locale.US, "%.2f", bt.maxDrawdownPct)}% • ${ft.freqAiStatus}",
            style = MonoStyle.copy(fontSize = 11.sp),
            color = SlateMuted,
        )
    }
}

@Composable
private fun QlibRepoCard(
    stack: HftQuantStackSnapshot,
    meta: QuantRepoMetadata?,
    onOpenGitHub: () -> Unit,
    onUpdateConfig: ((HftStackConfig) -> HftStackConfig) -> Unit,
) {
    val qlib = stack.qlibFactors
    val compColor = when {
        qlib.compositeAlphaZ >= 0.45 -> EmeraldProfit
        qlib.compositeAlphaZ <= -0.45 -> RoseRisk
        else -> AmberPaper
    }

    DeskSectionCard(
        title = "3. Qlib • Causal Alpha158 Factor Matrix",
        subtitle = "Zero-Lookahead (${qlib.lookbackBars}b) • RankIC ${String.format(Locale.US, "%+.2f", qlib.rollingRankIcProxy)}",
        trailing = {
            StatusPill(
                label = "${String.format(Locale.US, "%+.2f", qlib.compositeAlphaZ)}σ",
                textColor = compColor,
                containerColor = if (qlib.compositeAlphaZ >= 0.45) EmeraldDim else if (qlib.compositeAlphaZ <= -0.45) RoseDim else AmberDim,
            )
        },
    ) {
        RepoMetadataBanner(QuantRepoId.QLIB, meta, onOpenGitHub)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(12, 24, 48).forEach { bars ->
                CompactSelectChip(
                    label = "${bars}-Bar Window",
                    selected = stack.config.qlibLookbackBars == bars,
                    modifier = Modifier.weight(1f),
                    onClick = { onUpdateConfig { it.copy(qlibLookbackBars = bars) } },
                )
            }
        }

        Text("Composite Alpha Bias: ${qlib.signalBias}", style = MonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = compColor)

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            qlib.factors.forEach { factor ->
                val tone = if (factor.bullish) EmeraldProfit else RoseRisk
                val norm = ((factor.zScore + 3.0) / 6.0).toFloat().coerceIn(0f, 1f)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GraphiteCard, RoundedCornerShape(8.dp))
                        .border(1.dp, GraphiteBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${factor.code} • ${factor.label}", style = MaterialTheme.typography.labelSmall, color = CrispText, fontWeight = FontWeight.SemiBold)
                        Text("${String.format(Locale.US, "%+.2f", factor.zScore)}σ (${factor.rawDetail})", style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = tone)
                    }
                    LinearProgressIndicator(
                        progress = { norm },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                        color = tone,
                        trackColor = GraphiteElevated,
                    )
                }
            }
        }
    }
}

@Composable
private fun NautilusRepoCard(
    stack: HftQuantStackSnapshot,
    meta: QuantRepoMetadata?,
    onOpenGitHub: () -> Unit,
    onUpdateConfig: ((HftStackConfig) -> HftStackConfig) -> Unit,
) {
    val naut = stack.nautilusHealth
    val fill = naut.simulatedFill
    val cfg = stack.config

    DeskSectionCard(
        title = "4. NautilusTrader • L2 Matching Simulator",
        subtitle = "Event-Driven Snapshot/Delta Book • Seq #${naut.sequenceId}",
        trailing = {
            StatusPill(
                label = if (naut.bookNonCrossed) "L2 SYNCED" else "QUARANTINED",
                textColor = if (naut.bookNonCrossed) EmeraldProfit else RoseRisk,
                containerColor = if (naut.bookNonCrossed) EmeraldDim else RoseDim,
            )
        },
    ) {
        RepoMetadataBanner(QuantRepoId.NAUTILUS_TRADER, meta, onOpenGitHub)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("BUY", "SELL").forEach { side ->
                CompactSelectChip(
                    label = side,
                    selected = cfg.nautilusSimSide == side,
                    modifier = Modifier.weight(1f),
                    onClick = { onUpdateConfig { it.copy(nautilusSimSide = side) } },
                )
            }
            listOf(100.0, 250.0, 500.0).forEach { usd ->
                CompactSelectChip(
                    label = "$${usd.toInt()}",
                    selected = kotlin.math.abs(cfg.nautilusSimNotionalUsd - usd) < 1.0,
                    modifier = Modifier.weight(1f),
                    onClick = { onUpdateConfig { it.copy(nautilusSimNotionalUsd = usd) } },
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuantStatBox("VWAP FILL (${fill.side})", "$${String.format(Locale.US, "%,.2f", fill.vwapFillPrice)}", ElectricLime, Modifier.weight(1f))
            QuantStatBox("SLIPPAGE", "${String.format(Locale.US, "%.2f", fill.slippageBps)} bps", if (fill.slippageBps <= 3.0) EmeraldProfit else AmberPaper, Modifier.weight(1f))
            QuantStatBox("TAKER FEE", "$${String.format(Locale.US, "%.2f", fill.estimatedFeeUsd)}", AmberPaper, Modifier.weight(1f))
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuantStatBox("DEPTH5 BID/ASK", "$${String.format(Locale.US, "%.0f", naut.bidDepth5Usd / 1000.0)}k / $${String.format(Locale.US, "%.0f", naut.askDepth5Usd / 1000.0)}k", CrispText, Modifier.weight(1f))
            QuantStatBox("LATENCY p50/p95", "${naut.p50Ms}ms / ${naut.p95Ms}ms", PlatinumText, Modifier.weight(1f))
        }

        Text(
            text = "Qty ${String.format(Locale.US, "%.5f", fill.filledQty)} (${if (fill.fullyFilled) "100% FILLED" else "PARTIAL"}) • Book Impact ${String.format(Locale.US, "%.2f", fill.depthConsumedPct)}% • Crossed Quarantines: ${naut.crossedBookQuarantines}",
            style = MonoStyle.copy(fontSize = 11.sp),
            color = SlateMuted,
        )
    }
}

@Composable
private fun LeanRepoCard(
    stack: HftQuantStackSnapshot,
    meta: QuantRepoMetadata?,
    onOpenGitHub: () -> Unit,
    onRefreshStack: () -> Unit,
) {
    val allHealthy = stack.leanPipeline.all { it.healthy }
    DeskSectionCard(
        title = "5. LEAN • 5-Stage Institutional Pipeline",
        subtitle = "Universe -> Alpha -> Portfolio -> Execution -> Risk",
        trailing = {
            StatusPill(
                label = if (allHealthy) "5/5 READY" else "GUARD ACTIVE",
                textColor = if (allHealthy) EmeraldProfit else AmberPaper,
                containerColor = if (allHealthy) EmeraldDim else AmberDim,
            )
        },
    ) {
        RepoMetadataBanner(QuantRepoId.LEAN, meta, onOpenGitHub)

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            stack.leanPipeline.forEach { stage ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GraphiteCard, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${stage.index}. ${stage.stage} — ${stage.engineBinding}", style = MaterialTheme.typography.labelSmall, color = CrispText)
                    StatusPill(
                        label = stage.status,
                        textColor = if (stage.healthy) EmeraldProfit else AmberPaper,
                        containerColor = if (stage.healthy) EmeraldDim else AmberDim,
                    )
                }
            }
        }

        OutlinedButton(
            onClick = onRefreshStack,
            border = BorderStroke(1.dp, GraphiteBorder),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = PlatinumText),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("refresh_hft_stack_button"),
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Run Full 5-Stage LEAN Dry-Run Audit")
        }
    }
}

@Composable
private fun HummingbotRepoCard(
    stack: HftQuantStackSnapshot,
    meta: QuantRepoMetadata?,
    onOpenGitHub: () -> Unit,
    onUpdateConfig: ((HftStackConfig) -> HftStackConfig) -> Unit,
) {
    val q = stack.hummingbotQuote
    val edgeColor = if (q.makerEdgeViable) EmeraldProfit else RoseRisk

    DeskSectionCard(
        title = "6. Hummingbot • Avellaneda-Stoikov Quoter",
        subtitle = "${q.symbol} • Inventory-Skewed Market Making",
        trailing = {
            StatusPill(
                label = if (q.makerEdgeViable) "EDGE > FEE" else "FEE DRAG",
                textColor = edgeColor,
                containerColor = if (q.makerEdgeViable) EmeraldDim else RoseDim,
            )
        },
    ) {
        RepoMetadataBanner(QuantRepoId.HUMMINGBOT, meta, onOpenGitHub)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuantStatBox("OPTIMAL BID", "$${String.format(Locale.US, "%,.2f", q.optimalBid)}", EmeraldProfit, Modifier.weight(1f))
            QuantStatBox("RESERVATION r", "$${String.format(Locale.US, "%,.2f", q.reservationPrice)}", ElectricLime, Modifier.weight(1f))
            QuantStatBox("OPTIMAL ASK", "$${String.format(Locale.US, "%,.2f", q.optimalAsk)}", RoseRisk, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuantStatBox("A-S SPREAD", "${String.format(Locale.US, "%.1f", q.optimalSpreadBps)} bps", CrispText, Modifier.weight(1f))
            QuantStatBox("RT MAKER FEE", "${String.format(Locale.US, "%.1f", q.roundTripMakerFeeBps)} bps", AmberPaper, Modifier.weight(1f))
            QuantStatBox("NET EDGE", "${String.format(Locale.US, "%+.1f", q.netSpreadEdgeBps)} bps", edgeColor, Modifier.weight(1f))
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Risk Aversion γ = ${String.format(Locale.US, "%.2f", stack.config.asGamma)}   •   Arrival Intensity κ = ${String.format(Locale.US, "%.2f", stack.config.asKappa)}",
                style = MonoStyle.copy(fontSize = 11.sp),
                color = PlatinumText,
            )
            Slider(
                value = stack.config.asGamma.toFloat(),
                onValueChange = { v -> onUpdateConfig { it.copy(asGamma = v.toDouble()) } },
                valueRange = 0.05f..1.00f,
                colors = SliderDefaults.colors(thumbColor = ElectricLime, activeTrackColor = ElectricLime),
                modifier = Modifier.testTag("hummingbot_gamma_slider"),
            )
            Slider(
                value = stack.config.asKappa.toFloat(),
                onValueChange = { v -> onUpdateConfig { it.copy(asKappa = v.toDouble()) } },
                valueRange = 0.50f..4.00f,
                colors = SliderDefaults.colors(thumbColor = EmeraldProfit, activeTrackColor = EmeraldProfit),
                modifier = Modifier.testTag("hummingbot_kappa_slider"),
            )
        }

        Text(
            text = "Inventory skew q=${String.format(Locale.US, "%+.2f", q.inventorySkewRatio)} (${String.format(Locale.US, "%+.2f", q.inventorySkewBps)} bps) • Live Kraken spread ${String.format(Locale.US, "%.2f", q.liveSpreadBps)} bps.",
            style = MonoStyle.copy(fontSize = 11.sp),
            color = SlateMuted,
        )
    }
}

@Composable
private fun AlpacaMcpRepoCard(
    stack: HftQuantStackSnapshot,
    meta: QuantRepoMetadata?,
    activeToolName: String,
    onSelectTool: (String) -> Unit,
    onOpenGitHub: () -> Unit,
    onSendPayloadToJarvis: (String, String) -> Unit,
) {
    val mcp = stack.alpacaMcp
    val selectedTool = mcp.tools.firstOrNull { it.name == activeToolName } ?: mcp.tools.first()

    DeskSectionCard(
        title = "7. Alpaca MCP • Read-Only JSON-RPC Console",
        subtitle = "Model Context Protocol Bridge • Order Signing Disabled",
        trailing = {
            StatusPill(
                label = if (mcp.readOnlyEnforced && mcp.liveOrderSigningDisabled) "READ-ONLY" else "LOCK ERR",
                textColor = ElectricLime,
                containerColor = ElectricLimeDim,
            )
        },
    ) {
        RepoMetadataBanner(QuantRepoId.ALPACA_MCP, meta, onOpenGitHub)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            mcp.tools.forEach { tool ->
                RepoFilterPill(
                    label = tool.name,
                    selected = tool.name == selectedTool.name,
                    tag = "mcp_tool_${tool.name}",
                    onClick = { onSelectTool(tool.name) },
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianBg, RoundedCornerShape(10.dp))
                .border(1.dp, GraphiteBorder, RoundedCornerShape(10.dp))
                .padding(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Terminal, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(14.dp))
                        Text(selectedTool.name, style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = ElectricLime)
                    }
                    StatusPill(label = selectedTool.scope, textColor = EmeraldProfit, containerColor = EmeraldDim)
                }
                Text(
                    text = selectedTool.jsonResponse,
                    style = MonoStyle.copy(fontSize = 10.sp),
                    color = PlatinumText,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(RoseDim.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("submit_live_order", style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = RoseRisk)
            StatusPill(label = "DISABLED • LIVE LOCKED", textColor = RoseRisk, containerColor = RoseDim)
        }

        OutlinedButton(
            onClick = { onSendPayloadToJarvis(selectedTool.name, selectedTool.jsonResponse) },
            border = BorderStroke(1.dp, ElectricLime),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricLime),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("send_mcp_to_jarvis_button"),
        ) {
            Icon(Icons.Filled.AutoGraph, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Send `${selectedTool.name}` Output to Jarvis", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun RepoFilterPill(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) ElectricLime else GraphiteCard)
            .border(1.dp, if (selected) ElectricLime else GraphiteBorder, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(tag),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) ObsidianBg else PlatinumText,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun CompactSelectChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) ElectricLimeDim else GraphiteCard)
            .border(1.dp, if (selected) ElectricLime else GraphiteBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
    ) {
        Text(
            text = label,
            style = MonoStyle.copy(fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) ElectricLime else PlatinumText,
            maxLines = 1,
        )
    }
}

@Composable
private fun QuantStatBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(GraphiteCard, RoundedCornerShape(8.dp))
            .border(1.dp, GraphiteBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = SlateMuted, fontSize = 9.sp)
        Text(value, style = MonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = accent)
    }
}

private fun formatCompactCount(n: Int): String = when {
    n >= 1_000 -> String.format(Locale.US, "%.1fk", n / 1_000.0)
    else -> n.toString()
}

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.PaperPosition
import com.example.ui.CandlestickMambaChart
import com.example.ui.DeskSectionCard
import com.example.ui.DeskTelemetryState
import com.example.ui.MicrostructureTelemetryStrip
import com.example.ui.MidasWaterfallView
import com.example.ui.MiniSparklineCanvas
import com.example.ui.OrderBookLadder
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

private val WATCHLIST_SYMBOLS = listOf("BTC/USD", "ETH/USD", "SOL/USD")

@Composable
fun TerminalExecutionScreen(
    telemetry: DeskTelemetryState,
    onSwitchSymbol: (String) -> Unit,
    onSelectTimeframe: (String) -> Unit,
    onToggleOrderPref: (Boolean) -> Unit,
    onRunCycle: (Boolean) -> Unit,
    onClosePosition: (PaperPosition) -> Unit,
) {
    var symbolMenuExpanded by remember { mutableStateOf(false) }
    val activeQuote = telemetry.tickers.firstOrNull { it.symbol == telemetry.activeSymbol }
    val spotPrice = telemetry.book?.mid ?: activeQuote?.lastPrice ?: 0.0
    val isLive = telemetry.book?.isLiveVenueFeed == true || telemetry.wsConnected

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("markets_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Screen 2 Header: BTC / USD Dropdown + Live Market Preview
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { symbolMenuExpanded = true }
                            .padding(vertical = 4.dp)
                            .testTag("symbol_selector_header"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = telemetry.activeSymbol.replace("/", " / "),
                                style = MaterialTheme.typography.headlineMedium,
                                color = CrispText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 30.sp,
                            )
                            Text(
                                text = if (isLive) {
                                    "Live Kraken • $${String.format(Locale.US, "%,.2f", spotPrice)} • ${telemetry.regime.name.replace("_", " ")}"
                                } else {
                                    "Market preview (Stale/Offline) • $${String.format(Locale.US, "%,.2f", spotPrice)}"
                                },
                                style = MaterialTheme.typography.bodySmall.merge(MonoStyle),
                                color = if (isLive) PlatinumText else AmberPaper,
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Select market pair",
                            tint = PlatinumText,
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    DropdownMenu(
                        expanded = symbolMenuExpanded,
                        onDismissRequest = { symbolMenuExpanded = false },
                        containerColor = GraphiteSurface,
                    ) {
                        WATCHLIST_SYMBOLS.forEach { sym ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = sym.replace("/", " / "),
                                        style = MaterialTheme.typography.titleSmall.merge(MonoStyle),
                                        color = if (sym == telemetry.activeSymbol) ElectricLime else CrispText,
                                    )
                                },
                                onClick = {
                                    symbolMenuExpanded = false
                                    onSwitchSymbol(sym)
                                },
                            )
                        }
                    }
                }
            }
        }

        // Screen 2 Candlestick Chart + 1H / 4H / 1D Electric Lime Pill Selector
        item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                CandlestickMambaChart(
                    candles = telemetry.candles,
                    overlay = telemetry.lastReport?.mambaOverlay,
                    vwapPrice = telemetry.microIntel?.vwap,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf("1H", "4H", "1D").forEach { tf ->
                        val selected = telemetry.selectedTimeframe == tf
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { onSelectTimeframe(tf) }
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                                .testTag("timeframe_pill_$tf"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) ElectricLime else Color.Transparent)
                                    .padding(horizontal = 22.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    text = tf,
                                    style = MaterialTheme.typography.labelLarge.merge(MonoStyle),
                                    color = if (selected) ObsidianBg else PlatinumText,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Screen 2 Watchlist Card (BTC/USD, ETH/USD, SOL/USD with inline sparklines)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GraphiteSurface, RoundedCornerShape(18.dp))
                    .border(1.dp, GraphiteBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Watchlist",
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispText,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "3 assets ›",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted,
                    )
                }

                WATCHLIST_SYMBOLS.forEachIndexed { idx, sym ->
                    val ticker = telemetry.tickers.firstOrNull { it.symbol == sym }
                    val isSelected = sym == telemetry.activeSymbol
                    val price = ticker?.lastPrice ?: when (sym) {
                        "BTC/USD" -> spotPrice
                        "ETH/USD" -> 3420.0
                        else -> 218.0
                    }
                    val changePct = ticker?.change24hPct ?: if (idx == 1) -0.84 else 1.42
                    val badgeColor = when (sym) {
                        "BTC/USD" -> Color(0xFFF7931A)
                        "ETH/USD" -> Color(0xFF9AA3B2)
                        else -> Color(0xFF14F195)
                    }
                    val badgeGlyph = when (sym) {
                        "BTC/USD" -> "₿"
                        "ETH/USD" -> "Ξ"
                        else -> "◎"
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) GraphiteElevated else Color.Transparent)
                            .clickable { onSwitchSymbol(sym) }
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .testTag("watchlist_${sym.replace("/", "_")}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor.copy(alpha = 0.2f))
                                    .border(1.dp, badgeColor.copy(alpha = 0.7f), CircleShape),
                            ) {
                                Text(
                                    text = badgeGlyph,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = badgeColor,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Column {
                                Text(
                                    text = sym.replace("/", " / "),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isSelected) ElectricLime else CrispText,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "$${String.format(Locale.US, "%,.2f", price)} (${String.format(Locale.US, "%+.2f%%", changePct)})",
                                    style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                                    color = if (changePct >= 0.0) EmeraldProfit else RoseRisk,
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MiniSparklineCanvas(isPositive = changePct >= 0.0, seed = idx + 1)
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = SlateMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    if (idx < WATCHLIST_SYMBOLS.lastIndex) {
                        HorizontalDivider(color = GraphiteBorder.copy(alpha = 0.45f))
                    }
                }
            }
        }

        // L2 Order Book & Microstructure Telemetry
        item {
            DeskSectionCard(
                title = "L2 Order Book & Microstructure",
                subtitle = "${telemetry.book?.venue ?: "Kraken"} • Depth-aware execution simulation",
                trailing = {
                    StatusPill(
                        label = if (isLive) "LIVE L2" else "OFFLINE",
                        textColor = if (isLive) EmeraldProfit else AmberPaper,
                        containerColor = if (isLive) EmeraldDim else AmberDim,
                    )
                },
            ) {
                telemetry.microIntel?.let { intel ->
                    MicrostructureTelemetryStrip(intel = intel)
                }
                telemetry.book?.let { book ->
                    OrderBookLadder(book = book)
                }
            }
        }

        // VULTURE Order Preference & MIDAS Cost Economics
        item {
            DeskSectionCard(
                title = "VULTURE & MIDAS Execution Economics",
                subtitle = "Fee tier: ${telemetry.connector.selectedFeeTier.label}",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { onToggleOrderPref(true) },
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (telemetry.preferMakerLimit) ElectricLime else GraphiteBorder,
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (telemetry.preferMakerLimit) ElectricLimeDim else GraphiteElevated,
                            contentColor = if (telemetry.preferMakerLimit) ElectricLime else PlatinumText,
                        ),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pref_maker_button"),
                    ) {
                        Text("Post-Only Maker", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { onToggleOrderPref(false) },
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (!telemetry.preferMakerLimit) ElectricLime else GraphiteBorder,
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (!telemetry.preferMakerLimit) ElectricLimeDim else GraphiteElevated,
                            contentColor = if (!telemetry.preferMakerLimit) ElectricLime else PlatinumText,
                        ),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("pref_taker_button"),
                    ) {
                        Text("Capped Taker", style = MaterialTheme.typography.labelMedium)
                    }
                }

                telemetry.lastReport?.midas?.let { midas ->
                    MidasWaterfallView(midas = midas)
                } ?: Text(
                    text = "Run an evaluation cycle to inspect full MIDAS commissions, spread, L2 depth slippage, and NET edge breakdown.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateMuted,
                )

                OutlinedButton(
                    onClick = { onRunCycle(false) },
                    enabled = !telemetry.isRunningCycle,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ElectricLime.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricLime),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("markets_eval_button"),
                ) {
                    Text("Scan ${telemetry.activeSymbol} Order Flow", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Open Positions on Markets screen (quick close)
        if (telemetry.openPositions.isNotEmpty()) {
            item {
                DeskSectionCard(
                    title = "Active Paper Positions (${telemetry.openPositions.size})",
                    subtitle = "Protected by deterministic stops & Chandelier ratchets",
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
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${pos.symbol} • ${String.format(Locale.US, "%.5f", pos.qty)}",
                                        style = MaterialTheme.typography.titleSmall.merge(MonoStyle),
                                        color = CrispText,
                                    )
                                    Text(
                                        text = "Entry $${String.format(Locale.US, "%,.2f", pos.entryPrice)} • SL $${String.format(Locale.US, "%,.2f", pos.stopLossPrice)}",
                                        style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                                        color = SlateMuted,
                                    )
                                    Text(
                                        text = "Unrealized ${String.format(Locale.US, "%+.2f", uPnl)} USD",
                                        style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                                        color = if (uPnl >= 0.0) EmeraldProfit else RoseRisk,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = { onClosePosition(pos) },
                                    shape = RoundedCornerShape(8.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, RoseRisk.copy(alpha = 0.7f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = RoseDim,
                                        contentColor = RoseRisk,
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("close_pos_${pos.positionId}"),
                                ) {
                                    Text("Close", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

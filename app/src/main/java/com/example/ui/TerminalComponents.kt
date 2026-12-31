package com.example.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.CandleBar
import com.example.core.LedgerProfile
import com.example.core.MambaOverlay
import com.example.core.MarketMicrostructure
import com.example.core.MicrostructureIntel
import com.example.core.MidasAssessment
import com.example.core.SystemStatus
import com.example.ui.theme.AmberDim
import com.example.ui.theme.AmberPaper
import com.example.ui.theme.CrispText
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.ElectricLimeDim
import com.example.ui.theme.ElectricLimeGlow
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
import com.example.ui.theme.SlateSubtle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@Composable
fun DeskSectionCard(
    title: String,
    subtitle: String? = null,
    sovereignAccent: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val borderBrush = if (sovereignAccent) {
        Brush.linearGradient(
            listOf(ElectricLime.copy(alpha = 0.45f), GraphiteBorder, GraphiteBorder)
        )
    } else {
        Brush.linearGradient(listOf(GraphiteBorder, GraphiteBorder))
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = GraphiteSurface),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, borderBrush, RoundedCornerShape(18.dp)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (sovereignAccent) ElectricLime else CrispText,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateMuted,
                        )
                    }
                }
                if (trailing != null) {
                    Spacer(Modifier.width(8.dp))
                    trailing()
                }
            }
            content()
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    textColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(50),
        modifier = modifier.border(1.dp, textColor.copy(alpha = 0.45f), RoundedCornerShape(50)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun ElectricLimePrimaryButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isDangerOutline: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isDangerOutline) RoseDim else ElectricLime,
            contentColor = if (isDangerOutline) RoseRisk else ObsidianBg,
            disabledContainerColor = GraphiteCard,
            disabledContentColor = SlateMuted,
        ),
        shape = RoundedCornerShape(50),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .then(
                if (isDangerOutline) Modifier.border(1.dp, RoseRisk.copy(alpha = 0.55f), RoundedCornerShape(50))
                else Modifier
            )
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun OmegaCommandHeader(
    activeLedgerProfile: LedgerProfile,
    isLiveFeed: Boolean,
    executionMode: String,
    systemStatus: SystemStatus,
    nyDigitalClock: String,
    utcDigitalClock: String,
    voiceAlertsEnabled: Boolean,
    isSyncing: Boolean,
    onToggleLedgerProfile: () -> Unit,
    onToggleVoiceAlerts: () -> Unit,
    onRefreshFeed: () -> Unit,
    onEmergencyKill: () -> Unit,
) {
    val pulseTransition = rememberInfiniteTransition(label = "omega_header_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )

    val modePillLabel = when (executionMode) {
        "SHADOW" -> "SHADOW"
        else -> "PAPER"
    }

    Surface(
        color = ObsidianBg,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    systemStatus == SystemStatus.KILLED || systemStatus == SystemStatus.LOSS_HALT -> RoseRisk
                                    isLiveFeed -> ElectricLime.copy(alpha = pulseAlpha)
                                    else -> AmberPaper
                                }
                            )
                    )
                    Column {
                        Text(
                            text = "ΩMEGA",
                            style = MaterialTheme.typography.titleMedium,
                            color = CrispText,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                            lineHeight = 16.sp,
                        )
                        Text(
                            text = "PRIME Δ",
                            style = MaterialTheme.typography.labelMedium,
                            color = PlatinumText,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.8.sp,
                            lineHeight = 14.sp,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .background(if (activeLedgerProfile == LedgerProfile.MAIN_2000) ElectricLimeDim else GraphiteCard)
                            .border(
                                1.dp,
                                if (activeLedgerProfile == LedgerProfile.MAIN_2000) ElectricLime.copy(alpha = 0.65f) else PlatinumText.copy(alpha = 0.4f),
                                RoundedCornerShape(50),
                            )
                            .clickable(onClick = onToggleLedgerProfile)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("header_ledger_toggle"),
                    ) {
                        Text(
                            text = "$modePillLabel ${if (activeLedgerProfile == LedgerProfile.MAIN_2000) "$2K" else "$250"}",
                            style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                            color = if (activeLedgerProfile == LedgerProfile.MAIN_2000) ElectricLime else PlatinumText,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    IconButton(
                        onClick = onToggleVoiceAlerts,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("voice_alert_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (voiceAlertsEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = stringResource(R.string.cd_voice_alerts),
                            tint = if (voiceAlertsEnabled) ElectricLime else SlateMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = onRefreshFeed,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("refresh_market_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh_market),
                            tint = if (isSyncing) ElectricLime else PlatinumText,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = onEmergencyKill,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("emergency_kill_button"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (systemStatus == SystemStatus.KILLED) RoseRisk else RoseDim)
                                .border(1.dp, RoseRisk.copy(alpha = 0.7f), CircleShape),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Dangerous,
                                contentDescription = stringResource(R.string.cd_emergency_kill),
                                tint = if (systemStatus == SystemStatus.KILLED) Color.White else RoseRisk,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Tabular Digital Clock Strip (NY ET + UTC + Feed state)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GraphiteSurface, RoundedCornerShape(10.dp))
                    .border(1.dp, GraphiteBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = nyDigitalClock,
                    style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                    color = ElectricLime,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = if (isLiveFeed) "LIVE • $utcDigitalClock" else "STALE • $utcDigitalClock",
                    style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                    color = if (isLiveFeed) PlatinumText else AmberPaper,
                )
            }
        }
    }
}

@Composable
fun MiniSparklineCanvas(
    isPositive: Boolean,
    seed: Int,
    modifier: Modifier = Modifier,
) {
    val lineColor = if (isPositive) EmeraldProfit else RoseRisk
    Canvas(modifier = modifier.width(56.dp).height(24.dp)) {
        val w = size.width
        val h = size.height
        val count = 12
        val pts = List(count) { i ->
            val t = i.toFloat() / (count - 1)
            val trend = if (isPositive) t * 0.55f else (1f - t) * 0.55f
            val wave = ((sin((i + seed * 1.7) * 1.15) + 1.0) * 0.22).toFloat()
            (trend + wave).coerceIn(0.1f, 0.9f)
        }
        val path = Path()
        pts.forEachIndexed { idx, norm ->
            val x = (idx.toFloat() / (count - 1)) * w
            val y = h - norm * h
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.4f, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun AllocationDonutChart(
    allocatedFraction: Float,
    modifier: Modifier = Modifier,
) {
    val clampedAlloc = allocatedFraction.coerceIn(0.02f, 0.98f)
    val allocSweep = clampedAlloc * 360f
    val cashSweep = 360f - allocSweep

    Box(
        modifier = modifier.size(136.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
            val strokePx = 18.dp.toPx()
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)

            // Cash arc (graphite/platinum)
            drawArc(
                color = Color(0xFF4A4E57),
                startAngle = -90f + allocSweep,
                sweepAngle = cashSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Butt),
            )
            // Allocated arc (electric lime #D7FF00)
            drawArc(
                color = ElectricLime,
                startAngle = -90f,
                sweepAngle = allocSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Butt),
            )
        }
        Text(
            text = "Allocation",
            style = MaterialTheme.typography.labelMedium,
            color = CrispText,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun MicrostructureTelemetryStrip(
    intel: MicrostructureIntel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(GraphiteElevated, RoundedCornerShape(12.dp))
            .border(1.dp, GraphiteBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TelemetryStat("L2 OBI", String.format(Locale.US, "%+.2f", intel.orderBookImbalance), if (intel.orderBookImbalance >= 0) EmeraldProfit else RoseRisk)
            TelemetryStat("MICROPRICE", "$${String.format(Locale.US, "%,.2f", intel.microprice)}", ElectricLime)
            TelemetryStat("VWAP", "$${String.format(Locale.US, "%,.2f", intel.vwap)}", PlatinumText)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TelemetryStat("SPREAD", "${String.format(Locale.US, "%.2f", intel.spreadBps)} bps", CrispText)
            TelemetryStat("VOLATILITY", "${String.format(Locale.US, "%.1f", intel.realizedVolBps)} bps", AmberPaper)
            TelemetryStat("DRIFT PSI", String.format(Locale.US, "%.3f", intel.driftPsi), if (intel.driftPsi < 0.20) EmeraldProfit else RoseRisk)
        }
    }
}

@Composable
private fun TelemetryStat(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.merge(MonoStyle),
            color = color,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun EquityCurveCanvas(
    points: List<Double>,
    baselineUsd: Double = 2000.0,
    modifier: Modifier = Modifier,
) {
    val safePoints = if (points.size < 2) listOf(baselineUsd, points.firstOrNull() ?: baselineUsd) else points
    val minVal = safePoints.minOrNull() ?: (baselineUsd * 0.99)
    val maxVal = safePoints.maxOrNull() ?: (baselineUsd * 1.01)
    val span = max(1.0, maxVal - minVal)
    val isGain = safePoints.last() >= safePoints.first()
    val strokeColor = if (isGain) ElectricLime else RoseRisk

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(110.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(GraphiteElevated)
            .border(1.dp, GraphiteBorder, RoundedCornerShape(12.dp))
            .padding(8.dp)
    ) {
        val w = size.width
        val h = size.height
        val linePath = Path()
        val fillPath = Path()

        val baseY = h - (((baselineUsd - minVal) / span).toFloat().coerceIn(0.05f, 0.95f) * h * 0.84f + h * 0.08f)
        drawLine(
            color = PlatinumText.copy(alpha = 0.25f),
            start = Offset(0f, baseY),
            end = Offset(w, baseY),
            strokeWidth = 1.5f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
        )

        safePoints.forEachIndexed { idx, value ->
            val x = (idx.toFloat() / (safePoints.size - 1).coerceAtLeast(1)) * w
            val y = h - (((value - minVal) / span).toFloat() * h * 0.84f + h * 0.08f)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(strokeColor.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = strokeColor,
            style = Stroke(width = 3.2f, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun CandlestickMambaChart(
    candles: List<CandleBar>,
    overlay: MambaOverlay?,
    vwapPrice: Double? = null,
    modifier: Modifier = Modifier,
) {
    val visible = candles.takeLast(32)
    if (visible.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(220.dp)
                .background(GraphiteSurface, RoundedCornerShape(14.dp))
                .border(1.dp, GraphiteBorder, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text("Awaiting live Kraken market bars...", color = SlateMuted)
        }
        return
    }

    val rawHigh = visible.maxOf { it.high }
    val rawLow = visible.minOf { it.low }
    val high = max(rawHigh, overlay?.takeProfitPrice ?: rawHigh)
    val low = min(rawLow, overlay?.stopLossPrice ?: rawLow)
    val range = max(0.01, high - low)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(224.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(ObsidianBg)
                .border(1.dp, GraphiteBorder.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                val w = size.width
                val h = size.height
                fun mapY(price: Double): Float = h - (((price - low) / range).toFloat() * h)

                // Subtle grid lines matching reference
                for (i in 1..4) {
                    val gy = (h / 5f) * i
                    drawLine(
                        color = GraphiteBorder.copy(alpha = 0.35f),
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 1f,
                    )
                }
                for (i in 1..4) {
                    val gx = (w / 5f) * i
                    drawLine(
                        color = GraphiteBorder.copy(alpha = 0.22f),
                        start = Offset(gx, 0f),
                        end = Offset(gx, h),
                        strokeWidth = 1f,
                    )
                }

                vwapPrice?.let { vwap ->
                    if (vwap in low..high) {
                        drawLine(
                            color = ElectricLime.copy(alpha = 0.65f),
                            start = Offset(0f, mapY(vwap)),
                            end = Offset(w, mapY(vwap)),
                            strokeWidth = 1.8f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
                        )
                    }
                }

                overlay?.let { m ->
                    val topFvg = mapY(m.fvgHigh)
                    val botFvg = mapY(m.fvgLow)
                    drawRect(
                        color = ElectricLime.copy(alpha = 0.14f),
                        topLeft = Offset(0f, min(topFvg, botFvg)),
                        size = Size(w, max(4f, abs(botFvg - topFvg))),
                    )
                    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    drawLine(color = RoseRisk, start = Offset(0f, mapY(m.stopLossPrice)), end = Offset(w, mapY(m.stopLossPrice)), strokeWidth = 1.6f, pathEffect = dash)
                    drawLine(color = EmeraldProfit, start = Offset(0f, mapY(m.takeProfitPrice)), end = Offset(w, mapY(m.takeProfitPrice)), strokeWidth = 1.6f, pathEffect = dash)
                }

                val step = w / visible.size.toFloat()
                val bodyW = (step * 0.60f).coerceIn(3f, 14f)

                visible.forEachIndexed { index, bar ->
                    val cx = index * step + step * 0.5f
                    val yHigh = mapY(bar.high)
                    val yLow = mapY(bar.low)
                    val yOpen = mapY(bar.open)
                    val yClose = mapY(bar.close)
                    val bullish = bar.close >= bar.open
                    val color = if (bullish) EmeraldProfit else RoseRisk

                    drawLine(
                        color = color,
                        start = Offset(cx, yHigh),
                        end = Offset(cx, yLow),
                        strokeWidth = 1.8f,
                    )
                    val top = min(yOpen, yClose)
                    val height = max(2.5f, abs(yClose - yOpen))
                    drawRect(
                        color = color,
                        topLeft = Offset(cx - bodyW / 2f, top),
                        size = Size(bodyW, height),
                    )
                }

                val lastY = mapY(visible.last().close)
                drawLine(
                    color = ElectricLimeGlow.copy(alpha = 0.55f),
                    start = Offset(0f, lastY),
                    end = Offset(w, lastY),
                    strokeWidth = 1.2f,
                )
            }

            // Right-side tabular price axis matching Screen 2 of reference
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(start = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                val steps = 4
                for (i in 0..steps) {
                    val p = high - (range * (i.toDouble() / steps))
                    Text(
                        text = if (p >= 1000.0) String.format(Locale.US, "%,.0f", p) else String.format(Locale.US, "%.2f", p),
                        style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                        color = SlateSubtle,
                        fontSize = 10.sp,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${visible.first().timeLabel} ET",
                style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                color = SlateMuted,
            )
            Text(
                text = "VWAP Lime • Last ${visible.last().timeLabel} ET",
                style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                color = PlatinumText,
            )
        }
    }
}

@Composable
fun OrderBookLadder(book: MarketMicrostructure) {
    val asks = book.asks.take(5).reversed()
    val bids = book.bids.take(5)
    val maxDepth = max(
        asks.maxOfOrNull { it.size } ?: 1.0,
        bids.maxOfOrNull { it.size } ?: 1.0,
    ).coerceAtLeast(0.001)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("ASK PRICE", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
            Text("DEPTH (${book.symbol.substringBefore("/")})", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
        }
        asks.forEach { lvl ->
            val frac = (lvl.size / maxDepth).toFloat().coerceIn(0.05f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .background(GraphiteElevated, RoundedCornerShape(4.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(frac)
                        .fillMaxHeight()
                        .align(Alignment.CenterEnd)
                        .background(RoseRisk.copy(alpha = 0.24f), RoundedCornerShape(4.dp))
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "$${String.format(Locale.US, "%,.2f", lvl.price)}",
                        style = MaterialTheme.typography.labelMedium.merge(MonoStyle),
                        color = RoseRisk,
                    )
                    Text(
                        text = String.format(Locale.US, "%.4f", lvl.size),
                        style = MaterialTheme.typography.labelMedium.merge(MonoStyle),
                        color = CrispText,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "MID $${String.format(Locale.US, "%,.2f", book.mid)}",
                style = MaterialTheme.typography.labelMedium.merge(MonoStyle),
                color = ElectricLime,
            )
            Text(
                text = "SPREAD $${String.format(Locale.US, "%.2f", book.spread)} (${book.dataAgeMs}ms)",
                style = MaterialTheme.typography.labelSmall.merge(MonoStyle),
                color = SlateMuted,
            )
        }

        bids.forEach { lvl ->
            val frac = (lvl.size / maxDepth).toFloat().coerceIn(0.05f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .background(GraphiteElevated, RoundedCornerShape(4.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(frac)
                        .fillMaxHeight()
                        .align(Alignment.CenterEnd)
                        .background(EmeraldProfit.copy(alpha = 0.24f), RoundedCornerShape(4.dp))
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "$${String.format(Locale.US, "%,.2f", lvl.price)}",
                        style = MaterialTheme.typography.labelMedium.merge(MonoStyle),
                        color = EmeraldProfit,
                    )
                    Text(
                        text = String.format(Locale.US, "%.4f", lvl.size),
                        style = MaterialTheme.typography.labelMedium.merge(MonoStyle),
                        color = CrispText,
                    )
                }
            }
        }
    }
}

@Composable
fun MidasWaterfallView(midas: MidasAssessment) {
    val rows = listOf(
        Triple("Gross Expected Alpha", midas.grossAlphaUsd, EmeraldProfit),
        Triple("Kraken Commissions", -midas.commissionsUsd, RoseRisk),
        Triple("Spread Crossing", -midas.spreadCostUsd, RoseRisk),
        Triple("L2 Depth Slippage", -midas.slippageUsd, RoseRisk),
        Triple("Market Impact", -midas.marketImpactUsd, RoseRisk),
        Triple("Latency Signal Decay", -midas.latencyDecayUsd, AmberPaper),
        Triple("Missed-Fill / Adverse", -(midas.missedFillCostUsd + midas.adverseSelectionUsd), AmberPaper),
        Triple("Uncertainty Penalty", -midas.uncertaintyPenaltyUsd, AmberPaper),
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { (label, value, color) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                Text(
                    text = String.format(Locale.US, "%+.3f USD", value),
                    style = MaterialTheme.typography.bodySmall.merge(MonoStyle),
                    color = color,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(GraphiteBorder)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(16.dp))
                Text(
                    text = if (midas.admitted) "MIDAS NET EDGE (ADMITTED)" else "MIDAS NET EDGE (REJECTED)",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (midas.admitted) EmeraldProfit else RoseRisk,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = String.format(Locale.US, "%+.3f USD", midas.netEdgeUsd),
                style = MaterialTheme.typography.titleSmall.merge(MonoStyle),
                color = if (midas.admitted) EmeraldProfit else RoseRisk,
            )
        }
    }
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.DeskRiskState
import com.example.core.OperationalTeamAgent
import com.example.core.SystemStatus
import com.example.engine.ReleaseVerificationEngine
import com.example.ui.DeskSectionCard
import com.example.ui.DeskTelemetryState
import com.example.ui.ElectricLimePrimaryButton
import com.example.ui.StatusPill
import com.example.ui.theme.AmberDim
import com.example.ui.theme.AmberPaper
import com.example.ui.theme.CrispText
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.ElectricLimeDim
import com.example.ui.theme.ElectricLimeGlow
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CoreAgentsScreen(
    risk: DeskRiskState,
    telemetry: DeskTelemetryState,
    onToggleAutomation: () -> Unit,
) {
    var showAgentsSubScreen by rememberSaveable { mutableStateOf(false) }

    if (showAgentsSubScreen) {
        BackHandler { showAgentsSubScreen = false }
        AgentsTeamSubScreen(
            risk = risk,
            telemetry = telemetry,
            onBack = { showAgentsSubScreen = false },
        )
    } else {
        AiCoreMainView(
            risk = risk,
            telemetry = telemetry,
            onOpenAgents = { showAgentsSubScreen = true },
            onToggleAutomation = onToggleAutomation,
        )
    }
}

@Composable
private fun AiCoreMainView(
    risk: DeskRiskState,
    telemetry: DeskTelemetryState,
    onOpenAgents: () -> Unit,
    onToggleAutomation: () -> Unit,
) {
    val status = risk.statusEnum()
    val isRunning = status == SystemStatus.RUNNING
    val isLiveFeed = telemetry.book?.isLiveVenueFeed == true || telemetry.wsConnected
    val gatesOk = telemetry.aegis22Audit?.all22Passed ?: true

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("core_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Screen 3 Hero: Liquid-Chrome Animated Intelligence Sphere + Electric Lime Orbital Ring
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiquidChromeCoreSphere(
                    isRunning = isRunning,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "AI CORE",
                        style = MaterialTheme.typography.headlineLarge,
                        color = CrispText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 34.sp,
                        letterSpacing = 1.2.sp,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(
                                    when (status) {
                                        SystemStatus.RUNNING -> ElectricLime
                                        SystemStatus.PAUSED -> Color.Transparent
                                        else -> RoseRisk
                                    }
                                )
                                .border(
                                    width = 2.dp,
                                    color = when (status) {
                                        SystemStatus.RUNNING, SystemStatus.PAUSED -> ElectricLime
                                        else -> RoseRisk
                                    },
                                    shape = CircleShape,
                                )
                        )
                        Text(
                            text = when (status) {
                                SystemStatus.RUNNING -> "Active (${risk.executionMode})"
                                SystemStatus.PAUSED -> "Standby"
                                else -> status.name
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = PlatinumText,
                        )
                    }
                }
            }
        }

        // Review Agents Row Button -> Opens Screen 4 Agents Team view
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(GraphiteSurface)
                    .border(1.dp, GraphiteBorder, RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenAgents)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("review_agents_button"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Layers,
                        contentDescription = null,
                        tint = PlatinumText,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Review agents",
                        style = MaterialTheme.typography.titleSmall,
                        color = CrispText,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open Agents Team",
                    tint = PlatinumText,
                )
            }
        }

        // Screen 3 4-Row Readiness Checklist
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GraphiteSurface, RoundedCornerShape(16.dp))
                    .border(1.dp, GraphiteBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CoreReadinessRow(
                    label = "System readiness",
                    statusText = if (status == SystemStatus.KILLED || status == SystemStatus.LOSS_HALT) "Halted" else "Ready",
                    ready = status != SystemStatus.KILLED && status != SystemStatus.LOSS_HALT,
                )
                CoreReadinessRow(
                    label = "Agents configured",
                    statusText = "Ready",
                    ready = true,
                )
                CoreReadinessRow(
                    label = "Market connection",
                    statusText = if (isLiveFeed) "Ready" else "Stale",
                    ready = isLiveFeed,
                )
                CoreReadinessRow(
                    label = "Execution (${risk.executionMode.lowercase()})",
                    statusText = if (gatesOk) "Ready" else "Gate block",
                    ready = gatesOk,
                )
            }
        }

        // Bottom Electric Lime Start / Pause Button
        item {
            ElectricLimePrimaryButton(
                label = if (isRunning) "Pause" else "Start",
                icon = if (isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                onClick = onToggleAutomation,
                testTag = "core_start_button",
            )
        }
    }
}

@Composable
private fun CoreReadinessRow(
    label: String,
    statusText: String,
    ready: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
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
            Icon(
                imageVector = if (ready) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (ready) ElectricLime else AmberPaper,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (ready) CrispText else AmberPaper,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun LiquidChromeCoreSphere(
    isRunning: Boolean,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "liquid_chrome_sphere")
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isRunning) 4200 else 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbit_angle",
    )
    val glowPulse by infinite.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow_pulse",
    )

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = size.minDimension * 0.36f

        // Ambient Electric Lime aura behind the liquid chrome sphere
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    ElectricLime.copy(alpha = 0.24f * glowPulse),
                    ElectricLime.copy(alpha = 0.06f),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = radius * 1.85f,
            ),
            radius = radius * 1.85f,
            center = Offset(cx, cy),
        )

        // Back orbital arc behind sphere
        rotate(degrees = -22f, pivot = Offset(cx, cy)) {
            drawOval(
                color = ElectricLime.copy(alpha = 0.35f),
                topLeft = Offset(cx - radius * 1.48f, cy - radius * 0.34f),
                size = Size(radius * 2.96f, radius * 0.68f),
                style = Stroke(width = 3.5f),
            )
        }

        // Core liquid chrome metallic sphere base
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFEDF1F7),
                    Color(0xFF6B7280),
                    Color(0xFF1A1D22),
                    Color(0xFF07080A),
                ),
                center = Offset(cx - radius * 0.32f, cy - radius * 0.32f),
                radius = radius * 1.32f,
            ),
            radius = radius,
            center = Offset(cx, cy),
        )

        // Swirling chrome fluid ribbons inside sphere
        rotate(degrees = orbitAngle * 0.25f, pivot = Offset(cx, cy)) {
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(
                        Color.Transparent,
                        Color(0xFFE5EAF2).copy(alpha = 0.85f),
                        Color(0xFF121417),
                        Color(0xFFC6CDD7).copy(alpha = 0.7f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                ),
                startAngle = 15f,
                sweepAngle = 210f,
                useCenter = false,
                topLeft = Offset(cx - radius * 0.78f, cy - radius * 0.64f),
                size = Size(radius * 1.56f, radius * 1.28f),
                style = Stroke(width = radius * 0.22f, cap = StrokeCap.Round),
            )
            drawArc(
                brush = Brush.linearGradient(
                    listOf(Color(0xFFF7F9FC), Color(0xFF2B303A), Color(0xFFDDE3EC))
                ),
                startAngle = 190f,
                sweepAngle = 145f,
                useCenter = false,
                topLeft = Offset(cx - radius * 0.56f, cy - radius * 0.52f),
                size = Size(radius * 1.12f, radius * 1.04f),
                style = Stroke(width = radius * 0.14f, cap = StrokeCap.Round),
            )
        }

        // Specular rim reflection
        drawCircle(
            brush = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.65f), Color.Transparent, ElectricLime.copy(alpha = 0.38f)),
                start = Offset(cx - radius, cy - radius),
                end = Offset(cx + radius, cy + radius),
            ),
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = 2.5f),
        )

        // Glowing Electric Lime foreground orbital ring + orbiting pulse node
        rotate(degrees = -22f, pivot = Offset(cx, cy)) {
            val rx = radius * 1.48f
            val ry = radius * 0.34f
            drawArc(
                brush = Brush.horizontalGradient(
                    listOf(ElectricLime.copy(alpha = 0.3f), ElectricLimeGlow, ElectricLime)
                ),
                startAngle = -15f,
                sweepAngle = 210f,
                useCenter = false,
                topLeft = Offset(cx - rx, cy - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = 6.5f, cap = StrokeCap.Round),
            )
            val rad = (orbitAngle.toDouble() * PI / 180.0)
            val nodeX = cx + (cos(rad) * rx).toFloat()
            val nodeY = cy + (sin(rad) * ry).toFloat()
            drawCircle(
                color = ElectricLime.copy(alpha = 0.35f),
                radius = 16f,
                center = Offset(nodeX, nodeY),
            )
            drawCircle(
                color = ElectricLimeGlow,
                radius = 6.5f,
                center = Offset(nodeX, nodeY),
            )
        }
    }
}

@Composable
private fun AgentsTeamSubScreen(
    risk: DeskRiskState,
    telemetry: DeskTelemetryState,
    onBack: () -> Unit,
) {
    val isRunning = risk.statusEnum() == SystemStatus.RUNNING
    val teamAgents = ReleaseVerificationEngine.operationalTeamAgents(isRunning)
    val authorities = ReleaseVerificationEngine.sixAuthoritiesAndSupportingServices()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .testTag("agents_subscreen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Screen 4 Header: Agents / Manage your team + Back button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp).testTag("agents_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to AI Core",
                        tint = CrispText,
                    )
                }
                Column {
                    Text(
                        text = "Agents",
                        style = MaterialTheme.typography.headlineMedium,
                        color = CrispText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp,
                    )
                    Text(
                        text = "Manage your team • ${telemetry.activeLedgerProfile.shortLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted,
                    )
                }
            }
        }

        // Screen 4: 3 Operational Team Cards (Alpha Flow 40%, Macro Atlas 40%, Sentinel Δ 20%)
        items(teamAgents, key = { it.id }) { agent ->
            OperationalAgentCard(
                agent = agent,
                totalCapitalUsd = risk.equityUsd,
            )
        }

        // Executive Report Section 03: 6-Authority Governance + Supporting Services
        item {
            DeskSectionCard(
                title = "6-Authority Governance & Supporting Services",
                subtitle = "LLMs observe only • Never size orders, sign tickets, or bypass AEGIS",
                sovereignAccent = true,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    authorities.forEach { auth ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(GraphiteElevated, RoundedCornerShape(10.dp))
                                .border(1.dp, GraphiteBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${auth.code} • ${auth.roleTitle}",
                                    style = MaterialTheme.typography.labelLarge.merge(MonoStyle),
                                    color = if (auth.isSupportingModule) PlatinumText else ElectricLime,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = auth.responsibility,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateMuted,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            StatusPill(
                                label = if (auth.isSupportingModule) "SUPPORT" else "AUTHORITY",
                                textColor = if (auth.isSupportingModule) PlatinumText else ElectricLime,
                                containerColor = if (auth.isSupportingModule) GraphiteCard else ElectricLimeDim,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OperationalAgentCard(
    agent: OperationalTeamAgent,
    totalCapitalUsd: Double,
) {
    val allocUsd = totalCapitalUsd * (agent.allocationPct / 100.0)
    val (pillColor, pillBg) = when (agent.status) {
        "Active" -> ElectricLime to ElectricLimeDim
        "Research" -> EmeraldProfit to EmeraldDim
        "Paused" -> RoseRisk to RoseDim
        else -> PlatinumText to GraphiteCard
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(GraphiteSurface, RoundedCornerShape(18.dp))
            .border(1.dp, GraphiteBorder, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Custom Geometric Agent Icon matching Screen 4 PNG (Triangle / Cube / Concentric Rings)
        AgentGeometricIcon(
            agentId = agent.id,
            modifier = Modifier.size(46.dp),
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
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
                            .width(2.dp)
                            .height(18.dp)
                            .background(ElectricLime)
                    )
                    Text(
                        text = agent.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispText,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                StatusPill(label = agent.status, textColor = pillColor, containerColor = pillBg)
            }

            AgentMetaLine("Strategy", agent.strategy)
            AgentMetaLine(
                "Capital",
                "$${String.format(Locale.US, "%,.2f", allocUsd)} (${agent.allocationPct}%)",
                mono = true,
            )
            AgentMetaLine("Permission", "${agent.permission} • ${agent.authorityCode}")
        }
    }
}

@Composable
private fun AgentMetaLine(label: String, value: String, mono: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = SlateMuted,
            modifier = Modifier.width(78.dp),
        )
        Text(
            text = value,
            style = if (mono) MaterialTheme.typography.bodySmall.merge(MonoStyle) else MaterialTheme.typography.bodySmall,
            color = CrispText,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun AgentGeometricIcon(
    agentId: String,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 2.6f, cap = StrokeCap.Round)
        when (agentId) {
            "alpha_flow" -> {
                val path = Path().apply {
                    moveTo(w * 0.5f, h * 0.14f)
                    lineTo(w * 0.88f, h * 0.84f)
                    lineTo(w * 0.12f, h * 0.84f)
                    close()
                }
                drawPath(path, color = PlatinumText, style = stroke)
            }
            "macro_atlas" -> {
                val cx = w / 2f
                val cy = h / 2f
                val r = w * 0.38f
                val hex = Path().apply {
                    for (i in 0..5) {
                        val a = (60 * i - 90) * PI / 180.0
                        val px = cx + (r * cos(a)).toFloat()
                        val py = cy + (r * sin(a)).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(hex, color = PlatinumText, style = stroke)
                drawLine(PlatinumText, Offset(cx, cy), Offset(cx, cy + r), strokeWidth = 2.2f)
                drawLine(PlatinumText, Offset(cx, cy), Offset(cx - r * 0.86f, cy - r * 0.5f), strokeWidth = 2.2f)
                drawLine(PlatinumText, Offset(cx, cy), Offset(cx + r * 0.86f, cy - r * 0.5f), strokeWidth = 2.2f)
            }
            else -> {
                val center = Offset(w / 2f, h / 2f)
                drawCircle(PlatinumText, radius = w * 0.40f, center = center, style = stroke)
                drawCircle(PlatinumText, radius = w * 0.25f, center = center, style = stroke)
                drawCircle(ElectricLime, radius = w * 0.10f, center = center, style = stroke)
            }
        }
    }
}

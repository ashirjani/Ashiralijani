package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.HudBgDeep
import com.example.ui.theme.HudBgMid
import com.example.ui.theme.HudBlueCore
import com.example.ui.theme.HudCyan
import com.example.ui.theme.HudCyanBright
import com.example.ui.theme.HudCyanMid
import com.example.ui.theme.HudPanelBgSolid
import com.example.ui.theme.HudPanelSurface
import com.example.ui.theme.HudTextMain
import com.example.ui.theme.HudTextSub
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun chamferedShape(cornerDp: Float = 12f): GenericShape = GenericShape { size, _ ->
    val c = (cornerDp * 2.4f).coerceAtMost(size.minDimension * 0.25f)
    moveTo(c, 0f)
    lineTo(size.width - c, 0f)
    lineTo(size.width, c)
    lineTo(size.width, size.height - c)
    lineTo(size.width - c, size.height)
    lineTo(c, size.height)
    lineTo(0f, size.height - c)
    lineTo(0f, c)
    close()
}

fun hexBannerShape(): GenericShape = GenericShape { size, _ ->
    val c = 36f.coerceAtMost(size.width * 0.12f)
    moveTo(c, 0f)
    lineTo(size.width - c, 0f)
    lineTo(size.width, size.height / 2f)
    lineTo(size.width - c, size.height)
    lineTo(c, size.height)
    lineTo(0f, size.height / 2f)
    close()
}

@Composable
fun HudAnimatedBackground(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "bg_anim")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bg_phase"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(HudBgMid, HudBgDeep),
                center = Offset(size.width * 0.5f, size.height * 0.35f),
                radius = size.maxDimension * 0.85f
            )
        )

        // Subtle tactical grid
        val step = 54.dp.toPx()
        val gridColor = HudCyan.copy(alpha = 0.055f)
        var x = 0f
        while (x < size.width) {
            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += step
        }

        // Drifting neural data particles
        for (i in 0 until 24) {
            val seed = i * 137.5f
            val px = ((seed * 3.1f + phase * 180f) % size.width)
            val py = ((seed * 1.9f + phase * 90f) % size.height)
            val alpha = 0.15f + 0.25f * sin((phase * 2f * PI + i).toFloat()).coerceIn(0f, 1f)
            drawCircle(
                color = HudCyan.copy(alpha = alpha),
                radius = (1.5f + (i % 3) * 1.1f).dp.toPx(),
                center = Offset(px, py)
            )
        }
    }
}

@Composable
fun HudChamferedCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    cornerSize: Float = 12f,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = chamferedShape(cornerSize)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        HudPanelSurface.copy(alpha = 0.86f),
                        HudPanelBgSolid.copy(alpha = 0.94f)
                    )
                )
            )
            .drawBehind {
                val c = (cornerSize * 2.4f).coerceAtMost(size.minDimension * 0.25f)
                val path = Path().apply {
                    moveTo(c, 0f)
                    lineTo(size.width - c, 0f)
                    lineTo(size.width, c)
                    lineTo(size.width, size.height - c)
                    lineTo(size.width - c, size.height)
                    lineTo(c, size.height)
                    lineTo(0f, size.height - c)
                    lineTo(0f, c)
                    close()
                }
                drawPath(path, color = HudCyan.copy(alpha = 0.55f), style = Stroke(width = 2.2f))
                // Top glowing accent bar
                drawLine(
                    color = HudCyanBright,
                    start = Offset(c + 12f, 2f),
                    end = Offset((c + 120f).coerceAtMost(size.width - c), 2f),
                    strokeWidth = 4f
                )
            }
            .padding(12.dp)
    ) {
        if (title != null) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = HudCyan
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(modifier = Modifier.fillMaxWidth(), content = content)
            }
        } else {
            content()
        }
    }
}

@Composable
fun HudAvatarStage(
    isActive: Boolean,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 200.dp
) {
    val infinite = rememberInfiniteTransition(label = "avatar_rings")
    val cwAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(28000, easing = LinearEasing)),
        label = "cw"
    )
    val ccwAngle by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing)),
        label = "ccw"
    )
    val floatOffset by infinite.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float"
    )

    Box(
        modifier = modifier.size(sizeDp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            // Outer glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        HudCyan.copy(alpha = if (isActive) 0.30f else 0.16f),
                        Color.Transparent
                    )
                ),
                radius = radius
            )
            // Outer segmented rotating ring
            rotate(cwAngle) {
                val r1 = radius * 0.94f
                for (i in 0 until 6) {
                    drawArc(
                        color = HudCyan.copy(alpha = 0.72f),
                        startAngle = i * 60f + 8f,
                        sweepAngle = 40f,
                        useCenter = false,
                        topLeft = Offset(center.x - r1, center.y - r1),
                        size = androidx.compose.ui.geometry.Size(r1 * 2, r1 * 2),
                        style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                    )
                }
            }
            // Inner counter-rotating ring
            rotate(ccwAngle) {
                val r2 = radius * 0.84f
                for (i in 0 until 4) {
                    drawArc(
                        color = HudCyanMid.copy(alpha = 0.55f),
                        startAngle = i * 90f + 12f,
                        sweepAngle = 62f,
                        useCenter = false,
                        topLeft = Offset(center.x - r2, center.y - r2),
                        size = androidx.compose.ui.geometry.Size(r2 * 2, r2 * 2),
                        style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                    )
                }
            }
        }

        Image(
            painter = painterResource(id = R.drawable.img_jani_avatar_1796729023766),
            contentDescription = stringResource(id = R.string.cd_avatar),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp * 0.74f)
                .offset(y = floatOffset.dp)
                .clip(CircleShape)
                .border(2.dp, HudCyan.copy(alpha = 0.85f), CircleShape)
        )
    }
}

@Composable
fun HudHexHeroBanner(
    activeProviderLabel: String,
    modifier: Modifier = Modifier
) {
    val shape = hexBannerShape()
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        HudPanelSurface.copy(alpha = 0.95f),
                        HudPanelBgSolid.copy(alpha = 0.98f)
                    )
                )
            )
            .drawBehind {
                val c = 36f.coerceAtMost(size.width * 0.12f)
                val path = Path().apply {
                    moveTo(c, 0f)
                    lineTo(size.width - c, 0f)
                    lineTo(size.width, size.height / 2f)
                    lineTo(size.width - c, size.height)
                    lineTo(c, size.height)
                    lineTo(0f, size.height / 2f)
                    close()
                }
                drawPath(path, color = HudCyan, style = Stroke(width = 3.5f))
            }
            .padding(horizontal = 24.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "JANI AI",
                style = MaterialTheme.typography.displayLarge,
                color = HudTextMain,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(id = R.string.app_subtitle),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = HudTextMain.copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )
            Text(
                text = "CORE: $activeProviderLabel",
                style = MaterialTheme.typography.labelMedium,
                color = HudCyan,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun HudVoiceVisualizerModule(
    isListening: Boolean,
    isProcessing: Boolean,
    onMicClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "voice_wave")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing)),
        label = "wave_phase"
    )
    val pingScale by infinite.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing)),
        label = "ping"
    )

    val boxShape = chamferedShape(16f)
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
                .clip(boxShape)
                .background(HudPanelBgSolid.copy(alpha = 0.9f))
                .border(1.5.dp, HudCyan.copy(alpha = 0.85f), boxShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                val barCount = 34
                val barWidth = (size.width / barCount) * 0.45f
                val step = size.width / barCount
                val centerY = size.height / 2f
                val ampScale = when {
                    isListening -> 0.85f
                    isProcessing -> 0.65f
                    else -> 0.25f
                }
                for (i in 0 until barCount) {
                    val distCenter = 1f - (kotlin.math.abs(i - barCount / 2f) / (barCount / 2f))
                    val wave = (0.3f + 0.7f * kotlin.math.abs(sin(wavePhase + i * 0.45f)))
                    val h = (size.height * 0.78f * distCenter * wave * ampScale).coerceAtLeast(6f)
                    val x = i * step + step * 0.25f
                    drawLine(
                        color = if (isListening) HudCyanBright else HudCyanMid.copy(alpha = 0.75f),
                        start = Offset(x + barWidth / 2f, centerY - h / 2f),
                        end = Offset(x + barWidth / 2f, centerY + h / 2f),
                        strokeWidth = barWidth,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Ping ring behind mic
            if (isListening || isProcessing) {
                Box(
                    modifier = Modifier
                        .size((54 * pingScale).dp)
                        .border(
                            width = 1.5.dp,
                            color = HudCyan.copy(alpha = (1.5f - pingScale).coerceIn(0f, 0.8f)),
                            shape = CircleShape
                        )
                )
            }

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(HudPanelSurface, HudBgDeep)
                        )
                    )
                    .border(2.dp, if (isListening) HudCyanBright else HudCyan, CircleShape)
                    .clickable(onClick = onMicClick)
                    .testTag("mic_voice_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = stringResource(id = R.string.cd_mic_button),
                    tint = if (isListening) HudCyanBright else HudCyan,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        val statusLabel = when {
            isListening -> "LISTENING... SPEAK NOW"
            isProcessing -> "NEURAL CORE PROCESSING..."
            else -> "TAP MIC FOR VOICE COMMAND"
        }

        Row(
            modifier = Modifier
                .clip(hexBannerShape())
                .background(HudPanelBgSolid.copy(alpha = 0.92f))
                .border(1.dp, HudCyan.copy(alpha = 0.75f), hexBannerShape())
                .clickable(onClick = onMicClick)
                .padding(horizontal = 22.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.GraphicEq,
                contentDescription = null,
                tint = HudCyan,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelMedium,
                color = HudTextMain
            )
        }
    }
}

@Composable
fun HudHolographicGlobe(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "globe")
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "globe_spin"
    )

    Canvas(modifier = modifier.size(120.dp)) {
        val r = size.minDimension * 0.44f
        // Equatorial glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(HudBlueCore.copy(alpha = 0.35f), Color.Transparent)
            ),
            radius = r * 1.15f
        )
        drawCircle(
            color = HudCyan.copy(alpha = 0.85f),
            radius = r,
            style = Stroke(width = 2.2f)
        )
        // Latitude ellipses
        for (lat in listOf(-0.6f, -0.3f, 0f, 0.3f, 0.6f)) {
            val yOff = lat * r
            val halfW = kotlin.math.sqrt((r * r - yOff * yOff).coerceAtLeast(0f))
            val ovalH = (halfW * 0.28f).coerceAtLeast(2f)
            drawOval(
                color = HudCyanMid.copy(alpha = 0.48f),
                topLeft = Offset(center.x - halfW, center.y + yOff - ovalH / 2f),
                size = androidx.compose.ui.geometry.Size(halfW * 2f, ovalH),
                style = Stroke(width = 1.4f)
            )
        }
        // Rotating meridians
        for (m in 0 until 4) {
            val angle = spin + m * (PI / 4f).toFloat()
            val rx = kotlin.math.abs(cos(angle)) * r
            drawOval(
                color = HudCyan.copy(alpha = 0.55f),
                topLeft = Offset(center.x - rx, center.y - r),
                size = androidx.compose.ui.geometry.Size((rx * 2f).coerceAtLeast(2f), r * 2f),
                style = Stroke(width = 1.5f)
            )
        }
        // Orbiting telemetry node
        val nx = center.x + cos(spin) * r * 1.08f
        val ny = center.y + sin(spin) * r * 0.35f
        drawCircle(color = HudCyanBright, radius = 4.dp.toPx(), center = Offset(nx, ny))
    }
}

@Composable
fun HudSparklineGraph(
    values: List<Float>,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .background(HudBgDeep.copy(alpha = 0.7f))
            .border(1.dp, HudCyan.copy(alpha = 0.25f))
            .padding(4.dp)
    ) {
        if (values.size < 2) return@Canvas
        val path = Path()
        val fillPath = Path()
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val y = size.height - (v.coerceIn(0.05f, 1f) * size.height)
            if (idx == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            if (idx == values.lastIndex) {
                fillPath.lineTo(x, size.height)
                fillPath.close()
            }
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(HudCyan.copy(alpha = 0.35f), Color.Transparent)
            )
        )
        drawPath(path = path, color = HudCyanBright, style = Stroke(width = 2.4f, cap = StrokeCap.Round))
    }
}

@Composable
fun HudHazardStripes(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.width(46.dp).height(14.dp)) {
        val stripeW = 6.dp.toPx()
        var x = -size.height
        while (x < size.width + size.height) {
            drawLine(
                color = HudCyan,
                start = Offset(x, size.height),
                end = Offset(x + size.height, 0f),
                strokeWidth = stripeW * 0.55f
            )
            x += stripeW
        }
    }
}

@Composable
fun HudStatBar(
    label: String,
    valueText: String,
    progress: Float,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = HudTextSub)
            Text(text = valueText, style = MaterialTheme.typography.labelMedium, color = HudTextMain)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(HudBgDeep)
                .border(0.8.dp, HudCyan.copy(alpha = 0.35f), CircleShape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0.02f, 1f))
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(listOf(HudBlueCore, HudCyanBright))
                    )
            )
        }
    }
}

@Composable
fun HudQuickButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    testTag: String = ""
) {
    val shape = chamferedShape(10f)
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(
                if (isActive) {
                    Brush.horizontalGradient(listOf(HudCyan.copy(alpha = 0.42f), HudBlueCore.copy(alpha = 0.35f)))
                } else {
                    Brush.horizontalGradient(listOf(HudBlueCore.copy(alpha = 0.26f), HudCyan.copy(alpha = 0.12f)))
                }
            )
            .border(1.dp, if (isActive) HudCyanBright else HudCyan.copy(alpha = 0.6f), shape)
            .clickable(onClick = onClick)
            .let { if (testTag.isNotEmpty()) it.testTag(testTag) else it }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isActive) HudCyanBright else HudCyan,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
            color = HudTextMain,
            maxLines = 1
        )
    }
}

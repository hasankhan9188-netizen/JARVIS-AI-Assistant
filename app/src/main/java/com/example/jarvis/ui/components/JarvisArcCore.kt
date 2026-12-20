package com.example.jarvis.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.jarvis.data.JarvisStatus
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanBright
import com.example.ui.theme.HoloBlue
import com.example.ui.theme.IceWhite
import com.example.ui.theme.StarkAmber
import com.example.ui.theme.SuccessEmerald
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun JarvisArcCore(
    status: JarvisStatus,
    audioLevel: Float,
    modifier: Modifier = Modifier,
    size: Dp = 230.dp,
    onClick: (() -> Unit)? = null
) {
    val infinite = rememberInfiniteTransition(label = "arc_core")

    val slowRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (status == JarvisStatus.THINKING) 5000 else 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "slow_rot"
    )

    val reverseRotation by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (status == JarvisStatus.THINKING) 3600 else 11000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rev_rot"
    )

    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (status) {
                    JarvisStatus.LISTENING -> 900
                    JarvisStatus.THINKING -> 750
                    JarvisStatus.SPEAKING -> 650
                    JarvisStatus.STANDBY -> 2400
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val smoothLevel by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 300f),
        label = "audio_level"
    )

    val coreColor by animateColorAsState(
        targetValue = when (status) {
            JarvisStatus.STANDBY -> ArcCyan
            JarvisStatus.LISTENING -> SuccessEmerald
            JarvisStatus.THINKING -> StarkAmber
            JarvisStatus.SPEAKING -> ArcCyanBright
        },
        animationSpec = tween(300),
        label = "core_color"
    )

    val secondaryColor by animateColorAsState(
        targetValue = when (status) {
            JarvisStatus.STANDBY -> HoloBlue
            JarvisStatus.LISTENING -> ArcCyan
            JarvisStatus.THINKING -> ArcCyan
            JarvisStatus.SPEAKING -> HoloBlue
        },
        animationSpec = tween(300),
        label = "sec_color"
    )

    val clickableMod = if (onClick != null) {
        Modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = coreColor),
                onClick = onClick
            )
            .testTag("jarvis_arc_core")
            .semantics {
                contentDescription = "Jarvis core status ${status.label}. Tap to toggle voice listening."
            }
    } else {
        Modifier
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .then(clickableMod)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = this.size.minDimension
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = minDim / 2f
            val levelBoost = smoothLevel * (baseRadius * 0.08f)

            // Ambient radial energy halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.28f + pulse * 0.12f + smoothLevel * 0.2f),
                        secondaryColor.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius
                ),
                radius = baseRadius,
                center = center
            )

            // Expanding listening/speaking sonic ripple ring
            if (status == JarvisStatus.LISTENING || status == JarvisStatus.SPEAKING) {
                val rippleR = baseRadius * (0.64f + pulse * 0.28f) + levelBoost * 0.5f
                drawCircle(
                    color = coreColor.copy(alpha = (1f - pulse) * 0.42f),
                    radius = rippleR,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            // Outer tick ring (compass telemetry)
            rotate(degrees = slowRotation * 0.4f, pivot = center) {
                val tickOuter = baseRadius * 0.90f
                val tickInner = baseRadius * 0.84f
                for (i in 0 until 36) {
                    val angleRad = (i * 10.0) * PI / 180.0
                    val isMajor = i % 3 == 0
                    val startR = if (isMajor) tickInner - 4.dp.toPx() else tickInner
                    val start = Offset(
                        center.x + (cos(angleRad) * startR).toFloat(),
                        center.y + (sin(angleRad) * startR).toFloat()
                    )
                    val end = Offset(
                        center.x + (cos(angleRad) * tickOuter).toFloat(),
                        center.y + (sin(angleRad) * tickOuter).toFloat()
                    )
                    drawLine(
                        color = if (isMajor) coreColor.copy(alpha = 0.72f) else secondaryColor.copy(alpha = 0.30f),
                        start = start,
                        end = end,
                        strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Outer glowing segmented arc ring
            val outerRingR = baseRadius * 0.76f
            val outerTopLeft = Offset(center.x - outerRingR, center.y - outerRingR)
            val outerSize = Size(outerRingR * 2f, outerRingR * 2f)
            rotate(degrees = slowRotation, pivot = center) {
                for (i in 0 until 4) {
                    drawArc(
                        color = coreColor.copy(alpha = 0.88f),
                        startAngle = i * 90f + 10f,
                        sweepAngle = 56f,
                        useCenter = false,
                        topLeft = outerTopLeft,
                        size = outerSize,
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Counter-rotating mid turbine arcs
            val midRingR = baseRadius * 0.62f + levelBoost * 0.3f
            val midTopLeft = Offset(center.x - midRingR, center.y - midRingR)
            val midSize = Size(midRingR * 2f, midRingR * 2f)
            rotate(degrees = reverseRotation, pivot = center) {
                for (i in 0 until 6) {
                    drawArc(
                        color = if (i % 2 == 0) secondaryColor.copy(alpha = 0.80f) else coreColor.copy(alpha = 0.55f),
                        startAngle = i * 60f + 6f,
                        sweepAngle = 34f,
                        useCenter = false,
                        topLeft = midTopLeft,
                        size = midSize,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }

            // Inner glowing aperture circle
            val innerR = baseRadius * 0.44f + levelBoost * 0.7f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.42f + pulse * 0.16f),
                        coreColor.copy(alpha = 0.14f),
                        Color(0xFF040B16).copy(alpha = 0.88f)
                    ),
                    center = center,
                    radius = innerR
                ),
                radius = innerR,
                center = center
            )
            drawCircle(
                color = coreColor.copy(alpha = 0.92f),
                radius = innerR,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val icon = when (status) {
                JarvisStatus.STANDBY -> Icons.Rounded.Mic
                JarvisStatus.LISTENING -> Icons.Rounded.GraphicEq
                JarvisStatus.THINKING -> Icons.Rounded.Psychology
                JarvisStatus.SPEAKING -> Icons.Rounded.VolumeUp
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = IceWhite,
                modifier = Modifier.size(if (size >= 180.dp) 34.dp else 24.dp)
            )
            if (size >= 180.dp) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = status.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = coreColor
                )
            }
        }
    }
}

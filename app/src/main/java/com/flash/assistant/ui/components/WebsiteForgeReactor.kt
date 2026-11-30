package com.flash.assistant.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flash.assistant.ui.theme.CyberMint
import com.flash.assistant.ui.theme.ElectricPurple
import com.flash.assistant.ui.theme.NeonCyan
import kotlin.math.cos
import kotlin.math.sin

/**
 * 3D Website Forge Reactor Animation.
 * Displays swirling energetic plasma rings, particle sparks, and neon core
 * while synthesizing and hot-reloading websites.
 */
@Composable
fun WebsiteForgeReactor(
    modifier: Modifier = Modifier,
    isForging: Boolean = false,
    size: Dp = 180.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "reactor_spin")
    val angle1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isForging) 1500 else 4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "angle_1"
    )

    val angle2 by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isForging) 2200 else 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "angle_2"
    )

    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "reactor_pulse"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = (this.size.minDimension / 2f) * 0.75f * pulse

            // 1. Ambient Glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ElectricPurple.copy(alpha = 0.4f), Color.Transparent),
                    center = center,
                    radius = radius * 1.4f
                ),
                radius = radius * 1.4f,
                center = center
            )

            // 2. Outer Cyan Reactor Ring
            val rad1 = Math.toRadians(angle1.toDouble())
            drawOval(
                brush = Brush.sweepGradient(
                    listOf(NeonCyan, ElectricPurple, CyberMint, NeonCyan),
                    center = center
                ),
                topLeft = Offset(center.x - radius, center.y - (radius * 0.45f)),
                size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 0.9f),
                style = Stroke(width = 4f)
            )

            // 3. Inner Purple Counter-Rotating Ring
            val rad2 = Math.toRadians(angle2.toDouble())
            drawOval(
                brush = Brush.sweepGradient(
                    listOf(ElectricPurple, NeonCyan, ElectricPurple),
                    center = center
                ),
                topLeft = Offset(center.x - (radius * 0.75f), center.y - radius),
                size = androidx.compose.ui.geometry.Size(radius * 1.5f, radius * 2f),
                style = Stroke(width = 3.5f)
            )

            // 4. Energetic Particles
            val particleCount = if (isForging) 12 else 6
            for (p in 0 until particleCount) {
                val pAngle = rad1 + (Math.PI * 2 / particleCount) * p
                val px = center.x + (radius * 0.85f * cos(pAngle)).toFloat()
                val py = center.y + (radius * 0.4f * sin(pAngle)).toFloat()

                drawCircle(
                    color = if (p % 2 == 0) NeonCyan else ElectricPurple,
                    radius = if (isForging) 5f else 3.5f,
                    center = Offset(px, py)
                )
            }

            // 5. Plasma Core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White,
                        NeonCyan.copy(alpha = 0.9f),
                        ElectricPurple.copy(alpha = 0.6f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius * 0.35f
                ),
                radius = radius * 0.35f,
                center = center
            )
        }
    }
}

package com.flash.assistant.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flash.assistant.core.voice.LiveClientState
import com.flash.assistant.ui.theme.CyberMint
import com.flash.assistant.ui.theme.ElectricPurple
import com.flash.assistant.ui.theme.NeonCyan
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * 3D Interactive Cybernetic Orb Visualizer.
 * Renders rotating 3D latitude/longitude orbital rings, dynamic particle glow,
 * and audio-reactive core in Flash's neon purple and cyan identity.
 */
@Composable
fun OrbVisualizer3D(
    modifier: Modifier = Modifier,
    amplitude: Float = 0f,
    state: LiveClientState = LiveClientState.LISTENING,
    isReducedMotion: Boolean = false,
    orbSize: Dp = 260.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orb_rotation")
    val autoRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    LiveClientState.THINKING -> 2000
                    LiveClientState.SPEAKING -> 4000
                    LiveClientState.LISTENING -> 6000
                    else -> 10000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation_angle"
    )

    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_phase"
    )

    var manualRotationX by remember { mutableFloatStateOf(20f) }
    var manualRotationY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .size(orbSize)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    manualRotationY += dragAmount.x * 0.4f
                    manualRotationX = (manualRotationX - dragAmount.y * 0.4f).coerceIn(-60f, 60f)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = (size.minDimension / 2f) * 0.65f
            val reactiveScale = if (isReducedMotion) {
                1.0f + (amplitude * 0.2f)
            } else {
                (pulsePhase * 0.95f) + (amplitude * 0.45f)
            }
            val radius = baseRadius * reactiveScale

            val rotY = if (isReducedMotion) manualRotationY else manualRotationY + autoRotation
            val rotXRad = Math.toRadians(manualRotationX.toDouble())
            val rotYRad = Math.toRadians(rotY.toDouble())

            // 1. Draw Outer Ambient Glow Aura
            val glowColor = when (state) {
                LiveClientState.SPEAKING -> NeonCyan.copy(alpha = 0.35f + amplitude * 0.4f)
                LiveClientState.THINKING -> ElectricPurple.copy(alpha = 0.5f)
                LiveClientState.LISTENING -> NeonCyan.copy(alpha = 0.25f + amplitude * 0.3f)
                LiveClientState.ERROR -> Color.Red.copy(alpha = 0.3f)
                else -> ElectricPurple.copy(alpha = 0.15f)
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor, Color.Transparent),
                    center = center,
                    radius = radius * 1.55f
                ),
                radius = radius * 1.55f,
                center = center
            )

            // 2. Draw 3D Latitude and Longitude Wireframe Rings
            val ringCount = 7
            for (i in 0 until ringCount) {
                val lat = -60.0 + (120.0 / (ringCount - 1)) * i
                val latRad = Math.toRadians(lat)
                val ringRadius = radius * cos(latRad).toFloat()
                val ringZ = (radius * sin(latRad)).toFloat()

                // Project into 2D with X/Y rotation
                val projY = center.y + ringZ * cos(rotXRad).toFloat()
                val flattenRatio = abs(sin(rotXRad)).toFloat().coerceIn(0.2f, 1.0f)
                val ringHeight = ringRadius * flattenRatio

                val ringColor = if (i % 2 == 0) NeonCyan.copy(alpha = 0.7f) else ElectricPurple.copy(alpha = 0.65f)

                drawOval(
                    color = ringColor,
                    topLeft = Offset(center.x - ringRadius, projY - (ringHeight / 2f)),
                    size = androidx.compose.ui.geometry.Size(ringRadius * 2f, ringHeight),
                    style = Stroke(width = 2.2f)
                )
            }

            // 3. Draw Rotating Longitudinal Meridians
            val meridianCount = 4
            for (m in 0 until meridianCount) {
                val lonAngle = rotYRad + (PI / meridianCount) * m
                val widthFactor = cos(lonAngle).toFloat()
                val meridianWidth = radius * abs(widthFactor)

                val meridianColor = if (widthFactor > 0) {
                    NeonCyan.copy(alpha = 0.8f)
                } else {
                    ElectricPurple.copy(alpha = 0.5f)
                }

                drawOval(
                    color = meridianColor,
                    topLeft = Offset(center.x - meridianWidth, center.y - radius),
                    size = androidx.compose.ui.geometry.Size(meridianWidth * 2f, radius * 2f),
                    style = Stroke(width = 1.8f)
                )
            }

            // 4. Draw Core Energy Sphere
            val coreColor1 = when (state) {
                LiveClientState.SPEAKING -> NeonCyan
                LiveClientState.THINKING -> ElectricPurple
                else -> CyberMint
            }
            val coreColor2 = when (state) {
                LiveClientState.SPEAKING -> ElectricPurple
                else -> NeonCyan
            }

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.95f),
                        coreColor1.copy(alpha = 0.85f),
                        coreColor2.copy(alpha = 0.4f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius * 0.48f
                ),
                radius = radius * 0.48f,
                center = center
            )
        }
    }
}

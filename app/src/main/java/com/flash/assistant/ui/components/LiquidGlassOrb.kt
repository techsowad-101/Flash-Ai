package com.flash.assistant.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flash.assistant.core.voice.LiveClientState
import kotlinx.coroutines.delay
import kotlin.math.sin

enum class OrbVisualState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

fun LiveClientState.toOrbState(): OrbVisualState = when (this) {
    LiveClientState.LISTENING, LiveClientState.CONNECTING -> OrbVisualState.LISTENING
    LiveClientState.THINKING -> OrbVisualState.THINKING
    LiveClientState.SPEAKING -> OrbVisualState.SPEAKING
    else -> OrbVisualState.IDLE
}

/**
 * Reference AI Orb:
 * - Floating translucent dark glass sphere
 * - Glowing blue-purple-cyan holographic face inside
 * - Two vertical glowing white eyes
 * - Subtle glass reflections & atmospheric glow
 * - 60 FPS GPU-accelerated animations for Idle, Listening, Thinking, and Speaking
 */
@Composable
fun LiquidGlassOrb(
    orbState: OrbVisualState,
    amplitude: Float = 0f,
    isReducedMotion: Boolean = false,
    orbSize: Dp = 232.dp,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "liquid_orb_loop")

    val breathPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "breath_phase"
    )

    val thinkingCycle by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "thinking_cycle"
    )

    // Occasional natural eye blink in Idle state
    var blinkFactor by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(orbState, isReducedMotion) {
        if (isReducedMotion) {
            blinkFactor = 1f
            return@LaunchedEffect
        }
        while (true) {
            delay(3800)
            if (orbState == OrbVisualState.IDLE) {
                blinkFactor = 0.15f
                delay(110)
                blinkFactor = 1f
            }
        }
    }

    val smoothAmp by animateFloatAsState(
        targetValue = amplitude.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        label = "smooth_amp"
    )

    val targetScale = when (orbState) {
        OrbVisualState.IDLE -> 1.0f
        OrbVisualState.LISTENING -> 1.03f + smoothAmp * 0.08f
        OrbVisualState.THINKING -> 0.98f + thinkingCycle * 0.05f
        OrbVisualState.SPEAKING -> 1.02f + smoothAmp * 0.10f
    }
    val smoothScale by animateFloatAsState(
        targetValue = if (isReducedMotion) 1.0f else targetScale,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "orb_scale"
    )

    val visorTopColor by animateColorAsState(
        targetValue = when (orbState) {
            OrbVisualState.IDLE -> Color(0xFF42C8FF)
            OrbVisualState.LISTENING -> Color(0xFF56F0FF)
            OrbVisualState.THINKING -> Color(0xFF7B8BFF)
            OrbVisualState.SPEAKING -> Color(0xFF5CE1FF)
        },
        animationSpec = tween(400),
        label = "visor_top"
    )

    val visorBottomColor by animateColorAsState(
        targetValue = when (orbState) {
            OrbVisualState.IDLE -> Color(0xFF7D58FF)
            OrbVisualState.LISTENING -> Color(0xFF5D6EFF)
            OrbVisualState.THINKING -> Color(0xFFA259FF)
            OrbVisualState.SPEAKING -> Color(0xFF8E63FF)
        },
        animationSpec = tween(400),
        label = "visor_bottom"
    )

    val floatOffsetPx = if (isReducedMotion) 0f else sin(breathPhase) * 10f
    val interactionSource = remember { MutableInteractionSource() }

    val accessibilityLabel = when (orbState) {
        OrbVisualState.IDLE -> "Flash assistant orb, idle. Tap to speak."
        OrbVisualState.LISTENING -> "Flash assistant orb, listening. Tap to stop."
        OrbVisualState.THINKING -> "Flash assistant orb, thinking."
        OrbVisualState.SPEAKING -> "Flash assistant orb, speaking. Tap to interrupt."
    }

    Box(
        modifier = modifier
            .size(orbSize)
            .graphicsLayer {
                translationY = floatOffsetPx
                scaleX = smoothScale
                scaleY = smoothScale
            }
            .semantics { contentDescription = accessibilityLabel }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .testTag("liquid_glass_orb"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val center = Offset(w / 2f, h / 2f)
            val sphereRadius = (size.minDimension / 2f) * 0.72f

            val breath01 = if (isReducedMotion) 0.5f else (sin(breathPhase) + 1f) * 0.5f
            val glowIntensity = when (orbState) {
                OrbVisualState.IDLE -> 0.42f + breath01 * 0.14f
                OrbVisualState.LISTENING -> 0.62f + smoothAmp * 0.32f
                OrbVisualState.THINKING -> 0.50f + thinkingCycle * 0.35f
                OrbVisualState.SPEAKING -> 0.60f + smoothAmp * 0.38f
            }

            // 1. Soft Outer Atmospheric Glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        visorTopColor.copy(alpha = 0.24f * glowIntensity),
                        visorBottomColor.copy(alpha = 0.16f * glowIntensity),
                        Color.Transparent
                    ),
                    center = center,
                    radius = sphereRadius * 1.48f
                ),
                radius = sphereRadius * 1.48f,
                center = center
            )

            // 2. Translucent Dark Glass Sphere Body
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF141B36).copy(alpha = 0.85f),
                        Color(0xFF0B1022).copy(alpha = 0.92f),
                        Color(0xFF1A2242).copy(alpha = 0.88f)
                    ),
                    center = Offset(center.x - sphereRadius * 0.22f, center.y - sphereRadius * 0.28f),
                    radius = sphereRadius * 1.18f
                ),
                radius = sphereRadius,
                center = center
            )

            // 3. Soft Inner Glass Rim Reflection
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.32f),
                        visorTopColor.copy(alpha = 0.24f),
                        visorBottomColor.copy(alpha = 0.28f),
                        Color.White.copy(alpha = 0.12f)
                    ),
                    start = Offset(center.x - sphereRadius, center.y - sphereRadius),
                    end = Offset(center.x + sphereRadius, center.y + sphereRadius)
                ),
                radius = sphereRadius - 1.5f,
                center = center,
                style = Stroke(width = 2.6f)
            )

            // 4. Specular Top-Left Curved Glass Reflection
            drawOval(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.18f),
                        Color.Transparent
                    )
                ),
                topLeft = Offset(center.x - sphereRadius * 0.56f, center.y - sphereRadius * 0.84f),
                size = Size(sphereRadius * 1.12f, sphereRadius * 0.44f)
            )

            // 5. Holographic Face / Visor Outer Bloom
            val visorW = sphereRadius * (0.94f + if (orbState == OrbVisualState.SPEAKING) smoothAmp * 0.08f else 0f)
            val visorH = sphereRadius * (0.64f + if (orbState == OrbVisualState.SPEAKING) smoothAmp * 0.07f else 0f)
            val visorLeft = center.x - visorW / 2f
            val visorTop = center.y - visorH / 2f
            val visorCorner = visorH * 0.44f

            // Soft radial bloom behind holographic visor
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        visorTopColor.copy(alpha = 0.55f * glowIntensity),
                        visorBottomColor.copy(alpha = 0.40f * glowIntensity),
                        Color.Transparent
                    ),
                    center = center,
                    radius = visorW * 0.95f
                ),
                radius = visorW * 0.95f,
                center = center
            )

            // Holographic visor body
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        visorTopColor.copy(alpha = (0.82f + 0.16f * glowIntensity).coerceAtMost(0.98f)),
                        Color(0xFF5D78FF).copy(alpha = 0.88f),
                        visorBottomColor.copy(alpha = (0.85f + 0.15f * glowIntensity).coerceAtMost(0.98f))
                    ),
                    startY = visorTop,
                    endY = visorTop + visorH
                ),
                topLeft = Offset(visorLeft, visorTop),
                size = Size(visorW, visorH),
                cornerRadius = CornerRadius(visorCorner, visorCorner)
            )

            // Soft inner core sheen inside visor
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.26f * glowIntensity),
                        Color.Transparent
                    ),
                    center = center,
                    radius = visorW * 0.5f
                ),
                topLeft = Offset(visorLeft, visorTop),
                size = Size(visorW, visorH),
                cornerRadius = CornerRadius(visorCorner, visorCorner)
            )

            // 6. Two Vertical Glowing White Pill Eyes
            val eyeSpacing = visorW * 0.24f
            val eyeW = visorW * (0.105f + if (orbState == OrbVisualState.LISTENING) smoothAmp * 0.025f else 0f)
            val baseEyeH = visorH * 0.34f
            val animatedEyeH = when (orbState) {
                OrbVisualState.IDLE -> baseEyeH * blinkFactor
                OrbVisualState.LISTENING -> baseEyeH * (1.05f + smoothAmp * 0.22f)
                OrbVisualState.THINKING -> baseEyeH * (0.82f + thinkingCycle * 0.22f)
                OrbVisualState.SPEAKING -> baseEyeH * (0.88f + smoothAmp * 0.38f)
            }
            val eyeCorner = eyeW / 2f

            val leftEyeCenter = Offset(center.x - eyeSpacing, center.y)
            val rightEyeCenter = Offset(center.x + eyeSpacing, center.y)

            listOf(leftEyeCenter, rightEyeCenter).forEach { eyeCenter ->
                // Eye outer soft glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.55f * glowIntensity),
                            Color.Transparent
                        ),
                        center = eyeCenter,
                        radius = animatedEyeH * 0.9f
                    ),
                    radius = animatedEyeH * 0.9f,
                    center = eyeCenter
                )

                // Crisp luminous white eye capsule
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(eyeCenter.x - eyeW / 2f, eyeCenter.y - animatedEyeH / 2f),
                    size = Size(eyeW, animatedEyeH),
                    cornerRadius = CornerRadius(eyeCorner, eyeCorner)
                )
            }
        }
    }
}

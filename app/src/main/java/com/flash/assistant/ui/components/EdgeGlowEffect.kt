package com.flash.assistant.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.flash.assistant.core.voice.LiveClientState
import com.flash.assistant.ui.theme.ElectricPurple
import com.flash.assistant.ui.theme.NeonCyan

/**
 * Ambient Edge Glow for Pixel-inspired neon lighting.
 * Animates neon cyan and electric purple borders when assistant is active.
 */
@Composable
fun EdgeGlowEffect(
    modifier: Modifier = Modifier,
    state: LiveClientState = LiveClientState.LISTENING,
    isReducedMotion: Boolean = false
) {
    if (state == LiveClientState.DISCONNECTED) return

    val infiniteTransition = rememberInfiniteTransition(label = "edge_glow")
    val alphaAnim by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (state == LiveClientState.SPEAKING) 1200 else 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    val currentAlpha = if (isReducedMotion) 0.35f else alphaAnim
    val primaryGlow = if (state == LiveClientState.SPEAKING) NeonCyan else ElectricPurple
    val secondaryGlow = if (state == LiveClientState.SPEAKING) ElectricPurple else NeonCyan

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val thickness = 40f

        // Top glow
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(primaryGlow.copy(alpha = currentAlpha), Color.Transparent),
                startY = 0f,
                endY = thickness
            ),
            topLeft = Offset(0f, 0f),
            size = androidx.compose.ui.geometry.Size(w, thickness)
        )

        // Bottom glow
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, secondaryGlow.copy(alpha = currentAlpha)),
                startY = h - thickness,
                endY = h
            ),
            topLeft = Offset(0f, h - thickness),
            size = androidx.compose.ui.geometry.Size(w, thickness)
        )

        // Left glow
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(primaryGlow.copy(alpha = currentAlpha * 0.7f), Color.Transparent),
                startX = 0f,
                endX = thickness
            ),
            topLeft = Offset(0f, 0f),
            size = androidx.compose.ui.geometry.Size(thickness, h)
        )

        // Right glow
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, secondaryGlow.copy(alpha = currentAlpha * 0.7f)),
                startX = w - thickness,
                endX = w
            ),
            topLeft = Offset(w - thickness, 0f),
            size = androidx.compose.ui.geometry.Size(thickness, h)
        )
    }
}

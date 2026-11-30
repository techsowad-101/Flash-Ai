package com.flash.assistant.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flash.assistant.ui.theme.GlassBorderBottom
import com.flash.assistant.ui.theme.GlassBorderTop
import com.flash.assistant.ui.theme.HoloBlue
import com.flash.assistant.ui.theme.HoloCyan
import com.flash.assistant.ui.theme.HoloViolet
import com.flash.assistant.ui.theme.ObsidianBg

/**
 * Atmospheric dark Liquid Glass backdrop with subtle radial light depth.
 */
@Composable
fun LiquidGlassBackdrop(
    isDark: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val bgBrush = remember(isDark) {
        if (isDark) {
            Brush.radialGradient(
                colors = listOf(
                    Color(0xFF0C152B),
                    Color(0xFF070B17),
                    ObsidianBg
                ),
                center = Offset(540f, 900f),
                radius = 1400f
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFF6F8FC),
                    Color(0xFFEDF2FA)
                )
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush),
        content = content
    )
}

/**
 * Translucent Liquid Glass panel with subtle top-specular border reflection.
 */
@Composable
fun LiquidGlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    isDark: Boolean = true,
    elevated: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val fillBrush = remember(isDark, elevated) {
        if (isDark) {
            val topAlpha = if (elevated) 0.13f else 0.08f
            val bottomAlpha = if (elevated) 0.06f else 0.03f
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = topAlpha),
                    Color(0xFF141C36).copy(alpha = 0.55f),
                    Color.White.copy(alpha = bottomAlpha)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.88f),
                    Color(0xFFF8FAFC).copy(alpha = 0.72f)
                )
            )
        }
    }

    val borderBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                colors = listOf(GlassBorderTop, GlassBorderBottom)
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.9f),
                    Color(0xFF0F172A).copy(alpha = 0.08f)
                )
            )
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape),
        content = content
    )
}

@Composable
fun LiquidGlassPill(
    modifier: Modifier = Modifier,
    isDark: Boolean = true,
    accentHighlight: Boolean = false,
    cornerRadius: Dp = 999.dp,
    content: @Composable () -> Unit
) {
    val containerColor = if (isDark) {
        if (accentHighlight) HoloBlue.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.07f)
    } else {
        if (accentHighlight) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.85f)
    }
    val borderColor = if (isDark) {
        if (accentHighlight) HoloCyan.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.14f)
    } else {
        if (accentHighlight) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f) else Color(0xFF0F172A).copy(alpha = 0.1f)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        content = content
    )
}

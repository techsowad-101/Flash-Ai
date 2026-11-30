package com.flash.assistant.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flash.assistant.core.brand.AssistantBrand
import com.flash.assistant.ui.theme.DarkBg
import com.flash.assistant.ui.theme.ElectricPurple
import com.flash.assistant.ui.theme.NeonCyan

/**
 * 3D Splash animation with neon cyan lightning and electric purple cyber aura.
 */
@Composable
fun Splash3DView(
    onSplashFinished: () -> Unit
) {
    val scale = remember { Animatable(0.4f) }
    val alpha = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        alpha.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        scale.animateTo(1.05f, tween(800, easing = FastOutSlowInEasing))
        glow.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        scale.animateTo(1f, tween(300))
        kotlinx.coroutines.delay(1200)
        onSplashFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBg),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(160.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val s = scale.value
                    val radius = (size.minDimension / 2f) * 0.75f * s

                    // 1. Purple ambient aura
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(ElectricPurple.copy(alpha = 0.5f * glow.value), Color.Transparent),
                            center = center,
                            radius = radius * 1.5f
                        ),
                        radius = radius * 1.5f,
                        center = center
                    )

                    // 2. Cyan orbital ring
                    drawCircle(
                        color = NeonCyan.copy(alpha = 0.8f * alpha.value),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 3.5f)
                    )

                    // 3. Central 3D Lightning Bolt
                    val bolt = Path().apply {
                        val cx = center.x
                        val cy = center.y
                        moveTo(cx + 8f * s, cy - 40f * s)
                        lineTo(cx - 24f * s, cy + 4f * s)
                        lineTo(cx - 2f * s, cy + 4f * s)
                        lineTo(cx - 10f * s, cy + 42f * s)
                        lineTo(cx + 26f * s, cy - 2f * s)
                        lineTo(cx + 4f * s, cy - 2f * s)
                        close()
                    }

                    drawPath(
                        path = bolt,
                        brush = Brush.linearGradient(
                            listOf(NeonCyan, ElectricPurple),
                            start = Offset(center.x - 20f, center.y - 40f),
                            end = Offset(center.x + 20f, center.y + 40f)
                        ),
                        style = Fill
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = AssistantBrand.FULL_NAME,
                fontSize = 34.sp,
                fontWeight = FontWeight.Black,
                color = NeonCyan,
                letterSpacing = 2.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = AssistantBrand.TAGLINE,
                style = MaterialTheme.typography.bodyMedium,
                color = ElectricPurple,
                letterSpacing = 1.sp
            )
        }
    }
}

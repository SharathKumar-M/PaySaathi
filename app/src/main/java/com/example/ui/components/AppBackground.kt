package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import com.example.ui.theme.CreamBottom
import com.example.ui.theme.GlowPeachBlob
import com.example.ui.theme.GlowWhiteBlob
import com.example.ui.theme.LavenderMid1
import com.example.ui.theme.PeachMid2
import com.example.ui.theme.SkyBlueTop

/**
 * "DUSK GLASS" Theme App Background
 * Soft, low-saturation sunset gradient with blurred warm glow blobs.
 * NO BLACK (#000000) or dark areas.
 */
@Composable
fun AppBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        SkyBlueTop,
                        LavenderMid1,
                        PeachMid2,
                        CreamBottom
                    )
                )
            )
    ) {
        // Decorative soft blurred glow blobs behind glass cards
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Top-right warm peach glow blob
            drawCircle(
                color = GlowPeachBlob.copy(alpha = 0.35f),
                radius = h * 0.32f,
                center = Offset(w * 0.82f, h * 0.20f)
            )

            // Middle-left soft white glow blob
            drawCircle(
                color = GlowWhiteBlob.copy(alpha = 0.40f),
                radius = h * 0.28f,
                center = Offset(w * 0.15f, h * 0.48f)
            )

            // Lower-right warm peach glow blob
            drawCircle(
                color = GlowPeachBlob.copy(alpha = 0.30f),
                radius = h * 0.30f,
                center = Offset(w * 0.80f, h * 0.78f)
            )
        }

        content()
    }
}

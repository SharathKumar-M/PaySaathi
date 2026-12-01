package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlassBorderColor
import com.example.ui.theme.GlassPanelFill
import com.example.ui.theme.GlassPanelFallback
import com.example.ui.theme.SoftDuskShadow

/**
 * Single Reusable "Dusk Glass" GlassSurface Composable used across all PaySaathi cards, tiles, and modals.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    elevation: Dp = 12.dp,
    containerColor: Color = GlassPanelFill,
    borderColor: Color = GlassBorderColor,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                clip = false,
                ambientColor = SoftDuskShadow,
                spotColor = SoftDuskShadow
            ),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.2.dp, borderColor)
    ) {
        content()
    }
}

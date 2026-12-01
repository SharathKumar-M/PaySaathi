package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Centralized Design Tokens & Reusable Modifiers for "Dusk Glass" theme.
 * NO BLACK (#000000) ANYWHERE.
 */

// Page Background Gradient: Sky-to-Cream
val SoftGlassPageBackground = Brush.verticalGradient(
    colors = listOf(
        SkyBlueTop,
        LavenderMid1,
        PeachMid2,
        CreamBottom
    )
)

// Metallic Financial Card Gradient Sheen
val MetallicCardBrush = Brush.linearGradient(
    colors = listOf(
        Color(0xFFE4E6E8),
        Color(0xFFA9AEB3),
        Color(0xFFD8DADD)
    )
)

// Glass Overlay Borders
val GlassBorderStroke = BorderStroke(1.2.dp, Color(0x60FFFFFF))
val GlassBorderMutedStroke = BorderStroke(1.dp, Color(0x30FFFFFF))

/**
 * Reusable Glass Surface Modifier applying soft diffused shadow, translucent overlay, and subtle white border.
 */
fun Modifier.glassSurface(
    shape: Shape = RoundedCornerShape(28.dp),
    elevation: Dp = 12.dp,
    backgroundColor: Color = GlassPanelFill
): Modifier = this
    .shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = SoftDuskShadow,
        spotColor = SoftDuskShadow
    )
    .clip(shape)
    .background(backgroundColor)
    .border(GlassBorderStroke, shape)

/**
 * Reusable Stronger Glass Surface Modifier for prominent cards and heroes.
 */
fun Modifier.strongGlassSurface(
    shape: Shape = RoundedCornerShape(28.dp),
    elevation: Dp = 16.dp,
    backgroundColor: Color = GlassPanelFill
): Modifier = this
    .shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = SoftDuskShadow,
        spotColor = SoftDuskShadow
    )
    .clip(shape)
    .background(backgroundColor)
    .border(BorderStroke(1.5.dp, GlassBorderTop), shape)

/**
 * Metallic Silver-Grey Card Modifier for main financial cards.
 */
fun Modifier.metallicCard(
    shape: Shape = RoundedCornerShape(28.dp),
    elevation: Dp = 12.dp
): Modifier = this
    .shadow(
        elevation = elevation,
        shape = shape,
        ambientColor = SoftDuskShadow,
        spotColor = SoftDuskShadow
    )
    .clip(shape)
    .background(MetallicCardBrush)
    .border(BorderStroke(1.dp, Color(0x60FFFFFF)), shape)

/**
 * Circular Glass Container Modifier for Icon Buttons.
 */
fun Modifier.circularIconContainer(
    size: Dp = 48.dp,
    backgroundColor: Color = SkyTint
): Modifier = this
    .shadow(4.dp, CircleShape, ambientColor = SoftDuskShadow, spotColor = SoftDuskShadow)
    .clip(CircleShape)
    .background(backgroundColor)
    .border(BorderStroke(1.dp, Color(0x60FFFFFF)), CircleShape)

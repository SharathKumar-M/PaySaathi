package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftSage
import com.example.ui.theme.WarmCream
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldSurface

/**
 * Friendly Companion custom vector-canvas avatar of Saathi (smiling guardian emblem).
 */
@Composable
fun SaathiAvatarIllustration(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    description: String = "Saathi friendly safety companion"
) {
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = description }
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f

        // Soft sage outer halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(WarmCream, SoftSage),
                center = Offset(cx, cy),
                radius = w * 0.5f
            ),
            radius = w * 0.49f
        )

        // Forest green guardian ring
        drawCircle(
            color = ForestGreen,
            radius = w * 0.43f,
            style = Stroke(width = w * 0.05f)
        )

        // Warm gold friendly face
        drawCircle(
            color = WarmGoldSurface,
            radius = w * 0.30f,
            center = Offset(cx, cy * 1.02f)
        )

        // Gentle glasses frames (senior-friendly approachable companion look)
        val glassR = w * 0.085f
        val leftEye = Offset(cx - w * 0.11f, cy * 0.96f)
        val rightEye = Offset(cx + w * 0.11f, cy * 0.96f)
        drawCircle(color = ForestGreen, radius = glassR, center = leftEye, style = Stroke(width = w * 0.032f))
        drawCircle(color = ForestGreen, radius = glassR, center = rightEye, style = Stroke(width = w * 0.032f))
        drawLine(
            color = ForestGreen,
            start = Offset(leftEye.x + glassR, leftEye.y),
            end = Offset(rightEye.x - glassR, rightEye.y),
            strokeWidth = w * 0.032f
        )

        // Smiling eyes
        drawCircle(color = DeepForestGreen, radius = w * 0.028f, center = leftEye)
        drawCircle(color = DeepForestGreen, radius = w * 0.028f, center = rightEye)

        // Warm smile arc
        drawArc(
            color = ForestGreen,
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.11f, cy * 1.01f),
            size = Size(w * 0.22f, h * 0.15f),
            style = Stroke(width = w * 0.038f, cap = StrokeCap.Round)
        )

        // Small protective gold shield badge at bottom-right
        val bx = w * 0.78f
        val by = h * 0.78f
        drawCircle(color = WarmGold, radius = w * 0.16f, center = Offset(bx, by))
        drawCircle(color = PureWhite, radius = w * 0.16f, center = Offset(bx, by), style = Stroke(width = w * 0.025f))
        val check = Path().apply {
            moveTo(bx - w * 0.06f, by)
            lineTo(bx - w * 0.01f, by + w * 0.05f)
            lineTo(bx + w * 0.07f, by - w * 0.05f)
        }
        drawPath(check, color = DeepForestGreen, style = Stroke(width = w * 0.035f, cap = StrokeCap.Round))
    }
}

/**
 * Warm editorial shield & companion banner artwork for Onboarding and Home header.
 */
@Composable
fun OnboardingHeroIllustration(
    modifier: Modifier = Modifier,
    description: String = "PaySaathi protective payment shield illustration"
) {
    Canvas(
        modifier = modifier.semantics { contentDescription = description }
    ) {
        val w = size.width
        val h = size.height

        // Warm organic backdrop card gradient
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(SoftSage, WarmCream, WarmGoldSurface),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            cornerRadius = CornerRadius(48f, 48f)
        )

        // Soft decorative sun / calm circle behind shield
        drawCircle(
            color = WarmGold.copy(alpha = 0.28f),
            radius = h * 0.42f,
            center = Offset(w * 0.74f, h * 0.34f)
        )
        drawCircle(
            color = ForestGreen.copy(alpha = 0.12f),
            radius = h * 0.52f,
            center = Offset(w * 0.24f, h * 0.78f)
        )

        // Smartphone silhouette on the left-center
        val phoneW = w * 0.24f
        val phoneH = h * 0.68f
        val phoneLeft = w * 0.22f
        val phoneTop = h * 0.18f
        drawRoundRect(
            color = DeepForestGreen,
            topLeft = Offset(phoneLeft, phoneTop),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(24f, 24f)
        )
        drawRoundRect(
            color = PureWhite,
            topLeft = Offset(phoneLeft + 10f, phoneTop + 18f),
            size = Size(phoneW - 20f, phoneH - 36f),
            cornerRadius = CornerRadius(16f, 16f)
        )
        // Friendly green status bar on phone screen
        drawRoundRect(
            color = SoftSage,
            topLeft = Offset(phoneLeft + 18f, phoneTop + 34f),
            size = Size(phoneW - 36f, phoneH * 0.25f),
            cornerRadius = CornerRadius(10f, 10f)
        )
        drawRoundRect(
            color = WarmGoldSurface,
            topLeft = Offset(phoneLeft + 18f, phoneTop + 34f + phoneH * 0.32f),
            size = Size(phoneW - 36f, phoneH * 0.22f),
            cornerRadius = CornerRadius(10f, 10f)
        )

        // Protective Forest Green Shield overlapping phone
        val sx = w * 0.57f
        val sy = h * 0.50f
        val sw = h * 0.54f
        val sh = h * 0.64f
        val shieldPath = Path().apply {
            moveTo(sx, sy - sh * 0.5f)
            lineTo(sx - sw * 0.48f, sy - sh * 0.32f)
            lineTo(sx - sw * 0.48f, sy + sh * 0.04f)
            cubicTo(
                sx - sw * 0.48f, sy + sh * 0.32f,
                sx - sw * 0.18f, sy + sh * 0.46f,
                sx, sy + sh * 0.52f
            )
            cubicTo(
                sx + sw * 0.18f, sy + sh * 0.46f,
                sx + sw * 0.48f, sy + sh * 0.32f,
                sx + sw * 0.48f, sy + sh * 0.04f
            )
            lineTo(sx + sw * 0.48f, sy - sh * 0.32f)
            close()
        }
        drawPath(
            path = shieldPath,
            brush = Brush.verticalGradient(
                colors = listOf(ForestGreen, DeepForestGreen),
                startY = sy - sh * 0.5f,
                endY = sy + sh * 0.52f
            )
        )

        // Golden protective badge + checkmark inside shield
        drawCircle(
            color = WarmGold,
            radius = sw * 0.24f,
            center = Offset(sx, sy)
        )
        val checkPath = Path().apply {
            moveTo(sx - sw * 0.10f, sy + sw * 0.01f)
            lineTo(sx - sw * 0.02f, sy + sw * 0.09f)
            lineTo(sx + sw * 0.12f, sy - sw * 0.08f)
        }
        drawPath(
            path = checkPath,
            color = DeepForestGreen,
            style = Stroke(width = 10f, cap = StrokeCap.Round)
        )

        // Warm gold sparkles
        drawCircle(color = WarmGold, radius = 8f, center = Offset(w * 0.80f, h * 0.25f))
        drawCircle(color = ForestGreen.copy(alpha = 0.5f), radius = 6f, center = Offset(w * 0.14f, h * 0.30f))
        drawCircle(color = WarmGold, radius = 5f, center = Offset(w * 0.85f, h * 0.68f))
    }
}

/**
 * Scam Gym warm trophy & magnifying shield banner illustration.
 */
@Composable
fun ScamGymBannerIllustration(
    modifier: Modifier = Modifier,
    description: String = "Scam Gym practice shield trophy illustration"
) {
    Canvas(
        modifier = modifier.semantics { contentDescription = description }
    ) {
        val w = size.width
        val h = size.height

        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(ForestGreen, DeepForestGreen)
            ),
            cornerRadius = CornerRadius(40f, 40f)
        )

        // Soft decorative rings
        drawCircle(
            color = Color.White.copy(alpha = 0.08f),
            radius = h * 0.72f,
            center = Offset(w * 0.86f, h * 0.30f)
        )
        drawCircle(
            color = WarmGold.copy(alpha = 0.18f),
            radius = h * 0.42f,
            center = Offset(w * 0.82f, h * 0.55f)
        )

        // Golden Medal Shield on right side
        val cx = w * 0.82f
        val cy = h * 0.52f
        drawCircle(color = WarmGold, radius = h * 0.28f, center = Offset(cx, cy))
        drawCircle(color = WarmCream, radius = h * 0.20f, center = Offset(cx, cy))
        val check = Path().apply {
            moveTo(cx - h * 0.08f, cy)
            lineTo(cx - h * 0.01f, cy + h * 0.07f)
            lineTo(cx + h * 0.09f, cy - h * 0.07f)
        }
        drawPath(check, color = ForestGreen, style = Stroke(width = 8f, cap = StrokeCap.Round))
    }
}

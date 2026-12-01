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
import com.example.ui.theme.RiskRedAccent
import com.example.ui.theme.SoftSage
import com.example.ui.theme.WarmCream
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldDeep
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

        // Gentle glasses frames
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
 * 3D Smartphone, UPI QR Scanner & Protective Shield banner artwork.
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

        // Premium organic backdrop card gradient
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(SoftSage, WarmCream, WarmGoldSurface),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            cornerRadius = CornerRadius(48f, 48f)
        )

        // Decorative background aura circles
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

        // 3D Smartphone silhouette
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

        // Warm gold rupee coin floating nearby
        val coinX = w * 0.82f
        val coinY = h * 0.32f
        drawCircle(color = WarmGold, radius = 22f, center = Offset(coinX, coinY))
        drawCircle(color = PureWhite, radius = 22f, center = Offset(coinX, coinY), style = Stroke(width = 3f))

        // Warm gold sparkles
        drawCircle(color = WarmGold, radius = 8f, center = Offset(w * 0.88f, h * 0.65f))
        drawCircle(color = ForestGreen.copy(alpha = 0.5f), radius = 6f, center = Offset(w * 0.14f, h * 0.30f))
    }
}

/**
 * 3D Payment Card + Rupee Coin Financial Security Hero Illustration for Home Header.
 */
@Composable
fun FinancialSecurity3DHero(
    modifier: Modifier = Modifier,
    description: String = "3D Payment Card with Rupee Coins and Security Shield"
) {
    Canvas(
        modifier = modifier.semantics { contentDescription = description }
    ) {
        val w = size.width
        val h = size.height

        // Backdrop gradient
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(ForestGreen, DeepForestGreen)
            ),
            cornerRadius = CornerRadius(36f, 36f)
        )

        // Floating ambient rings
        drawCircle(
            color = PureWhite.copy(alpha = 0.08f),
            radius = h * 0.65f,
            center = Offset(w * 0.85f, h * 0.35f)
        )

        // 3D Credit/Debit Payment Card
        val cardW = w * 0.48f
        val cardH = h * 0.52f
        val cardLeft = w * 0.45f
        val cardTop = h * 0.24f
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(WarmGold, WarmGoldDeep),
                start = Offset(cardLeft, cardTop),
                end = Offset(cardLeft + cardW, cardTop + cardH)
            ),
            topLeft = Offset(cardLeft, cardTop),
            size = Size(cardW, cardH),
            cornerRadius = CornerRadius(20f, 20f)
        )
        // Floating Chip
        drawRoundRect(
            color = WarmCream,
            topLeft = Offset(cardLeft + cardW * 0.15f, cardTop + cardH * 0.25f),
            size = Size(cardW * 0.20f, cardH * 0.28f),
            cornerRadius = CornerRadius(6f, 6f)
        )

        // Protective Shield Badge in front of Card
        val sx = w * 0.32f
        val sy = h * 0.50f
        val sw = h * 0.45f
        val sh = h * 0.52f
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
            color = SoftSage
        )
        drawCircle(color = ForestGreen, radius = sw * 0.22f, center = Offset(sx, sy))
        val check = Path().apply {
            moveTo(sx - sw * 0.09f, sy + sw * 0.01f)
            lineTo(sx - sw * 0.01f, sy + sw * 0.08f)
            lineTo(sx + sw * 0.11f, sy - sw * 0.07f)
        }
        drawPath(check, color = PureWhite, style = Stroke(width = 8f, cap = StrokeCap.Round))
    }
}

/**
 * 3D Smartphone Scanning UPI QR Code Hero Illustration for Pay Guard.
 */
@Composable
fun UpiQrScannerHero(
    modifier: Modifier = Modifier,
    description: String = "3D Smartphone scanning UPI QR code illustration"
) {
    Canvas(
        modifier = modifier.semantics { contentDescription = description }
    ) {
        val w = size.width
        val h = size.height

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(ForestGreen, DeepForestGreen)
            ),
            cornerRadius = CornerRadius(36f, 36f)
        )

        // Floating QR Card on Left
        val qrLeft = w * 0.18f
        val qrTop = h * 0.20f
        val qrW = w * 0.32f
        val qrH = h * 0.60f
        drawRoundRect(
            color = PureWhite,
            topLeft = Offset(qrLeft, qrTop),
            size = Size(qrW, qrH),
            cornerRadius = CornerRadius(18f, 18f)
        )
        // QR Code Pattern blocks
        drawRoundRect(
            color = DeepForestGreen,
            topLeft = Offset(qrLeft + qrW * 0.15f, qrTop + qrH * 0.15f),
            size = Size(qrW * 0.32f, qrW * 0.32f),
            cornerRadius = CornerRadius(6f, 6f)
        )
        drawRoundRect(
            color = WarmGold,
            topLeft = Offset(qrLeft + qrW * 0.53f, qrTop + qrH * 0.15f),
            size = Size(qrW * 0.32f, qrW * 0.32f),
            cornerRadius = CornerRadius(6f, 6f)
        )
        drawRoundRect(
            color = ForestGreen,
            topLeft = Offset(qrLeft + qrW * 0.15f, qrTop + qrH * 0.53f),
            size = Size(qrW * 0.32f, qrW * 0.32f),
            cornerRadius = CornerRadius(6f, 6f)
        )

        // 3D Phone Scanner Overlay on Right
        val phoneLeft = w * 0.54f
        val phoneTop = h * 0.14f
        val phoneW = w * 0.30f
        val phoneH = h * 0.72f
        drawRoundRect(
            color = SoftSage,
            topLeft = Offset(phoneLeft, phoneTop),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(22f, 22f)
        )
        drawRoundRect(
            color = DeepForestGreen,
            topLeft = Offset(phoneLeft + 8f, phoneTop + 14f),
            size = Size(phoneW - 16f, phoneH - 28f),
            cornerRadius = CornerRadius(16f, 16f)
        )

        // Green Scan Beam line
        drawLine(
            color = WarmGold,
            start = Offset(phoneLeft + 12f, h * 0.50f),
            end = Offset(phoneLeft + phoneW - 12f, h * 0.50f),
            strokeWidth = 6f
        )
    }
}

/**
 * 3D Smartphone SMS Message Analyzer Hero Illustration.
 */
@Composable
fun MessageFraudAnalyzer3D(
    modifier: Modifier = Modifier,
    description: String = "3D SMS Message Fraud Analyzer illustration"
) {
    Canvas(
        modifier = modifier.semantics { contentDescription = description }
    ) {
        val w = size.width
        val h = size.height

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(SoftSage, WarmCream)
            ),
            cornerRadius = CornerRadius(36f, 36f)
        )

        // Smartphone with SMS Message Bubble
        val phoneLeft = w * 0.25f
        val phoneTop = h * 0.15f
        val phoneW = w * 0.50f
        val phoneH = h * 0.70f
        drawRoundRect(
            color = DeepForestGreen,
            topLeft = Offset(phoneLeft, phoneTop),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(24f, 24f)
        )
        drawRoundRect(
            color = PureWhite,
            topLeft = Offset(phoneLeft + 10f, phoneTop + 16f),
            size = Size(phoneW - 20f, phoneH - 32f),
            cornerRadius = CornerRadius(18f, 18f)
        )

        // Incoming message bubble
        drawRoundRect(
            color = WarmGoldSurface,
            topLeft = Offset(phoneLeft + 20f, phoneTop + 36f),
            size = Size(phoneW - 40f, phoneH * 0.45f),
            cornerRadius = CornerRadius(12f, 12f)
        )

        // Magnifying Lens Badge
        val magX = w * 0.70f
        val magY = h * 0.55f
        drawCircle(color = ForestGreen, radius = 28f, center = Offset(magX, magY))
        drawCircle(color = SoftSage, radius = 20f, center = Offset(magX, magY))
        drawLine(
            color = ForestGreen,
            start = Offset(magX + 14f, magY + 14f),
            end = Offset(magX + 30f, magY + 30f),
            strokeWidth = 8f,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Scam Gym practice medal & trophy banner illustration.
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
            cornerRadius = CornerRadius(36f, 36f)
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

/**
 * 3D Threat Radar Hero Illustration for Community Reputation Screen.
 */
@Composable
fun ReputationPatterns3D(
    modifier: Modifier = Modifier,
    description: String = "3D Threat Radar and Community Reports illustration"
) {
    Canvas(
        modifier = modifier.semantics { contentDescription = description }
    ) {
        val w = size.width
        val h = size.height

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(ForestGreen, DeepForestGreen)
            ),
            cornerRadius = CornerRadius(36f, 36f)
        )

        // Radar Dish Concentric Rings
        val rx = w * 0.75f
        val ry = h * 0.50f
        drawCircle(color = SoftSage.copy(alpha = 0.20f), radius = h * 0.38f, center = Offset(rx, ry))
        drawCircle(color = WarmGold.copy(alpha = 0.30f), radius = h * 0.26f, center = Offset(rx, ry))
        drawCircle(color = PureWhite, radius = 12f, center = Offset(rx, ry))

        // Radar Sweep Line
        drawLine(
            color = WarmGold,
            start = Offset(rx, ry),
            end = Offset(rx - h * 0.24f, ry - h * 0.18f),
            strokeWidth = 5f,
            cap = StrokeCap.Round
        )
    }
}

/**
 * 3D Emergency Helpline & Card Freeze Hero Illustration for AfterKit Screen.
 */
@Composable
fun EmergencyAfterKit3D(
    modifier: Modifier = Modifier,
    description: String = "3D Emergency Hotline and Card Freeze illustration"
) {
    Canvas(
        modifier = modifier.semantics { contentDescription = description }
    ) {
        val w = size.width
        val h = size.height

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(RiskRedAccent, DeepForestGreen)
            ),
            cornerRadius = CornerRadius(36f, 36f)
        )

        // Emergency Shield
        val sx = w * 0.78f
        val sy = h * 0.50f
        val sw = h * 0.50f
        val sh = h * 0.60f
        drawCircle(color = PureWhite.copy(alpha = 0.15f), radius = h * 0.40f, center = Offset(sx, sy))
        drawCircle(color = WarmGold, radius = h * 0.20f, center = Offset(sx, sy))
        val crossPath = Path().apply {
            moveTo(sx - 12f, sy)
            lineTo(sx + 12f, sy)
            moveTo(sx, sy - 12f)
            lineTo(sx, sy + 12f)
        }
        drawPath(crossPath, color = DeepForestGreen, style = Stroke(width = 8f, cap = StrokeCap.Round))
    }
}

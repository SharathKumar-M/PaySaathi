package com.example.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * PaySaathi "Soft Glass Luxury" Senior Fintech Brand Palette
 * STRICT ACCESSIBILITY RULE: NO BLACK (#000000 / Color.Black) ANYWHERE.
 */

// Brand Primary Tokens
val DeepTeal = Color(0xFF0F766E)           // Primary Brand Teal
val LightTealTint = Color(0xFFCCFBF1)      // Primary Light Tint
val PrimaryPressed = Color(0xFF0D645E)     // Primary Pressed State
val OnPrimaryWhite = Color(0xFFFFFFFF)     // White text/icons

// Brand Text Tokens
val DeepNavy = Color(0xFF1E293B)            // Primary Text (AAA Contrast)
val SecondarySlate = Color(0xFF475569)      // Secondary Text

// Brand Background & Surface Tokens
val WarmOffWhite = Color(0xFFF8FAFC)        // Screen Background
val PureWhite = Color(0xFFFFFFFF)           // Card Surface
val GlassPanelFill = Color(0xF2FFFFFF)      // Frosted Card Surface
val GlassPanelFallback = Color(0xEEFFFFFF)  // Fallback opaque
val GlassBorderTop = Color(0x600F766E)       // Top border
val GlassBorderColor = Color(0x300F766E)     // Soft Teal Border

// Status & Verdict Tokens (Light Tint + Strong Text + Icon)
val VerdictSafeGreen = Color(0xFF15803D)
val VerdictSafeContainer = Color(0xFFDCFCE7)

val VerdictCautionAmber = Color(0xFFB45309)
val VerdictCautionContainer = Color(0xFFFEF3C7)

val VerdictDangerRed = Color(0xFFB91C1C)
val VerdictDangerContainer = Color(0xFFFEE2E2)

// Soft Shadow Tint (NO BLACK SHADOWS)
val SoftDuskShadow = Color(0x200F766E)

// Gradient & Background Tokens
val SkyBlueTop = Color(0xFFE2F1F0)
val LavenderMid1 = Color(0xFFE6F3F2)
val PeachMid2 = Color(0xFFF1F7F6)
val CreamBottom = WarmOffWhite
val GlowPeachBlob = Color(0xFFCCFBF1)
val GlowWhiteBlob = Color(0xFFFFFFFF)
val AccentGlow = Color(0xFF0F766E)

// Backward Compatibility Aliases for App Theme
val DeepDuskBlue = DeepTeal
val TextPrimary = DeepNavy
val TextSecondary = SecondarySlate
val SkyTint = LightTealTint
val PeachTint = Color(0xFFFEF3C7)
val PearlWhite = WarmOffWhite

val SuccessGreen = VerdictSafeGreen
val SuccessGreenContainer = VerdictSafeContainer
val WarningAmber = VerdictCautionAmber
val WarningAmberContainer = VerdictCautionContainer
val DangerRed = VerdictDangerRed
val DangerRedContainer = VerdictDangerContainer
val DangerRedOnContainer = VerdictDangerRed

val RiskGreenContainer = VerdictSafeContainer
val RiskGreenOnContainer = VerdictSafeGreen
val RiskGreenAccent = VerdictSafeGreen

val RiskAmberContainer = VerdictCautionContainer
val RiskAmberOnContainer = VerdictCautionAmber
val RiskAmberAccent = VerdictCautionAmber

val RiskRedContainer = VerdictDangerContainer
val RiskRedOnContainer = VerdictDangerRed
val RiskRedAccent = VerdictDangerRed

val ForestGreen = DeepTeal
val DeepForestGreen = DeepNavy
val WarmCream = WarmOffWhite
val WarmCreamElevated = PureWhite
val SoftSage = LightTealTint
val SoftSageMuted = SecondarySlate
val WarmGold = VerdictCautionAmber
val WarmGoldDeep = DeepTeal
val WarmGoldSurface = VerdictCautionContainer
val InkDark = DeepNavy
val InkMuted = SecondarySlate
val SoftOutline = GlassBorderColor
val Sand = LightTealTint
val Taupe = SecondarySlate
val CharcoalAction = DeepTeal
val SoftGreen = VerdictSafeGreen
val SoftRed = VerdictDangerRed

package com.example.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * "DUSK GLASS" Theme Color Tokens - Senior Accessibility First
 * NO BLACK (#000000 / Color.Black) ANYWHERE.
 */

// Specified Primary Palette Tokens
val DeepDuskBlue = Color(0xFF25496E)       // Primary (replaces black)
val PrimaryPressed = Color(0xFF1D3A59)      // Primary pressed
val OnPrimaryWhite = Color(0xFFFFFFFF)      // White text/icons
val TextPrimary = Color(0xFF27415F)         // Strong contrast text on glass (WCAG AAA)
val TextSecondary = Color(0xFF4A5F7A)       // Secondary contrast text
val AccentGlow = Color(0xFFF4A98A)          // Peach accent glow (decor only)

// Soft Tints for Icon Circles & Selection Pills
val SkyTint = Color(0xFFDCE8F4)             // Sky blue icon background
val PeachTint = Color(0xFFFBE3D6)           // Peach icon background

// Status Indicators (Clear, readable, with icon + label)
val SuccessGreen = Color(0xFF2E7D4F)        // Success state
val SuccessGreenContainer = Color(0xFFE5EFE7)
val WarningAmber = Color(0xFFB26A00)        // Warning state
val WarningAmberContainer = Color(0xFFF7F1E8)
val DangerRed = Color(0xFFB3402F)           // Danger state
val DangerRedContainer = Color(0xFFF8EBEA)
val DangerRedOnContainer = Color(0xFF4F221E)

// Background Sky-to-Cream Gradient Colors
val SkyBlueTop = Color(0xFF9DBEDD)
val LavenderMid1 = Color(0xFFCDBFE0)
val PeachMid2 = Color(0xFFF4CDB8)
val CreamBottom = Color(0xFFFCEBDD)

// Glow Blob Decor Tints
val GlowPeachBlob = Color(0xFFF6B9A0)
val GlowWhiteBlob = Color(0xFFFFFFFF)

// Soft Glass Panel & Border Tokens
val GlassPanelFill = Color(0xDCFAF7F2)       // White alpha ~0.86 frosted fill
val GlassPanelFallback = Color(0xEEFAF7F2)   // Fallback opaque pearl white
val GlassBorderTop = Color(0x90FFFFFF)       // Brighter top border
val GlassBorderColor = Color(0x60FFFFFF)      // Soft white border

// Blue-Grey Soft Shadow Tint (NO BLACK SHADOWS)
val SoftDuskShadow = Color(0x285C6F8F)

// Backward Compatible Mappings
val ForestGreen = DeepDuskBlue
val DeepForestGreen = TextPrimary
val WarmCream = CreamBottom
val WarmCreamElevated = Color(0xFFFAF7F2)
val SoftSage = SkyTint
val SoftSageMuted = TextSecondary
val WarmGold = AccentGlow
val WarmGoldDeep = DeepDuskBlue
val WarmGoldSurface = PeachTint
val PureWhite = OnPrimaryWhite
val InkDark = TextPrimary
val InkMuted = TextSecondary
val SoftOutline = SkyTint
val PearlWhite = Color(0xFFFAF7F2)
val Sand = SkyTint
val Taupe = TextSecondary
val CharcoalAction = DeepDuskBlue
val SoftGreen = SuccessGreen
val SoftRed = DangerRed

val RiskGreenContainer = SuccessGreenContainer
val RiskGreenOnContainer = SuccessGreen
val RiskGreenAccent = SuccessGreen

val RiskAmberContainer = WarningAmberContainer
val RiskAmberOnContainer = WarningAmber
val RiskAmberAccent = WarningAmber

val RiskRedContainer = DangerRedContainer
val RiskRedOnContainer = DangerRed
val RiskRedAccent = DangerRed

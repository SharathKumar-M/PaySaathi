package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.i18n.PaySaathiStrings
import com.example.ui.components.AppBackground
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.components.GlassSurface
import com.example.ui.components.SaathiAvatarIllustration
import com.example.ui.theme.DeepDuskBlue
import com.example.ui.theme.GlassBorderColor
import com.example.ui.theme.OnPrimaryWhite
import com.example.ui.theme.PeachTint
import com.example.ui.theme.PearlWhite
import com.example.ui.theme.SkyTint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private enum class SetupStep {
    CREATE_PIN,
    CONFIRM_PIN,
    BIOMETRIC_OFFER
}

@Composable
fun AppPinSetupScreen(
    strings: PaySaathiStrings,
    canUseBiometric: Boolean,
    onSavePin: (pin: String) -> Unit,
    onEnableBiometric: (enabled: Boolean) -> Unit,
    onSetupComplete: () -> Unit
) {
    var step by remember { mutableStateOf(SetupStep.CREATE_PIN) }
    var createdPin by remember { mutableStateOf("") }
    var candidatePin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun handleDigit(digit: String) {
        errorMessage = null
        if (step == SetupStep.CREATE_PIN) {
            if (candidatePin.length < 4) {
                candidatePin += digit
                if (candidatePin.length == 4) {
                    createdPin = candidatePin
                    candidatePin = ""
                    step = SetupStep.CONFIRM_PIN
                }
            }
        } else if (step == SetupStep.CONFIRM_PIN) {
            if (confirmPin.length < 4) {
                confirmPin += digit
                if (confirmPin.length == 4) {
                    if (confirmPin == createdPin) {
                        onSavePin(createdPin)
                        if (canUseBiometric) {
                            step = SetupStep.BIOMETRIC_OFFER
                        } else {
                            onSetupComplete()
                        }
                    } else {
                        errorMessage = "App PINs do not match. Please try entering your PIN again."
                        confirmPin = ""
                        candidatePin = ""
                        step = SetupStep.CREATE_PIN
                    }
                }
            }
        }
    }

    fun handleBackspace() {
        errorMessage = null
        if (step == SetupStep.CREATE_PIN) {
            if (candidatePin.isNotEmpty()) {
                candidatePin = candidatePin.dropLast(1)
            }
        } else if (step == SetupStep.CONFIRM_PIN) {
            if (confirmPin.isNotEmpty()) {
                confirmPin = confirmPin.dropLast(1)
            }
        }
    }

    AppBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                SaathiAvatarIllustration(size = 68.dp, description = "PaySaathi shield")

                when (step) {
                    SetupStep.CREATE_PIN -> {
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(28.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = "Create 4-Digit App PIN",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = strings.appPinNotUpiNotice,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center
                                )

                                if (!errorMessage.isNullOrBlank()) {
                                    FriendlyErrorCard(message = errorMessage!!)
                                }

                                PinDotsRow(pinLength = candidatePin.length)

                                KeypadGrid(
                                    onDigit = ::handleDigit,
                                    onBackspace = ::handleBackspace
                                )
                            }
                        }
                    }

                    SetupStep.CONFIRM_PIN -> {
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(28.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = "Confirm 4-Digit App PIN",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Re-enter your 4-digit App PIN to confirm.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center
                                )

                                if (!errorMessage.isNullOrBlank()) {
                                    FriendlyErrorCard(message = errorMessage!!)
                                }

                                PinDotsRow(pinLength = confirmPin.length)

                                KeypadGrid(
                                    onDigit = ::handleDigit,
                                    onBackspace = ::handleBackspace
                                )
                            }
                        }
                    }

                    SetupStep.BIOMETRIC_OFFER -> {
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(28.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = SkyTint,
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Fingerprint,
                                            contentDescription = null,
                                            tint = DeepDuskBlue,
                                            modifier = Modifier.size(36.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = "Enable Fingerprint / Face Unlock?",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )

                                Text(
                                    text = "Use your device Fingerprint or Face recognition for instant, secure access to PaySaathi.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center
                                )

                                Button(
                                    onClick = {
                                        onEnableBiometric(true)
                                        onSetupComplete()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 58.dp)
                                        .testTag("enable_biometric_button"),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = DeepDuskBlue)
                                ) {
                                    Icon(Icons.Default.Fingerprint, contentDescription = null, tint = OnPrimaryWhite)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Enable Biometric Unlock",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = OnPrimaryWhite
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        onEnableBiometric(false)
                                        onSetupComplete()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .testTag("skip_biometric_button"),
                                    shape = CircleShape,
                                    border = BorderStroke(1.5.dp, DeepDuskBlue)
                                ) {
                                    Text(
                                        text = "Skip for Now",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = DeepDuskBlue
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinDotsRow(pinLength: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 8.dp)
    ) {
        repeat(4) { index ->
            val filled = index < pinLength
            Surface(
                modifier = Modifier.size(24.dp),
                shape = CircleShape,
                color = if (filled) DeepDuskBlue else PearlWhite,
                border = BorderStroke(2.dp, DeepDuskBlue)
            ) {}
        }
    }
}

@Composable
private fun KeypadGrid(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit
) {
    val digits = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("", "0", "<")
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(top = 8.dp)
    ) {
        digits.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEach { key ->
                    when (key) {
                        "" -> Spacer(Modifier.size(68.dp))
                        "<" -> {
                            Surface(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clickable(onClick = onBackspace)
                                    .testTag("pin_keypad_backspace"),
                                shape = CircleShape,
                                color = PeachTint,
                                border = BorderStroke(1.dp, GlassBorderColor)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                                        contentDescription = "Backspace",
                                        tint = DeepDuskBlue,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }
                        else -> {
                            Surface(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clickable { onDigit(key) }
                                    .testTag("pin_keypad_$key"),
                                shape = CircleShape,
                                color = SkyTint,
                                border = BorderStroke(1.dp, GlassBorderColor)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = key,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = DeepDuskBlue,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

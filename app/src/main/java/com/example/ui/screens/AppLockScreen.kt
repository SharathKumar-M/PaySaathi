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
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.i18n.PaySaathiStrings
import com.example.core.security.AppLockSettings
import com.example.core.security.PinVerificationResult
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.components.SaathiAvatarIllustration
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftSage
import com.example.ui.theme.WarmCream
import com.example.ui.theme.WarmGold
import kotlinx.coroutines.delay

@Composable
fun AppLockScreen(
    strings: PaySaathiStrings,
    lockSettings: AppLockSettings,
    canUseBiometric: Boolean,
    initialLockoutSeconds: Long,
    onVerifyPin: (String) -> PinVerificationResult,
    onRequestBiometric: (onError: (String) -> Unit) -> Unit,
    onUnlocked: () -> Unit,
    onSignOut: () -> Unit
) {
    var enteredPin by remember { mutableStateOf("") }
    var lockoutSeconds by remember(initialLockoutSeconds) { mutableLongStateOf(initialLockoutSeconds.coerceAtLeast(0L)) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0L) {
            delay(1000L)
            lockoutSeconds = (lockoutSeconds - 1L).coerceAtLeast(0L)
            if (lockoutSeconds == 0L) {
                errorMessage = null
            }
        }
    }

    LaunchedEffect(lockSettings.biometricEnabled, canUseBiometric) {
        if (lockSettings.biometricEnabled && canUseBiometric) {
            onRequestBiometric { msg -> errorMessage = msg }
        }
    }

    val isLockedOut = lockoutSeconds > 0L

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmCream)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            SaathiAvatarIllustration(size = 68.dp, description = "PaySaathi lock shield")

            Text(
                text = strings.unlockAppTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = ForestGreen,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Text(
                text = strings.unlockAppSubtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (isLockedOut) {
                val mins = lockoutSeconds / 60L
                val secs = lockoutSeconds % 60L
                val formatted = if (mins > 0L) "${mins}m ${secs}s" else "${secs}s"
                FriendlyErrorCard(
                    message = "Too many incorrect App PIN attempts. Please wait $formatted before trying again, unlock with Biometric, or Sign Out to verify via SMS OTP."
                )
            } else if (!errorMessage.isNullOrBlank()) {
                FriendlyErrorCard(message = errorMessage!!)
            }

            if (lockSettings.pinEnabled) {
                // 4-digit PIN dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 6.dp)
                ) {
                    repeat(4) { index ->
                        val filled = index < enteredPin.length
                        Surface(
                            modifier = Modifier.size(22.dp),
                            shape = CircleShape,
                            color = if (filled) ForestGreen else PureWhite,
                            border = BorderStroke(2.dp, ForestGreen)
                        ) {}
                    }
                }

                // Large senior-friendly numeric keypad (disabled during brute-force cooldown)
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("", "0", "DEL")
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.alpha(if (isLockedOut) 0.45f else 1f)
                ) {
                    rows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            row.forEach { key ->
                                when (key) {
                                    "" -> Spacer(Modifier.size(68.dp))
                                    "DEL" -> {
                                        Surface(
                                            shape = CircleShape,
                                            color = SoftSage,
                                            modifier = Modifier
                                                .size(68.dp)
                                                .clip(CircleShape)
                                                .clickable(enabled = !isLockedOut) {
                                                    if (enteredPin.isNotEmpty()) {
                                                        enteredPin = enteredPin.dropLast(1)
                                                        errorMessage = null
                                                    }
                                                }
                                                .testTag("applock_key_del")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                    contentDescription = "Delete digit",
                                                    tint = ForestGreen
                                                )
                                            }
                                        }
                                    }
                                    else -> {
                                        Surface(
                                            shape = CircleShape,
                                            color = PureWhite,
                                            border = BorderStroke(1.5.dp, SoftSage),
                                            modifier = Modifier
                                                .size(68.dp)
                                                .clip(CircleShape)
                                                .clickable(enabled = !isLockedOut) {
                                                    if (enteredPin.length < 4) {
                                                        val next = enteredPin + key
                                                        enteredPin = next
                                                        errorMessage = null
                                                        if (next.length == 4) {
                                                            when (val outcome = onVerifyPin(next)) {
                                                                is PinVerificationResult.Success -> onUnlocked()
                                                                is PinVerificationResult.Incorrect -> {
                                                                    errorMessage = "Incorrect App PIN. ${outcome.attemptsRemainingBeforeCooldown} attempt(s) before cooldown."
                                                                    enteredPin = ""
                                                                }
                                                                is PinVerificationResult.LockedOut -> {
                                                                    lockoutSeconds = outcome.remainingSeconds
                                                                    errorMessage = null
                                                                    enteredPin = ""
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                .testTag("applock_key_$key")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = key,
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    color = ForestGreen,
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

            if (lockSettings.biometricEnabled && canUseBiometric) {
                Button(
                    onClick = {
                        errorMessage = null
                        onRequestBiometric { msg -> errorMessage = msg }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("applock_biometric_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestGreen,
                        contentColor = PureWhite
                    )
                ) {
                    Icon(Icons.Default.Fingerprint, contentDescription = null, tint = WarmGold)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = strings.unlockWithBiometric,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            TextButton(
                onClick = onSignOut,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("applock_sign_out_button")
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = ForestGreen)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = strings.signOutButton,
                    style = MaterialTheme.typography.titleSmall,
                    color = ForestGreen
                )
            }
        }
    }
}

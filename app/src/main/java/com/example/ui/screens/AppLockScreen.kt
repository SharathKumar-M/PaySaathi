package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.i18n.PaySaathiStrings
import com.example.core.security.AppLockSettings
import com.example.core.security.PinVerificationResult
import kotlinx.coroutines.delay
import com.example.ui.components.AppBackground
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.components.GlassSurface
import com.example.ui.components.SaathiAvatarIllustration
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepDuskBlue
import com.example.ui.theme.GlassBorderColor
import com.example.ui.theme.OnPrimaryWhite
import com.example.ui.theme.PeachTint
import com.example.ui.theme.PearlWhite
import com.example.ui.theme.SkyTint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AppLockScreen(
    strings: PaySaathiStrings,
    lockSettings: AppLockSettings,
    canUseSystemLock: Boolean,
    initialLockoutSeconds: Long,
    onVerifyPin: (String) -> PinVerificationResult,
    onRequestSystemUnlock: (onError: (String) -> Unit) -> Unit,
    onUnlocked: () -> Unit,
    onSignOut: () -> Unit
) {
    var showPinFallback by remember { mutableStateOf(!canUseSystemLock && lockSettings.pinEnabled) }
    var enteredPin by remember { mutableStateOf("") }
    var lockoutSeconds by remember(initialLockoutSeconds) { mutableLongStateOf(initialLockoutSeconds.coerceAtLeast(0L)) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Auto-launch native Android system unlock prompt on screen load if system lock is available
    LaunchedEffect(canUseSystemLock) {
        if (canUseSystemLock) {
            onRequestSystemUnlock { msg -> errorMessage = msg }
        }
    }

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0L) {
            delay(1000L)
            lockoutSeconds = (lockoutSeconds - 1L).coerceAtLeast(0L)
            if (lockoutSeconds == 0L) {
                errorMessage = null
            }
        }
    }

    val isLockedOut = lockoutSeconds > 0L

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
                SaathiAvatarIllustration(size = 68.dp, description = "PaySaathi lock shield")

                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = strings.unlockAppTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = if (canUseSystemLock) "Unlock using your phone's fingerprint, face, or device pattern." else strings.unlockAppSubtitle,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )

                        if (isLockedOut) {
                            val mins = lockoutSeconds / 60L
                            val secs = lockoutSeconds % 60L
                            val formatted = if (mins > 0L) "${mins}m ${secs}s" else "${secs}s"
                            FriendlyErrorCard(
                                message = "Too many incorrect attempts. Please wait $formatted or unlock with your system fingerprint/pattern."
                            )
                        } else if (!errorMessage.isNullOrBlank()) {
                            FriendlyErrorCard(message = errorMessage!!)
                        }

                        if (canUseSystemLock && !showPinFallback) {
                            // Primary Native System Unlock Button
                            Button(
                                onClick = {
                                    errorMessage = null
                                    onRequestSystemUnlock { msg -> errorMessage = msg }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 58.dp)
                                    .testTag("system_unlock_button"),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = DeepDuskBlue)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Fingerprint,
                                    contentDescription = null,
                                    tint = OnPrimaryWhite,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Unlock with Fingerprint / Pattern",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = OnPrimaryWhite
                                )
                            }

                            if (lockSettings.pinEnabled) {
                                OutlinedButton(
                                    onClick = { showPinFallback = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .testTag("use_pin_fallback_button"),
                                    shape = CircleShape,
                                    border = BorderStroke(1.5.dp, DeepDuskBlue)
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = DeepDuskBlue)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Use App PIN Instead",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = DeepDuskBlue
                                    )
                                }
                            }
                        }

                        if (showPinFallback && lockSettings.pinEnabled) {
                            // Secondary App PIN Dots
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
                                        color = if (filled) DeepDuskBlue else PearlWhite,
                                        border = BorderStroke(2.dp, DeepDuskBlue)
                                    ) {}
                                }
                            }

                            // Numeric Keypad
                            val rows = listOf(
                                listOf("1", "2", "3"),
                                listOf("4", "5", "6"),
                                listOf("7", "8", "9"),
                                listOf("", "0", "DEL")
                            )
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.alpha(if (isLockedOut) 0.45f else 1f)
                            ) {
                                rows.forEach { row ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        row.forEach { key ->
                                            when (key) {
                                                "" -> Spacer(Modifier.size(68.dp))
                                                "DEL" -> {
                                                    Surface(
                                                        modifier = Modifier
                                                            .size(68.dp)
                                                            .clickable(enabled = !isLockedOut && enteredPin.isNotEmpty()) {
                                                                if (enteredPin.isNotEmpty()) {
                                                                    enteredPin = enteredPin.dropLast(1)
                                                                    errorMessage = null
                                                                }
                                                            }
                                                            .testTag("app_lock_keypad_del"),
                                                        shape = CircleShape,
                                                        color = PeachTint,
                                                        border = BorderStroke(1.dp, GlassBorderColor)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                                contentDescription = "Delete",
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
                                                            .clickable(enabled = !isLockedOut && enteredPin.length < 4) {
                                                                if (enteredPin.length < 4) {
                                                                    enteredPin += key
                                                                    errorMessage = null
                                                                    if (enteredPin.length == 4) {
                                                                        when (val res = onVerifyPin(enteredPin)) {
                                                                            is PinVerificationResult.Success -> {
                                                                                onUnlocked()
                                                                            }
                                                                            is PinVerificationResult.Incorrect -> {
                                                                                enteredPin = ""
                                                                                errorMessage = "Incorrect App PIN (${res.attemptsRemainingBeforeCooldown} attempts left)."
                                                                            }
                                                                            is PinVerificationResult.LockedOut -> {
                                                                                enteredPin = ""
                                                                                lockoutSeconds = res.remainingSeconds
                                                                                errorMessage = "Too many failed attempts. Locked out for ${res.remainingSeconds}s."
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                            .testTag("app_lock_keypad_$key"),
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

                            if (canUseSystemLock) {
                                TextButton(
                                    onClick = { showPinFallback = false },
                                    modifier = Modifier.padding(top = 8.dp)
                                ) {
                                    Text(
                                        text = "Back to Fingerprint / Pattern Unlock",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = DeepDuskBlue,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("app_lock_sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = strings.signOutButton,
                        tint = DangerRed,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = strings.signOutButton,
                        style = MaterialTheme.typography.labelLarge,
                        color = DangerRed,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

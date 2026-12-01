package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.PaySaathiStrings
import com.example.core.i18n.TextSizeOption
import com.example.core.security.AppLockSettings
import com.example.core.security.BiometricUnlockHelper
import com.example.data.preferences.UserAccessibilityPrefs
import com.example.ui.components.AppBackground
import com.example.ui.components.GlassSurface
import com.example.ui.components.LanguagePillRow
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepDuskBlue
import com.example.ui.theme.OnPrimaryWhite
import com.example.ui.theme.PeachTint
import com.example.ui.theme.PearlWhite
import com.example.ui.theme.SkyTint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    userName: String,
    userPhoneE164: String,
    strings: PaySaathiStrings,
    prefs: UserAccessibilityPrefs,
    appLockSettings: AppLockSettings,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTextSize: (TextSizeOption) -> Unit,
    onToggleAutoRead: (Boolean) -> Unit,
    onToggleSlowVoice: (Boolean) -> Unit,
    onSaveBackendUrl: (String) -> Unit,
    onEnableAppPin: (String) -> Unit,
    onDisableAppPin: () -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val biometricAvailable = remember(context) { BiometricUnlockHelper.isBiometricAvailable(context) }

    var backendUrlDraft by remember(prefs.fastApiBaseUrl) { mutableStateOf(prefs.fastApiBaseUrl) }
    var urlSavedNotice by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }

    AppBackground {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    Text(
                        text = strings.settingsTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Account Profile Card
                item {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = SkyTint,
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = DeepDuskBlue, modifier = Modifier.size(28.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = userName.ifBlank { "PaySaathi Member" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                if (userPhoneE164.isNotBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Phone,
                                            contentDescription = null,
                                            tint = DeepDuskBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = userPhoneE164,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = DeepDuskBlue,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // App Security Card
                item {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = DeepDuskBlue, modifier = Modifier.size(28.dp))
                                Text(
                                    text = strings.appSecurityTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = strings.appSecuritySubtitle,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextSecondary
                            )

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = PeachTint
                            ) {
                                Text(
                                    text = strings.appPinNotUpiNotice,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { showPinDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 56.dp)
                                        .testTag("settings_set_app_pin_button"),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = DeepDuskBlue)
                                ) {
                                    Text(
                                        if (appLockSettings.pinEnabled) strings.changeAppPinButton else strings.setAppPinButton,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = OnPrimaryWhite
                                    )
                                }
                                if (appLockSettings.pinEnabled) {
                                    OutlinedButton(
                                        onClick = onDisableAppPin,
                                        modifier = Modifier
                                            .heightIn(min = 56.dp)
                                            .testTag("settings_remove_app_pin_button"),
                                        shape = CircleShape,
                                        border = BorderStroke(1.5.dp, DangerRed)
                                    ) {
                                        Text(strings.disableAppPinButton, color = DangerRed, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Fingerprint, contentDescription = null, tint = DeepDuskBlue, modifier = Modifier.size(28.dp))
                                    Column {
                                        Text(
                                            text = strings.biometricUnlockLabel,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (!biometricAvailable) {
                                            Text(
                                                text = strings.biometricUnavailableNotice,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                }
                                Switch(
                                    checked = appLockSettings.biometricEnabled && biometricAvailable,
                                    enabled = biometricAvailable,
                                    onCheckedChange = onToggleBiometric,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = OnPrimaryWhite,
                                        checkedTrackColor = DeepDuskBlue
                                    ),
                                    modifier = Modifier.testTag("settings_biometric_switch")
                                )
                            }
                        }
                    }
                }

                // Language Card
                item {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = strings.chooseLanguage,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            LanguagePillRow(
                                selected = prefs.language,
                                onSelect = onSelectLanguage
                            )
                        }
                    }
                }

                // Senior Text Size & Voice Accessibility Card
                item {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = strings.textSizeLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TextSizeOption.entries.forEach { option ->
                                        val isSelected = prefs.textSize == option
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { onSelectTextSize(option) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 52.dp)
                                                .testTag("text_size_${option.name.lowercase()}"),
                                            shape = CircleShape,
                                            label = {
                                                Text(
                                                    text = option.name,
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = DeepDuskBlue,
                                                selectedLabelColor = OnPrimaryWhite
                                            )
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.autoReadLabel,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Switch(
                                    checked = prefs.autoReadSaathi,
                                    onCheckedChange = onToggleAutoRead,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = OnPrimaryWhite,
                                        checkedTrackColor = DeepDuskBlue
                                    ),
                                    modifier = Modifier.testTag("settings_auto_read_switch")
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.slowVoiceLabel,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Switch(
                                    checked = prefs.slowVoice,
                                    onCheckedChange = onToggleSlowVoice,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = OnPrimaryWhite,
                                        checkedTrackColor = DeepDuskBlue
                                    ),
                                    modifier = Modifier.testTag("settings_slow_voice_switch")
                                )
                            }
                        }
                    }
                }

                // FastAPI Backend Server Config Card
                item {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Cloud, contentDescription = null, tint = DeepDuskBlue, modifier = Modifier.size(28.dp))
                                Text(
                                    text = strings.serverConnectionTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedTextField(
                                value = backendUrlDraft,
                                onValueChange = {
                                    backendUrlDraft = it
                                    urlSavedNotice = false
                                },
                                placeholder = { Text(strings.backendUrlHint, style = MaterialTheme.typography.bodyLarge) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_backend_url_input")
                            )
                            OutlinedButton(
                                onClick = {
                                    onSaveBackendUrl(backendUrlDraft)
                                    urlSavedNotice = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .testTag("settings_save_backend_url_button"),
                                shape = CircleShape,
                                border = BorderStroke(1.5.dp, DeepDuskBlue)
                            ) {
                                Text(
                                    if (urlSavedNotice) "Server URL Saved" else "Save Server URL",
                                    color = DeepDuskBlue,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }

                // Sign Out Button
                item {
                    Button(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .testTag("settings_sign_out_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = strings.signOutButton,
                            tint = OnPrimaryWhite,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = strings.signOutButton,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = OnPrimaryWhite
                        )
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showPinDialog) {
        SetAppPinDialog(
            strings = strings,
            onDismiss = { showPinDialog = false },
            onConfirmPin = { pin ->
                onEnableAppPin(pin)
                showPinDialog = false
            }
        )
    }
}

@Composable
private fun SetAppPinDialog(
    strings: PaySaathiStrings,
    onDismiss: () -> Unit,
    onConfirmPin: (String) -> Unit
) {
    var pinText by remember { mutableStateOf("") }
    var pinConfirmText by remember { mutableStateOf("") }
    var dialogError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Set 4-Digit App PIN",
                style = MaterialTheme.typography.titleLarge,
                color = DeepDuskBlue,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.appPinNotUpiNotice,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = pinText,
                    onValueChange = { input ->
                        pinText = input.filter { it.isDigit() }.take(4)
                        dialogError = null
                    },
                    label = { Text(strings.enterFourDigitAppPin, style = MaterialTheme.typography.bodyLarge) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pinConfirmText,
                    onValueChange = { input ->
                        pinConfirmText = input.filter { it.isDigit() }.take(4)
                        dialogError = null
                    },
                    label = { Text("Confirm 4-Digit App PIN", style = MaterialTheme.typography.bodyLarge) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!dialogError.isNullOrBlank()) {
                    Text(
                        text = dialogError!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (pinText.length != 4) {
                        dialogError = "App PIN must be exactly 4 digits."
                    } else if (pinText != pinConfirmText) {
                        dialogError = "App PINs do not match."
                    } else {
                        onConfirmPin(pinText)
                    }
                },
                enabled = pinText.length == 4 && pinConfirmText.length == 4,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = DeepDuskBlue)
            ) {
                Text("Save PIN", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, color = OnPrimaryWhite)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge)
            }
        },
        containerColor = PearlWhite,
        shape = RoundedCornerShape(28.dp)
    )
}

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.ui.components.LanguagePillRow
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RiskRedAccent
import com.example.ui.theme.SoftSage
import com.example.ui.theme.WarmGoldSurface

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

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = ForestGreen,
                    fontWeight = FontWeight.Bold
                )
            }

            // Account Profile Card (Verified Phone Number)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SoftSage)
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = ForestGreen)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userName.ifBlank { "PaySaathi Member" },
                                style = MaterialTheme.typography.titleLarge,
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
                                        tint = ForestGreen
                                    )
                                    Text(
                                        text = userPhoneE164,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = ForestGreen,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // App Security Card (Optional 4-Digit App PIN + Biometric Unlock)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SoftSage)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = ForestGreen)
                            Text(
                                text = strings.appSecurityTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = ForestGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = strings.appSecuritySubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = WarmGoldSurface
                        ) {
                            Text(
                                text = strings.appPinNotUpiNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(12.dp)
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
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_set_app_pin_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                            ) {
                                Text(
                                    if (appLockSettings.pinEnabled) strings.changeAppPinButton else strings.setAppPinButton
                                )
                            }
                            if (appLockSettings.pinEnabled) {
                                OutlinedButton(
                                    onClick = onDisableAppPin,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_remove_app_pin_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, RiskRedAccent)
                                ) {
                                    Text(strings.disableAppPinButton, color = RiskRedAccent)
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
                                Icon(Icons.Default.Fingerprint, contentDescription = null, tint = ForestGreen)
                                Column {
                                    Text(
                                        text = strings.biometricUnlockLabel,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    if (!biometricAvailable) {
                                        Text(
                                            text = strings.biometricUnavailableNotice,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Switch(
                                checked = appLockSettings.biometricEnabled && biometricAvailable,
                                enabled = biometricAvailable,
                                onCheckedChange = onToggleBiometric,
                                colors = SwitchDefaults.colors(checkedTrackColor = ForestGreen),
                                modifier = Modifier.testTag("settings_biometric_switch")
                            )
                        }
                    }
                }
            }

            // Language Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SoftSage)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = strings.chooseLanguage,
                            style = MaterialTheme.typography.titleMedium,
                            color = ForestGreen,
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
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SoftSage)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = strings.textSizeLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = ForestGreen,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                TextSizeOption.NORMAL to "Normal",
                                TextSizeOption.LARGE to "Large",
                                TextSizeOption.EXTRA_LARGE to "Extra Large"
                            ).forEach { (option, label) ->
                                FilterChip(
                                    selected = prefs.textSize == option,
                                    onClick = { onSelectTextSize(option) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("settings_text_size_${option.code}"),
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ForestGreen,
                                        selectedLabelColor = PureWhite
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.autoReadLabel,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = prefs.autoReadSaathi,
                                onCheckedChange = onToggleAutoRead,
                                colors = SwitchDefaults.colors(checkedTrackColor = ForestGreen),
                                modifier = Modifier.testTag("settings_auto_read_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.slowVoiceLabel,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = prefs.slowVoice,
                                onCheckedChange = onToggleSlowVoice,
                                colors = SwitchDefaults.colors(checkedTrackColor = ForestGreen),
                                modifier = Modifier.testTag("settings_slow_voice_switch")
                            )
                        }
                    }
                }
            }

            // FastAPI + PostgreSQL Backend Configuration Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SoftSage)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Cloud, contentDescription = null, tint = ForestGreen)
                            Text(
                                text = strings.backendUrlLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = ForestGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "PaySaathi uses FastAPI + PostgreSQL as its single source of truth for Phone OTP login, fraud risk checks, reputation records, and reports. Use http://10.0.2.2:8000/ on Android Emulator or your HTTPS URL on a physical device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = backendUrlDraft,
                            onValueChange = {
                                backendUrlDraft = it
                                urlSavedNotice = false
                            },
                            placeholder = { Text(strings.backendUrlHint) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_backend_url_input"),
                            shape = RoundedCornerShape(16.dp)
                        )
                        Button(
                            onClick = {
                                onSaveBackendUrl(backendUrlDraft)
                                urlSavedNotice = true
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("settings_save_url_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                        ) {
                            Text(if (urlSavedNotice) "Saved" else "Save Server URL")
                        }
                    }
                }
            }

            // Sign Out Button
            item {
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("settings_sign_out_button"),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, RiskRedAccent)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = RiskRedAccent)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = strings.signOutButton,
                        style = MaterialTheme.typography.titleMedium,
                        color = RiskRedAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showPinDialog) {
        SetAppPinDialog(
            strings = strings,
            onDismiss = { showPinDialog = false },
            onSavePin = { pin ->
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
    onSavePin: (String) -> Unit
) {
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.appPinLabel,
                color = ForestGreen,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = strings.appPinNotUpiNotice,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = pin1,
                    onValueChange = {
                        pin1 = it.filter { ch -> ch.isDigit() }.take(4)
                        error = null
                    },
                    label = { Text("Enter 4-digit App PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.testTag("dialog_app_pin_input")
                )
                OutlinedTextField(
                    value = pin2,
                    onValueChange = {
                        pin2 = it.filter { ch -> ch.isDigit() }.take(4)
                        error = null
                    },
                    label = { Text("Confirm 4-digit App PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.testTag("dialog_app_pin_confirm")
                )
                if (!error.isNullOrBlank()) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = RiskRedAccent
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        pin1.length != 4 -> error = "Please enter exactly 4 digits."
                        pin1 != pin2 -> error = "PIN entries do not match."
                        else -> onSavePin(pin1)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ForestGreen),
                modifier = Modifier.testTag("dialog_app_pin_save")
            ) {
                Text("Save App PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ForestGreen)
            }
        }
    )
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.LocalizedStrings
import com.example.core.i18n.PaySaathiStrings
import com.example.domain.model.AuthSession
import com.example.ui.components.CountryPickerBottomSheet
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.components.LanguagePillRow
import com.example.ui.components.OnboardingHeroIllustration
import com.example.ui.components.SaathiAvatarIllustration
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RiskGreenAccent
import com.example.ui.theme.RiskGreenContainer
import com.example.ui.theme.RiskRedAccent
import com.example.ui.theme.SoftSage
import com.example.ui.theme.WarmCream
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldSurface
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.PhoneAuthStep
import com.example.viewmodel.PhoneAuthUiState

@Composable
fun AuthOnboardingScreen(
    authViewModel: AuthViewModel,
    onAuthSuccess: (AuthSession) -> Unit
) {
    val prefs by authViewModel.preferences.collectAsStateWithLifecycle()
    val state by authViewModel.uiState.collectAsStateWithLifecycle()
    val strings = remember(prefs.language) { LocalizedStrings.get(prefs.language) }

    var showCountryPicker by remember { mutableStateOf(false) }

    if (state.step == PhoneAuthStep.OTP_VERIFICATION) {
        BackHandler {
            authViewModel.goBackToPhoneEntry()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmCream)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Brand header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SaathiAvatarIllustration(size = 52.dp, description = "PaySaathi emblem")
                Column {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.displaySmall,
                        color = ForestGreen,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.tagline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.step == PhoneAuthStep.PHONE_ENTRY) {
                OnboardingHeroIllustration(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(165.dp),
                    description = "Friendly PaySaathi shield protecting smartphone payments"
                )
            }

            // Language selector card (English, Hindi, Kannada)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, SoftSage)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.chooseLanguage,
                        style = MaterialTheme.typography.titleMedium,
                        color = ForestGreen,
                        fontWeight = FontWeight.Bold
                    )
                    LanguagePillRow(
                        selected = prefs.language,
                        onSelect = authViewModel::selectLanguage
                    )
                }
            }

            // Main Auth Card (Step 1: International Phone Entry | Step 2: 6-Digit SMS OTP)
            when (state.step) {
                PhoneAuthStep.PHONE_ENTRY -> {
                    PhoneEntryCard(
                        strings = strings,
                        state = state,
                        backendUrl = prefs.fastApiBaseUrl,
                        onOpenCountryPicker = { showCountryPicker = true },
                        onPhoneChanged = authViewModel::onPhoneInputChanged,
                        onNameChanged = authViewModel::onDisplayNameChanged,
                        onSaveBackendUrl = authViewModel::saveBackendUrl,
                        onRequestOtp = authViewModel::requestOtp
                    )
                }

                PhoneAuthStep.OTP_VERIFICATION -> {
                    OtpVerificationCard(
                        strings = strings,
                        state = state,
                        onOtpChanged = authViewModel::onOtpChanged,
                        onVerifyOtp = { authViewModel.verifyOtp(onAuthSuccess) },
                        onResendOtp = authViewModel::resendOtp,
                        onChangeNumber = authViewModel::goBackToPhoneEntry
                    )
                }
            }

            // Safety Pledge Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SoftSage),
                border = BorderStroke(1.5.dp, ForestGreen.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ForestGreen,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = "Safety pledge",
                                tint = PureWhite
                            )
                        }
                    }
                    Text(
                        text = strings.safetyPledge,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = WarmGoldSurface,
                border = BorderStroke(1.dp, WarmGold.copy(alpha = 0.6f))
            ) {
                Text(
                    text = strings.phoneSafetyFooter,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Spacer(Modifier.height(14.dp))
        }
    }

    if (showCountryPicker) {
        CountryPickerBottomSheet(
            strings = strings,
            selectedCountryIso = state.selectedCountry.isoCode,
            onSelectCountry = { country ->
                authViewModel.selectCountry(country)
                showCountryPicker = false
            },
            onDismiss = { showCountryPicker = false }
        )
    }
}

@Composable
private fun PhoneEntryCard(
    strings: PaySaathiStrings,
    state: PhoneAuthUiState,
    backendUrl: String,
    onOpenCountryPicker: () -> Unit,
    onPhoneChanged: (String) -> Unit,
    onNameChanged: (String) -> Unit,
    onSaveBackendUrl: (String) -> Unit,
    onRequestOtp: () -> Unit
) {
    var showServerConfig by remember { mutableStateOf(false) }
    var serverUrlDraft by remember(backendUrl) { mutableStateOf(backendUrl) }
    var urlSaved by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.5.dp, SoftSage)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = strings.phoneAuthTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = ForestGreen,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = strings.phoneAuthSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Country Selector Row
            Text(
                text = strings.selectCountryLabel,
                style = MaterialTheme.typography.labelLarge,
                color = ForestGreen,
                fontWeight = FontWeight.SemiBold
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = WarmCream,
                border = BorderStroke(1.5.dp, ForestGreen.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .clickable(onClick = onOpenCountryPicker)
                    .testTag("country_picker_trigger")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.selectedCountry.flagEmoji,
                        fontSize = 26.sp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.selectedCountry.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${state.selectedCountry.isoCode} · ${state.selectedCountry.callingCode}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Choose country",
                        tint = ForestGreen
                    )
                }
            }

            // International Phone Number Field
            OutlinedTextField(
                value = state.phoneInput,
                onValueChange = onPhoneChanged,
                label = { Text(strings.phoneNumberLabel) },
                placeholder = {
                    val sample = state.selectedCountry.exampleNational.ifBlank { "98765 43210" }
                    Text(sample)
                },
                leadingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 12.dp, end = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = null,
                            tint = ForestGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = state.selectedCountry.callingCode,
                            style = MaterialTheme.typography.titleMedium,
                            color = ForestGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Done
                ),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ForestGreen,
                    unfocusedBorderColor = SoftSage
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("phone_number_input")
            )

            // Live E.164 validation feedback from Google libphonenumber
            if (state.phoneInput.isNotBlank()) {
                if (state.validation.isValid) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RiskGreenContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Valid phone number",
                                tint = RiskGreenAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "E.164: ${state.validation.e164} (${state.validation.internationalFormatted})",
                                style = MaterialTheme.typography.bodySmall,
                                color = RiskGreenAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else if (!state.validation.errorMessage.isNullOrBlank()) {
                    Text(
                        text = state.validation.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = RiskRedAccent
                    )
                }
            }

            // Optional Display Name for new account personalization
            OutlinedTextField(
                value = state.displayNameInput,
                onValueChange = onNameChanged,
                label = { Text(strings.yourNameOptionalLabel) },
                placeholder = { Text(strings.yourNamePlaceholder) },
                leadingIcon = {
                    Icon(Icons.Default.Person, contentDescription = null, tint = ForestGreen)
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ForestGreen,
                    unfocusedBorderColor = SoftSage
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("display_name_input")
            )

            if (!state.errorMessage.isNullOrBlank()) {
                FriendlyErrorCard(message = state.errorMessage)
            }

            // Primary Send SMS OTP Button
            Button(
                onClick = onRequestOtp,
                enabled = !state.isSendingOtp && state.validation.isValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .testTag("send_otp_button"),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ForestGreen,
                    contentColor = PureWhite
                )
            ) {
                if (state.isSendingOtp) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = PureWhite,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = strings.sendingOtp,
                        style = MaterialTheme.typography.titleMedium
                    )
                } else {
                    Icon(Icons.Default.Sms, contentDescription = null, tint = WarmGold)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = strings.sendOtpButton,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Collapsible FastAPI Backend Server URL selector for real-device / emulator setup
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = WarmCream.copy(alpha = 0.75f),
                border = BorderStroke(1.dp, SoftSage)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showServerConfig = !showServerConfig }
                            .testTag("auth_server_config_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cloud,
                                contentDescription = null,
                                tint = ForestGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = strings.serverConnectionTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = ForestGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Icon(
                            imageVector = if (showServerConfig) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Toggle backend server settings",
                            tint = ForestGreen
                        )
                    }
                    AnimatedVisibility(visible = showServerConfig) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = serverUrlDraft,
                                onValueChange = {
                                    serverUrlDraft = it
                                    urlSaved = false
                                },
                                placeholder = { Text(strings.backendUrlHint) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_backend_url_input")
                            )
                            OutlinedButton(
                                onClick = {
                                    onSaveBackendUrl(serverUrlDraft)
                                    urlSaved = true
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("auth_save_backend_url_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(if (urlSaved) "Server URL Saved" else "Save Server URL")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OtpVerificationCard(
    strings: PaySaathiStrings,
    state: PhoneAuthUiState,
    onOtpChanged: (String) -> Unit,
    onVerifyOtp: () -> Unit,
    onResendOtp: () -> Unit,
    onChangeNumber: () -> Unit
) {
    val minutesLeft = state.expiresSecondsRemaining / 60
    val secondsLeft = state.expiresSecondsRemaining % 60
    val expiryFormatted = "%d:%02d".format(minutesLeft, secondsLeft)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.5.dp, SoftSage)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = onChangeNumber,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("otp_change_number_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = ForestGreen
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = strings.changePhoneNumber,
                        color = ForestGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${state.selectedCountry.flagEmoji} ${state.selectedCountry.isoCode}",
                    style = MaterialTheme.typography.titleMedium,
                    color = ForestGreen,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = strings.otpScreenTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = ForestGreen,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Text(
                text = "${strings.otpSentToPrefix} ${state.verifiedE164}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )

            // 6-digit accessible OTP input boxes
            SixDigitOtpInput(
                otpCode = state.otpCode,
                onOtpChanged = onOtpChanged
            )

            // Expiry countdown pill
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (state.expiresSecondsRemaining > 0) SoftSage else WarmGoldSurface
            ) {
                Text(
                    text = if (state.expiresSecondsRemaining > 0) {
                        "${strings.codeExpiresPrefix} $expiryFormatted"
                    } else {
                        strings.codeExpiredNotice
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.expiresSecondsRemaining > 0) ForestGreen else RiskRedAccent,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }

            if (!state.infoMessage.isNullOrBlank() && state.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RiskGreenContainer
                ) {
                    Text(
                        text = state.infoMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = RiskGreenAccent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                    )
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                FriendlyErrorCard(message = state.errorMessage)
            }

            // Primary Verify Button
            Button(
                onClick = onVerifyOtp,
                enabled = !state.isVerifyingOtp &&
                    state.otpCode.length == 6 &&
                    state.expiresSecondsRemaining > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .testTag("verify_otp_button"),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ForestGreen,
                    contentColor = PureWhite
                )
            ) {
                if (state.isVerifyingOtp) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = PureWhite,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = strings.verifyingOtp,
                        style = MaterialTheme.typography.titleMedium
                    )
                } else {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = WarmGold)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = strings.verifyAndContinue,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Resend OTP with server-driven cooldown countdown
            OutlinedButton(
                onClick = onResendOtp,
                enabled = !state.isSendingOtp && state.resendSecondsRemaining == 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("resend_otp_button"),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, ForestGreen.copy(alpha = 0.5f))
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = ForestGreen)
                Spacer(Modifier.width(8.dp))
                val label = when {
                    state.isSendingOtp -> strings.sendingOtp
                    state.resendSecondsRemaining > 0 -> "${strings.resendInPrefix} ${state.resendSecondsRemaining}s"
                    else -> strings.resendOtp
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = ForestGreen,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SixDigitOtpInput(
    otpCode: String,
    onOtpChanged: (String) -> Unit
) {
    BasicTextField(
        value = otpCode,
        onValueChange = onOtpChanged,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = ImeAction.Done
        ),
        singleLine = true,
        cursorBrush = SolidColor(ForestGreen),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("otp_code_input"),
        decorationBox = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                repeat(6) { index ->
                    val char = otpCode.getOrNull(index)?.toString() ?: ""
                    val isFocusedSlot = index == otpCode.length || (otpCode.length == 6 && index == 5)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (char.isNotEmpty()) SoftSage.copy(alpha = 0.6f) else WarmCream,
                        border = BorderStroke(
                            width = if (isFocusedSlot) 2.5.dp else 1.5.dp,
                            color = if (isFocusedSlot) ForestGreen else SoftSage
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 60.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = char,
                                style = MaterialTheme.typography.headlineMedium,
                                color = ForestGreen,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    )
}

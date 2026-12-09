package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.LocalizedStrings
import com.example.core.i18n.PaySaathiStrings
import com.example.domain.model.AuthSession
import com.example.ui.components.AppBackground
import com.example.ui.components.CountryPickerBottomSheet
import com.example.ui.components.FinancialSecurity3DHero
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.components.GlassSurface
import com.example.ui.components.LanguagePillRow
import com.example.ui.components.SaathiAvatarIllustration
import com.example.ui.components.UiverseGoogleSignInButton
import com.example.ui.theme.DeepDuskBlue
import com.example.ui.theme.GlassBorderColor
import com.example.ui.theme.OnPrimaryWhite
import com.example.ui.theme.PeachTint
import com.example.ui.theme.SkyTint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.PhoneAuthUiState

@Composable
fun AuthOnboardingScreen(
    authViewModel: AuthViewModel,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val prefs by authViewModel.preferences.collectAsStateWithLifecycle()
    val state by authViewModel.uiState.collectAsStateWithLifecycle()
    val strings = remember(prefs.language) { LocalizedStrings.get(prefs.language) }

    val onAuth: (AuthSession) -> Unit = { onAuthSuccess() }

    AppBackground {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Header with PaySaathi Logo and Language Selection
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SaathiAvatarIllustration(size = 56.dp, description = "Saathi mascot")
                        LanguagePillRow(
                            selected = prefs.language,
                            onSelect = authViewModel::selectLanguage
                        )
                    }
                }

                // PaySaathi Branding Card
                item {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = strings.phoneAuthTitle,
                                style = MaterialTheme.typography.displaySmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.phoneAuthSubtitle,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextSecondary
                            )
                            FinancialSecurity3DHero(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp),
                                description = "3D Security Shield & Financial Protection"
                            )
                        }
                    }
                }

                if (!state.errorMessage.isNullOrBlank()) {
                    item {
                        FriendlyErrorCard(
                            message = state.errorMessage!!,
                            onRetry = { authViewModel.clearError() }
                        )
                    }
                }

                // Google Sign-In Card (Cleaned Login UI)
                item {
                    GoogleLoginCard(
                        strings = strings,
                        state = state,
                        onGoogleSignIn = { authViewModel.signInWithGoogle(activity, onAuth) }
                    )
                }

                // Development Demo Phone OTP Card
                item {
                    DemoOtpLoginCard(
                        strings = strings,
                        state = state,
                        authViewModel = authViewModel,
                        onAuth = onAuth
                    )
                }

                // Safety Pledge
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = PeachTint,
                        border = BorderStroke(1.dp, GlassBorderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = DeepDuskBlue,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = strings.safetyPledge,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                item { Spacer(Modifier.height(14.dp)) }
            }
        }
    }
}

@Composable
private fun GoogleLoginCard(
    strings: PaySaathiStrings,
    state: PhoneAuthUiState,
    onGoogleSignIn: () -> Unit
) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Welcome to PaySaathi",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Sign in securely with your Google account to get started.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )

            // Primary Google Sign-In Button with Uiverse.io Design
            UiverseGoogleSignInButton(
                onClick = onGoogleSignIn,
                isLoading = state.isSigningInWithGoogle,
                enabled = !state.isSigningInWithGoogle
            )
        }
    }
}

@Composable
private fun DemoOtpLoginCard(
    strings: PaySaathiStrings,
    state: PhoneAuthUiState,
    authViewModel: AuthViewModel,
    onAuth: (AuthSession) -> Unit
) {
    var showCountryPicker by remember { mutableStateOf(false) }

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

    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Development Demo Phone Login",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Testing-only feature for any international phone number (Default OTP: 123456)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            if (!state.infoMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SkyTint,
                    border = BorderStroke(1.dp, DeepDuskBlue.copy(alpha = 0.3f))
                ) {
                    Text(
                        text = state.infoMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = DeepDuskBlue,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (state.step == com.example.viewmodel.PhoneAuthStep.PHONE_ENTRY) {
                // Country Selector & Phone Number Input Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = SkyTint,
                        border = BorderStroke(1.dp, GlassBorderColor),
                        modifier = Modifier
                            .clickable { showCountryPicker = true }
                            .testTag("country_picker_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(text = state.selectedCountry.flagEmoji, style = MaterialTheme.typography.bodyLarge)
                            Text(text = state.selectedCountry.callingCode, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = TextPrimary)
                            Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null, tint = TextPrimary)
                        }
                    }

                    OutlinedTextField(
                        value = state.phoneInput,
                        onValueChange = authViewModel::onPhoneInputChanged,
                        label = { Text(strings.phoneNumberLabel) },
                        placeholder = { Text(state.selectedCountry.exampleNational) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("phone_number_input"),
                        shape = CircleShape
                    )
                }

                OutlinedTextField(
                    value = state.displayNameInput,
                    onValueChange = authViewModel::onDisplayNameChanged,
                    label = { Text("Your Name (Optional)") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("demo_name_input"),
                    shape = CircleShape
                )

                Button(
                    onClick = { authViewModel.requestDemoOtp(onAuth) },
                    enabled = !state.isRequestingDemoOtp && state.validation.isValid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("send_demo_otp_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = DeepDuskBlue)
                ) {
                    if (state.isRequestingDemoOtp) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = OnPrimaryWhite,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text(
                            text = strings.sendOtpButton,
                            style = MaterialTheme.typography.labelLarge,
                            color = OnPrimaryWhite,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                Text(
                    text = "Enter the 6-digit code sent to ${state.maskedPhone}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary
                )

                if (!state.developmentDemoCode.isNullOrBlank()) {
                    Text(
                        text = "Dev Test Code: ${state.developmentDemoCode}",
                        style = MaterialTheme.typography.labelLarge,
                        color = DeepDuskBlue,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedTextField(
                    value = state.otpCode,
                    onValueChange = authViewModel::onOtpChanged,
                    label = { Text(strings.enterSixDigitOtp) },
                    placeholder = { Text("123456") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("demo_otp_input"),
                    shape = CircleShape
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = authViewModel::goBackToPhoneEntry,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp),
                        shape = CircleShape
                    ) {
                        Text(strings.changePhoneNumber)
                    }

                    Button(
                        onClick = { authViewModel.verifyDemoOtp(onAuth) },
                        enabled = !state.isVerifyingDemoOtp && state.otpCode.length == 6,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("verify_demo_otp_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = DeepDuskBlue)
                    ) {
                        if (state.isVerifyingDemoOtp) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = OnPrimaryWhite,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = strings.verifyAndContinue,
                                style = MaterialTheme.typography.labelLarge,
                                color = OnPrimaryWhite,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

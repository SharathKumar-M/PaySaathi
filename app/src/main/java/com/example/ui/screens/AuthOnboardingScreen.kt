package com.example.ui.screens

import android.app.Activity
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.LocalizedStrings
import com.example.core.i18n.PaySaathiStrings
import com.example.domain.model.AuthSession
import com.example.ui.components.AppBackground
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
                            onRetry = { authViewModel.onPhoneInputChanged(state.phoneInput) }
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

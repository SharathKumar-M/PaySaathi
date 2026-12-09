package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.i18n.LocalizedStrings
import com.example.core.security.BiometricUnlockHelper
import com.example.core.security.SecureSessionStore
import com.example.core.security.configureAppCheck
import com.example.core.share.SharedMessageImportCoordinator
import com.example.data.ai.SaathiAiRepository
import com.example.data.preferences.UserAccessibilityPrefs
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.remote.PaySaathiApiClient
import com.example.data.repository.PaySaathiBackendRepository
import com.example.ui.navigation.PaySaathiAppShell
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.AppPinSetupScreen
import com.example.ui.screens.AuthOnboardingScreen
import com.example.ui.theme.PaySaathiTheme
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.PaySaathiViewModel
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    internal val shareCoordinator = SharedMessageImportCoordinator()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // App Check preserved exclusively for existing Firebase AI (Message Explainer Vision & Saathi Chat)
        configureAppCheck(this, intent)

        if (savedInstanceState != null) {
            shareCoordinator.restoreState(savedInstanceState)
        }
        shareCoordinator.handleIncomingIntent(
            intent = intent,
            isActivityRecreation = savedInstanceState != null
        )

        enableEdgeToEdge()

        setContent {
            PaySaathiRoot(
                activity = this,
                shareCoordinator = shareCoordinator
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
        shareCoordinator.handleIncomingIntent(
            intent = intent,
            isActivityRecreation = false
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        shareCoordinator.saveState(outState)
    }
}

@Composable
private fun PaySaathiRoot(
    activity: FragmentActivity,
    shareCoordinator: SharedMessageImportCoordinator
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val prefsRepository = remember(context) { UserPreferencesRepository(context) }
    val sessionStore = remember(context) { SecureSessionStore(context) }
    val apiClient = remember(sessionStore) { PaySaathiApiClient(sessionStore) }
    val backendRepository = remember(apiClient, sessionStore, prefsRepository) {
        PaySaathiBackendRepository(
            apiClient = apiClient,
            sessionStore = sessionStore,
            prefsRepository = prefsRepository
        )
    }

    val prefs by prefsRepository.preferencesFlow.collectAsStateWithLifecycle(
        initialValue = UserAccessibilityPrefs()
    )
    val session by sessionStore.sessionFlow.collectAsStateWithLifecycle()
    val lockSettings by sessionStore.appLockSettings.collectAsStateWithLifecycle()
    val strings = remember(prefs.language) { LocalizedStrings.get(prefs.language) }

    // Dynamically track Android System Lock (Fingerprint, Face, Phone Pattern, PIN, Password)
    var canSystemLock by remember { mutableStateOf(BiometricUnlockHelper.isSystemLockAvailable(context)) }
    val effectiveLockRequired = canSystemLock || lockSettings.pinEnabled

    // Gate returning authenticated users behind native Android system lock or App PIN on launch & resume
    var isAppUnlocked by rememberSaveable { mutableStateOf(!effectiveLockRequired) }

    LaunchedEffect(effectiveLockRequired) {
        if (!effectiveLockRequired) {
            isAppUnlocked = true
        }
    }

    // Re-lock whenever app enters background (ON_STOP), ignoring configuration changes (rotation)
    DisposableEffect(lifecycleOwner, activity, session, effectiveLockRequired) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (!activity.isChangingConfigurations && session != null && effectiveLockRequired) {
                        isAppUnlocked = false
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    canSystemLock = BiometricUnlockHelper.isSystemLockAvailable(context)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    PaySaathiTheme(textScale = prefs.textSize.scale) {
        val currentSession = session
        if (currentSession == null) {
            // Unauthenticated: Google Sign-In Screen
            val authViewModel: AuthViewModel = viewModel(
                key = "phone_auth_vm",
                factory = viewModelFactory {
                    initializer {
                        AuthViewModel(
                            repository = backendRepository,
                            prefsRepository = prefsRepository
                        )
                    }
                }
            )
            AuthOnboardingScreen(
                authViewModel = authViewModel,
                onAuthSuccess = {
                    sessionStore.resetPinBruteForceState()
                    isAppUnlocked = true
                }
            )
        } else if (effectiveLockRequired && !isAppUnlocked) {
            // Returning Authenticated User: Native Android System Unlock (Fingerprint / Pattern / PIN) Screen
            AppLockScreen(
                strings = strings,
                lockSettings = lockSettings,
                canUseSystemLock = canSystemLock,
                initialLockoutSeconds = sessionStore.getRemainingPinLockoutSeconds(),
                onVerifyPin = { candidate -> sessionStore.verifyAppPinProtected(candidate) },
                onRequestSystemUnlock = { onError ->
                    BiometricUnlockHelper.promptSystemUnlock(
                        activity = activity,
                        title = strings.unlockAppTitle,
                        subtitle = "Use your fingerprint, face, or phone pattern to unlock",
                        onSuccess = {
                            sessionStore.resetPinBruteForceState()
                            isAppUnlocked = true
                        },
                        onError = onError
                    )
                },
                onUnlocked = { isAppUnlocked = true },
                onSignOut = {
                    scope.launch {
                        backendRepository.logout()
                        isAppUnlocked = true
                    }
                }
            )
        } else {
            // Authenticated & Unlocked: Main Application Shell
            key(currentSession.userId) {
                val viewModel: PaySaathiViewModel = viewModel(
                    key = currentSession.userId,
                    factory = viewModelFactory {
                        initializer {
                            PaySaathiViewModel(
                                repository = backendRepository,
                                aiRepository = SaathiAiRepository(),
                                prefsRepository = prefsRepository,
                                sessionStore = sessionStore,
                                session = currentSession
                            )
                        }
                    }
                )
                PaySaathiAppShell(
                    viewModel = viewModel,
                    shareCoordinator = shareCoordinator,
                    onSignedOut = {
                        isAppUnlocked = true
                    }
                )
            }
        }
    }
}

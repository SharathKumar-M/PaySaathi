package com.example.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.i18n.LocalizedStrings
import com.example.core.voice.VoiceGuideManager
import com.example.ui.components.FloatingSaathiButton
import com.example.ui.components.SaathiAssistantSheet
import com.example.ui.screens.AfterKitScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MessageExplainerScreen
import com.example.ui.screens.PayGuardScreen
import com.example.ui.screens.ReputationPatternsScreen
import com.example.ui.screens.ScamGymScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftSage
import com.example.ui.theme.WarmCream
import com.example.viewmodel.PaySaathiViewModel

object PaySaathiRoutes {
    const val HOME = "home_dashboard"
    const val PAY_GUARD = "pay_guard"
    const val EXPLAINER = "message_explainer"
    const val SCAM_GYM = "scam_gym"
    const val AFTER_KIT = "after_kit"
    const val REPUTATION = "reputation_patterns"
    const val SETTINGS = "settings"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun PaySaathiAppShell(
    viewModel: PaySaathiViewModel,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val voiceManager = remember(context) { VoiceGuideManager(context) }

    DisposableEffect(voiceManager) {
        onDispose { voiceManager.release() }
    }

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val appLockSettings by viewModel.appLockSettings.collectAsStateWithLifecycle()
    val strings = remember(prefs.language) { LocalizedStrings.get(prefs.language) }

    LaunchedEffect(prefs.language, prefs.slowVoice) {
        voiceManager.updateSettings(prefs.language, prefs.slowVoice)
    }

    val isSpeaking by voiceManager.isSpeaking.collectAsStateWithLifecycle()
    val isListening by voiceManager.isListening.collectAsStateWithLifecycle()
    val paymentChecks by viewModel.paymentChecks.collectAsStateWithLifecycle()
    val messageAnalyses by viewModel.messageAnalyses.collectAsStateWithLifecycle()
    val incidentReports by viewModel.incidentReports.collectAsStateWithLifecycle()
    val scamGymProgress by viewModel.scamGymProgress.collectAsStateWithLifecycle()
    val communityReputation by viewModel.communityReputation.collectAsStateWithLifecycle()
    val fraudPatterns by viewModel.fraudPatterns.collectAsStateWithLifecycle()
    val payGuardState by viewModel.payGuardState.collectAsStateWithLifecycle()
    val payGuardSaved by viewModel.payGuardSaved.collectAsStateWithLifecycle()
    val isSavingCheck by viewModel.isSavingCheck.collectAsStateWithLifecycle()
    val explainerState by viewModel.explainerState.collectAsStateWithLifecycle()
    val isSubmittingReport by viewModel.isSubmittingReport.collectAsStateWithLifecycle()
    val reportFeedback by viewModel.reportFeedback.collectAsStateWithLifecycle()
    val reputationLookup by viewModel.reputationLookup.collectAsStateWithLifecycle()
    val saathiMessages by viewModel.saathiMessages.collectAsStateWithLifecycle()
    val isSaathiStreaming by viewModel.isSaathiStreaming.collectAsStateWithLifecycle()
    val saathiError by viewModel.saathiError.collectAsStateWithLifecycle()
    val lastSaathiReply by viewModel.lastCompletedSaathiReply.collectAsStateWithLifecycle()

    LaunchedEffect(lastSaathiReply, prefs.autoReadSaathi) {
        if (prefs.autoReadSaathi && !lastSaathiReply.isNullOrBlank()) {
            voiceManager.speak(lastSaathiReply!!)
            viewModel.consumeLastSaathiReply()
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: PaySaathiRoutes.HOME

    var showSaathiSheet by remember { mutableStateOf(false) }

    val tabs = remember(strings) {
        listOf(
            BottomNavTab(PaySaathiRoutes.HOME, strings.navHome, Icons.Filled.Home, Icons.Outlined.Home),
            BottomNavTab(PaySaathiRoutes.PAY_GUARD, strings.navPayGuard, Icons.Filled.QrCodeScanner, Icons.Outlined.QrCodeScanner),
            BottomNavTab(PaySaathiRoutes.EXPLAINER, strings.navExplainer, Icons.Filled.MarkEmailUnread, Icons.Outlined.MarkEmailUnread),
            BottomNavTab(PaySaathiRoutes.SCAM_GYM, strings.navScamGym, Icons.Filled.FitnessCenter, Icons.Outlined.FitnessCenter),
            BottomNavTab(PaySaathiRoutes.AFTER_KIT, strings.navAfterKit, Icons.Filled.HealthAndSafety, Icons.Outlined.HealthAndSafety)
        )
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = WarmCream,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = PureWhite,
                        tonalElevation = 3.dp
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                modifier = Modifier.testTag("bottom_nav_${tab.route}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ForestGreen,
                                    selectedTextColor = ForestGreen,
                                    indicatorColor = SoftSage,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                FloatingSaathiButton(
                    strings = strings,
                    onClick = { showSaathiSheet = true }
                )
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(WarmCream)
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = PureWhite,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ForestGreen,
                                    selectedTextColor = ForestGreen,
                                    indicatorColor = SoftSage
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = PaySaathiRoutes.HOME
                    ) {
                        composable(PaySaathiRoutes.HOME) {
                            HomeDashboardScreen(
                                userName = viewModel.userDisplayName,
                                language = prefs.language,
                                strings = strings,
                                paymentChecksState = paymentChecks,
                                messageAnalysesState = messageAnalyses,
                                scamGymState = scamGymProgress,
                                incidentReportsState = incidentReports,
                                isSpeaking = isSpeaking,
                                onSelectLanguage = viewModel::setLanguage,
                                onSpeak = voiceManager::speak,
                                onStopSpeak = voiceManager::stopSpeaking,
                                onNavigatePayGuard = { navigateToTab(PaySaathiRoutes.PAY_GUARD) },
                                onNavigateExplainer = { navigateToTab(PaySaathiRoutes.EXPLAINER) },
                                onNavigateScamGym = { navigateToTab(PaySaathiRoutes.SCAM_GYM) },
                                onNavigateAfterKit = { navigateToTab(PaySaathiRoutes.AFTER_KIT) },
                                onNavigateReputation = { navController.navigate(PaySaathiRoutes.REPUTATION) },
                                onNavigateSettings = { navController.navigate(PaySaathiRoutes.SETTINGS) }
                            )
                        }
                        composable(PaySaathiRoutes.PAY_GUARD) {
                            PayGuardScreen(
                                strings = strings,
                                payGuardState = payGuardState,
                                isSaved = payGuardSaved,
                                isSaving = isSavingCheck,
                                historyState = paymentChecks,
                                isSpeaking = isSpeaking,
                                onEvaluate = viewModel::evaluatePaymentSafety,
                                onSaveCheck = viewModel::saveCurrentPayGuardCheck,
                                onResetAssessment = viewModel::resetPayGuard,
                                onSpeak = voiceManager::speak,
                                onStopSpeak = voiceManager::stopSpeaking
                            )
                        }
                        composable(PaySaathiRoutes.EXPLAINER) {
                            MessageExplainerScreen(
                                strings = strings,
                                explainerState = explainerState,
                                historyState = messageAnalyses,
                                isSpeaking = isSpeaking,
                                onAnalyze = viewModel::explainSuspiciousMessage,
                                onReset = viewModel::resetMessageExplainer,
                                onSpeak = voiceManager::speak,
                                onStopSpeak = voiceManager::stopSpeaking
                            )
                        }
                        composable(PaySaathiRoutes.SCAM_GYM) {
                            ScamGymScreen(
                                language = prefs.language,
                                strings = strings,
                                progressState = scamGymProgress,
                                isSpeaking = isSpeaking,
                                onSelectAnswer = viewModel::recordScamGymAnswer,
                                onSpeak = voiceManager::speak,
                                onStopSpeak = voiceManager::stopSpeaking
                            )
                        }
                        composable(PaySaathiRoutes.AFTER_KIT) {
                            AfterKitScreen(
                                strings = strings,
                                reportsState = incidentReports,
                                isSubmitting = isSubmittingReport,
                                feedbackMessage = reportFeedback,
                                onSubmitReport = viewModel::submitIncidentReport,
                                onMarkResolved = viewModel::markIncidentResolved,
                                onClearFeedback = viewModel::clearReportFeedback
                            )
                        }
                        composable(PaySaathiRoutes.REPUTATION) {
                            ReputationPatternsScreen(
                                strings = strings,
                                lookupState = reputationLookup,
                                communityState = communityReputation,
                                fraudPatterns = fraudPatterns,
                                onSearch = viewModel::searchScamReputation
                            )
                        }
                        composable(PaySaathiRoutes.SETTINGS) {
                            SettingsScreen(
                                userName = viewModel.userDisplayName,
                                userPhoneE164 = viewModel.userPhoneE164,
                                strings = strings,
                                prefs = prefs,
                                appLockSettings = appLockSettings,
                                onSelectLanguage = viewModel::setLanguage,
                                onSelectTextSize = viewModel::setTextSize,
                                onToggleAutoRead = viewModel::setAutoReadSaathi,
                                onToggleSlowVoice = viewModel::setSlowVoice,
                                onSaveBackendUrl = viewModel::setFastApiBaseUrl,
                                onEnableAppPin = viewModel::enableAppPin,
                                onDisableAppPin = viewModel::disableAppPin,
                                onToggleBiometric = viewModel::setBiometricUnlock,
                                onSignOut = {
                                    voiceManager.stopSpeaking()
                                    voiceManager.stopListening()
                                    viewModel.signOut(onSignedOut)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showSaathiSheet) {
            SaathiAssistantSheet(
                strings = strings,
                language = prefs.language,
                messages = saathiMessages,
                isStreaming = isSaathiStreaming,
                errorMessage = saathiError,
                isListening = isListening,
                isSpeaking = isSpeaking,
                onDismiss = {
                    viewModel.clearSaathiError()
                    showSaathiSheet = false
                },
                onSendQuestion = viewModel::askSaathi,
                onStartVoiceInput = {
                    voiceManager.startListening(
                        language = prefs.language,
                        onResult = { spoken -> viewModel.askSaathi(spoken) },
                        onError = { /* handled in voice state */ }
                    )
                },
                onStopVoiceInput = voiceManager::stopListening,
                onSpeakText = voiceManager::speak,
                onStopSpeaking = voiceManager::stopSpeaking
            )
        }
    }
}

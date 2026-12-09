package com.example.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.i18n.LocalizedStrings
import com.example.core.share.PendingShareOutcome
import com.example.core.share.SharedMessageImportCoordinator
import com.example.core.share.SharedMessageParseResult
import com.example.core.voice.VoiceGuideManager
import com.example.ui.components.AppBackground
import com.example.ui.components.FloatingSaathiButton
import com.example.ui.components.SaathiAssistantSheet
import com.example.ui.screens.AfterKitScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MessageExplainerScreen
import com.example.ui.screens.PayGuardScreen
import com.example.ui.screens.ReputationPatternsScreen
import com.example.ui.screens.ScamGymScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.DeepDuskBlue
import com.example.ui.theme.GlassBorderColor
import com.example.ui.theme.GlassPanelFill
import com.example.ui.theme.SkyTint
import com.example.ui.theme.SoftDuskShadow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.PaySaathiViewModel
import kotlinx.coroutines.flow.MutableStateFlow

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
    shareCoordinator: SharedMessageImportCoordinator? = null,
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
    val explainerDraft by viewModel.explainerDraft.collectAsStateWithLifecycle()
    val isSubmittingReport by viewModel.isSubmittingReport.collectAsStateWithLifecycle()
    val evidenceValidationState by viewModel.evidenceValidationState.collectAsStateWithLifecycle()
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

    val emptyShareFlow = remember { MutableStateFlow<PendingShareOutcome?>(null) }
    val pendingShareOutcome by (shareCoordinator?.pendingOutcome ?: emptyShareFlow)
        .collectAsStateWithLifecycle()

    LaunchedEffect(pendingShareOutcome, backStackEntry) {
        if (backStackEntry == null) return@LaunchedEffect
        val outcome = pendingShareOutcome ?: return@LaunchedEffect
        when (val result = outcome.result) {
            is SharedMessageParseResult.Imported -> {
                viewModel.applyImportedMessage(result.text)
                if (currentRoute != PaySaathiRoutes.EXPLAINER) {
                    navigateToTab(PaySaathiRoutes.EXPLAINER)
                }
            }
            is SharedMessageParseResult.Rejected -> {
                viewModel.showShareImportError(result.error)
                if (currentRoute != PaySaathiRoutes.EXPLAINER) {
                    navigateToTab(PaySaathiRoutes.EXPLAINER)
                }
            }
            SharedMessageParseResult.NotAShareIntent -> Unit
        }
        shareCoordinator?.consumeOutcome(outcome.id)
    }

    AppBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useNavRail) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .shadow(
                                    elevation = 12.dp,
                                    shape = CircleShape,
                                    ambientColor = SoftDuskShadow,
                                    spotColor = SoftDuskShadow
                                ),
                            shape = CircleShape,
                            color = GlassPanelFill,
                            border = BorderStroke(1.2.dp, GlassBorderColor)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                tabs.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    Surface(
                                        onClick = { navigateToTab(tab.route) },
                                        shape = CircleShape,
                                        color = if (selected) SkyTint else Color.Transparent,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(56.dp)
                                            .testTag("bottom_nav_${tab.route}")
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(vertical = 4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label,
                                                tint = if (selected) DeepDuskBlue else TextSecondary,
                                                modifier = Modifier.size(28.dp)
                                            )
                                            Text(
                                                text = tab.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) DeepDuskBlue else TextSecondary,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                    }
                                }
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
                        .padding(innerPadding)
                ) {
                    if (useNavRail) {
                        Surface(
                            modifier = Modifier
                                .padding(12.dp)
                                .fillMaxHeight()
                                .shadow(12.dp, RoundedCornerShape(28.dp)),
                            shape = RoundedCornerShape(28.dp),
                            color = GlassPanelFill,
                            border = BorderStroke(1.2.dp, GlassBorderColor)
                        ) {
                            NavigationRail(
                                containerColor = Color.Transparent,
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
                                                contentDescription = tab.label,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        },
                                        label = { Text(tab.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = DeepDuskBlue,
                                            selectedTextColor = DeepDuskBlue,
                                            indicatorColor = SkyTint
                                        )
                                    )
                                }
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
                                    payGuardState = payGuardState,
                                    paymentChecksState = paymentChecks,
                                    messageAnalysesState = messageAnalyses,
                                    scamGymState = scamGymProgress,
                                    incidentReportsState = incidentReports,
                                    isSpeaking = isSpeaking,
                                    onSelectLanguage = viewModel::setLanguage,
                                    onEvaluateSafety = viewModel::evaluatePaymentSafety,
                                    onResetAssessment = viewModel::resetPayGuard,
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
                                    draftText = explainerDraft.text,
                                    isImportedFromMessages = explainerDraft.isImportedFromMessages,
                                    shareError = explainerDraft.shareError,
                                    onTextChange = viewModel::updateExplainerText,
                                    onClearText = viewModel::clearExplainerText,
                                    onDismissShareError = viewModel::dismissShareImportError,
                                    onAnalyze = { text, bitmap, _ -> viewModel.explainSuspiciousMessage(text, bitmap) },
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
                                    validationState = evidenceValidationState,
                                    onSubmitValidatedReport = { suspectId, idType, category, incidentDt, desc, paymentMade, amtText, txnRef, shareRep, evidence, onSuccess ->
                                        viewModel.submitValidatedIncidentReport(
                                            context = context,
                                            suspectIdentifier = suspectId,
                                            identifierType = idType,
                                            scamCategory = category,
                                            incidentDatetimeIso = incidentDt,
                                            rawDescription = desc,
                                            paymentMade = paymentMade,
                                            amountLostText = amtText,
                                            transactionReference = txnRef,
                                            shareToReputation = shareRep,
                                            evidenceItems = evidence,
                                            onSuccess = onSuccess
                                        )
                                    },
                                    onMarkResolved = viewModel::markIncidentResolved,
                                    onClearValidationState = viewModel::clearEvidenceValidationState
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

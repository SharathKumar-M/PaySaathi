package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.PaySaathiStrings
import com.example.domain.model.DataUiState
import com.example.domain.model.IncidentReportRecord
import com.example.domain.model.MessageAnalysisRecord
import com.example.domain.model.PaymentCheckRecord
import com.example.domain.model.ScamGymProgressRecord
import com.example.ui.components.LanguagePillRow
import com.example.ui.components.ReadAloudButton
import com.example.ui.components.SaathiAvatarIllustration
import com.example.ui.theme.DeepForestGreen
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RiskRedAccent
import com.example.ui.theme.RiskRedContainer
import com.example.ui.theme.SoftSage
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldDeep
import com.example.ui.theme.WarmGoldSurface

@Composable
fun HomeDashboardScreen(
    userName: String,
    language: AppLanguage,
    strings: PaySaathiStrings,
    paymentChecksState: DataUiState<List<PaymentCheckRecord>>,
    messageAnalysesState: DataUiState<List<MessageAnalysisRecord>>,
    scamGymState: DataUiState<List<ScamGymProgressRecord>>,
    incidentReportsState: DataUiState<List<IncidentReportRecord>>,
    isSpeaking: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeak: () -> Unit,
    onNavigatePayGuard: () -> Unit,
    onNavigateExplainer: () -> Unit,
    onNavigateScamGym: () -> Unit,
    onNavigateAfterKit: () -> Unit,
    onNavigateReputation: () -> Unit,
    onNavigateSettings: () -> Unit
) {
    val firstName = userName.trim().split(" ").firstOrNull().orEmpty().ifBlank { "Friend" }
    val checksCount = (paymentChecksState as? DataUiState.Success)?.data?.size ?: 0
    val msgCount = (messageAnalysesState as? DataUiState.Success)?.data?.size ?: 0
    val gymCount = (scamGymState as? DataUiState.Success)?.data?.size ?: 0
    val reportsCount = (incidentReportsState as? DataUiState.Success)?.data?.size ?: 0
    val totalRealActivity = checksCount + msgCount + gymCount + reportsCount

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Companion Greeting Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = ForestGreen)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SaathiAvatarIllustration(size = 54.dp, description = "Saathi mascot")
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${strings.greetingPrefix}, $firstName",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = PureWhite,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = strings.tagline,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SoftSage
                                )
                            }
                            IconButton(
                                onClick = onNavigateSettings,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("home_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = strings.navSettings,
                                    tint = PureWhite
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = DeepForestGreen.copy(alpha = 0.6f)
                        ) {
                            Text(
                                text = strings.safetyPledge,
                                style = MaterialTheme.typography.bodySmall,
                                color = PureWhite,
                                modifier = Modifier.padding(12.dp)
                            )
                        }

                        ReadAloudButton(
                            textToSpeak = "${strings.greetingPrefix} $firstName. ${strings.safetyPledge}",
                            isSpeaking = isSpeaking,
                            strings = strings,
                            onSpeak = onSpeak,
                            onStop = onStopSpeak
                        )
                    }
                }
            }

            // Quick Multilingual Switcher
            item {
                LanguagePillRow(
                    selected = language,
                    onSelect = onSelectLanguage
                )
            }

            // Primary Senior-Friendly Action Tiles
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DashboardActionCard(
                        title = strings.homeCheckPaymentTitle,
                        subtitle = strings.homeCheckPaymentDesc,
                        icon = Icons.Default.QrCodeScanner,
                        iconBg = ForestGreen,
                        iconTint = PureWhite,
                        cardBg = PureWhite,
                        borderColor = ForestGreen.copy(alpha = 0.35f),
                        testTag = "home_tile_pay_guard",
                        onClick = onNavigatePayGuard
                    )
                    DashboardActionCard(
                        title = strings.homeExplainMessageTitle,
                        subtitle = strings.homeExplainMessageDesc,
                        icon = Icons.Default.MarkEmailUnread,
                        iconBg = WarmGold,
                        iconTint = DeepForestGreen,
                        cardBg = PureWhite,
                        borderColor = WarmGold.copy(alpha = 0.55f),
                        testTag = "home_tile_explainer",
                        onClick = onNavigateExplainer
                    )
                    DashboardActionCard(
                        title = strings.homeScamGymTitle,
                        subtitle = strings.homeScamGymDesc,
                        icon = Icons.Default.FitnessCenter,
                        iconBg = SoftSage,
                        iconTint = ForestGreen,
                        cardBg = PureWhite,
                        borderColor = SoftSage,
                        testTag = "home_tile_scam_gym",
                        onClick = onNavigateScamGym
                    )
                    DashboardActionCard(
                        title = strings.homeAfterKitTitle,
                        subtitle = strings.homeAfterKitDesc,
                        icon = Icons.Default.HealthAndSafety,
                        iconBg = RiskRedContainer,
                        iconTint = RiskRedAccent,
                        cardBg = PureWhite,
                        borderColor = RiskRedAccent.copy(alpha = 0.35f),
                        testTag = "home_tile_after_kit",
                        onClick = onNavigateAfterKit
                    )
                }
            }

            // Community Reputation & Fraud Patterns Shortcut
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onNavigateReputation)
                        .testTag("home_tile_reputation"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = WarmGoldSurface),
                    border = BorderStroke(1.5.dp, WarmGold)
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = WarmGold,
                            modifier = Modifier.size(50.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = strings.homeReputationShortcut,
                                    tint = DeepForestGreen,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.homeReputationShortcut,
                                style = MaterialTheme.typography.titleMedium,
                                color = WarmGoldDeep,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.homeReputationShortcutDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open",
                            tint = WarmGoldDeep
                        )
                    }
                }
            }

            // Real Persisted Safety Activity Card (Strictly Zero Fabricated Stats)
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
                            text = strings.homeActivityTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = ForestGreen,
                            fontWeight = FontWeight.Bold
                        )
                        if (totalRealActivity == 0) {
                            Text(
                                text = strings.homeNoActivityYet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatPill(strings.homeChecksCount, checksCount, Modifier.weight(1f))
                                StatPill(strings.homeMessagesCount, msgCount, Modifier.weight(1f))
                                StatPill(strings.homeGymCount, gymCount, Modifier.weight(1f))
                                StatPill(strings.homeReportsCount, reportsCount, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun DashboardActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    cardBg: Color,
    borderColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.5.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = iconBg,
                modifier = Modifier.size(54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = iconTint,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Open $title",
                tint = ForestGreen
            )
        }
    }
}

@Composable
private fun StatPill(label: String, value: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = SoftSage.copy(alpha = 0.7f)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.headlineSmall,
                color = ForestGreen,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = DeepForestGreen,
                maxLines = 1
            )
        }
    }
}

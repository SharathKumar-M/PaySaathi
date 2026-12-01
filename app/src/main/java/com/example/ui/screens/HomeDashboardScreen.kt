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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.PaySaathiStrings
import com.example.domain.model.DataUiState
import com.example.domain.model.IncidentReportRecord
import com.example.domain.model.MessageAnalysisRecord
import com.example.domain.model.PayGuardAssessment
import com.example.domain.model.PaymentCheckRecord
import com.example.domain.model.PressureFlag
import com.example.domain.model.ScamGymProgressRecord
import com.example.ui.components.BankPaymentSheet
import com.example.ui.components.FinancialSecurity3DHero
import com.example.ui.components.GlassSurface
import com.example.ui.components.MobilePaymentSheet
import com.example.ui.components.SaathiAvatarIllustration
import com.example.ui.components.ScanQrPaymentSheet
import com.example.ui.theme.DeepDuskBlue
import com.example.ui.theme.GlassBorderColor
import com.example.ui.theme.GlassPanelFill
import com.example.ui.theme.PeachTint
import com.example.ui.theme.RiskGreenContainer
import com.example.ui.theme.RiskGreenOnContainer
import com.example.ui.theme.RiskRedContainer
import com.example.ui.theme.RiskRedOnContainer
import com.example.ui.theme.SkyTint
import com.example.ui.theme.SoftDuskShadow
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmberContainer
import com.example.viewmodel.OperationUiState

@Composable
fun HomeDashboardScreen(
    userName: String,
    language: AppLanguage,
    strings: PaySaathiStrings,
    payGuardState: OperationUiState<PayGuardAssessment>,
    paymentChecksState: DataUiState<List<PaymentCheckRecord>>,
    messageAnalysesState: DataUiState<List<MessageAnalysisRecord>>,
    scamGymState: DataUiState<List<ScamGymProgressRecord>>,
    incidentReportsState: DataUiState<List<IncidentReportRecord>>,
    isSpeaking: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onEvaluateSafety: (upiId: String, payeeName: String, amountText: String, inputMode: String, flags: List<PressureFlag>) -> Unit,
    onResetAssessment: () -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeak: () -> Unit,
    onNavigatePayGuard: () -> Unit,
    onNavigateExplainer: () -> Unit,
    onNavigateScamGym: () -> Unit,
    onNavigateAfterKit: () -> Unit,
    onNavigateReputation: () -> Unit,
    onNavigateSettings: () -> Unit
) {
    val firstName = userName.trim().split(" ").firstOrNull().orEmpty().ifBlank { "Member" }

    var showScanQrSheet by remember { mutableStateOf(false) }
    var showMobilePaySheet by remember { mutableStateOf(false) }
    var showBankPaySheet by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Bar & 3D Financial Security Hero Card
            item {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    elevation = 14.dp,
                    containerColor = GlassPanelFill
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
                            SaathiAvatarIllustration(size = 52.dp, description = "Saathi mascot")
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${strings.greetingPrefix}, $firstName",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = strings.tagline,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = onNavigateSettings,
                                modifier = Modifier
                                    .size(44.dp)
                                    .shadow(4.dp, CircleShape, ambientColor = SoftDuskShadow, spotColor = SoftDuskShadow)
                                    .testTag("home_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = strings.navSettings,
                                    tint = DeepDuskBlue,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        // 3D Financial Security Canvas Banner
                        FinancialSecurity3DHero(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            description = "3D Payment Security Shield"
                        )
                    }
                }
            }

            // VISUAL HIGHLIGHT: SEND MONEY & PAY DASHBOARD (Direct Workflows)
            item {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    elevation = 14.dp
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "Send Money & Pay",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )

                        // 2x2 Distinctive Payment Actions Grid
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                PremiumPaymentCard(
                                    title = "Scan QR",
                                    subtitle = "Pay any QR code",
                                    icon = Icons.Default.QrCodeScanner,
                                    iconBg = SkyTint,
                                    testTag = "home_action_scan_qr",
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        onResetAssessment()
                                        showScanQrSheet = true
                                    }
                                )
                                PremiumPaymentCard(
                                    title = "Pay Mobile",
                                    subtitle = "To phone / UPI ID",
                                    icon = Icons.Default.Smartphone,
                                    iconBg = PeachTint,
                                    testTag = "home_action_pay_mobile",
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        onResetAssessment()
                                        showMobilePaySheet = true
                                    }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                PremiumPaymentCard(
                                    title = "Pay Bank",
                                    subtitle = "Account & IFSC",
                                    icon = Icons.Default.AccountBalance,
                                    iconBg = PeachTint,
                                    testTag = "home_action_pay_bank",
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        onResetAssessment()
                                        showBankPaySheet = true
                                    }
                                )
                                PremiumPaymentCard(
                                    title = "History",
                                    subtitle = "View transactions",
                                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                                    iconBg = SkyTint,
                                    testTag = "home_action_payment_history",
                                    modifier = Modifier.weight(1f),
                                    onClick = onNavigatePayGuard
                                )
                            }
                        }
                    }
                }
            }

            // RECENT PAYMENTS SECTION
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Payments",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = onNavigatePayGuard,
                        modifier = Modifier.testTag("home_view_all_history_button")
                    ) {
                        Text(
                            text = "View All",
                            style = MaterialTheme.typography.labelLarge,
                            color = DeepDuskBlue,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            when (paymentChecksState) {
                is DataUiState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = DeepDuskBlue)
                    }
                }
                is DataUiState.Error -> item {
                    CompactEmptyPaymentsCard()
                }
                is DataUiState.Success -> {
                    val list = paymentChecksState.data
                    if (list.isEmpty()) {
                        item { CompactEmptyPaymentsCard() }
                    } else {
                        items(list.take(3), key = { it.id }) { record ->
                            RecentPaymentRowCard(record = record)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    // Direct Payment Workflow Sheets
    if (showScanQrSheet) {
        ScanQrPaymentSheet(
            strings = strings,
            payGuardState = payGuardState,
            onEvaluateSafety = onEvaluateSafety,
            onResetAssessment = onResetAssessment,
            onDismiss = {
                showScanQrSheet = false
                onResetAssessment()
            }
        )
    }

    if (showMobilePaySheet) {
        MobilePaymentSheet(
            strings = strings,
            payGuardState = payGuardState,
            onEvaluateSafety = onEvaluateSafety,
            onResetAssessment = onResetAssessment,
            onDismiss = {
                showMobilePaySheet = false
                onResetAssessment()
            }
        )
    }

    if (showBankPaySheet) {
        BankPaymentSheet(
            strings = strings,
            payGuardState = payGuardState,
            onEvaluateSafety = onEvaluateSafety,
            onResetAssessment = onResetAssessment,
            onDismiss = {
                showBankPaySheet = false
                onResetAssessment()
            }
        )
    }
}

@Composable
private fun PremiumPaymentCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 82.dp)
            .shadow(6.dp, RoundedCornerShape(22.dp), ambientColor = SoftDuskShadow, spotColor = SoftDuskShadow)
            .testTag(testTag),
        shape = RoundedCornerShape(22.dp),
        color = GlassPanelFill,
        border = BorderStroke(1.2.dp, GlassBorderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = iconBg,
                modifier = Modifier.size(50.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = DeepDuskBlue,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = DeepDuskBlue,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun CompactEmptyPaymentsCard() {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Text(
            text = "No recent payments yet. Previous payment checks will appear here.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.padding(18.dp)
        )
    }
}

@Composable
private fun RecentPaymentRowCard(record: PaymentCheckRecord) {
    val (statusBg, statusFg) = when (record.riskLevel.uppercase()) {
        "RED" -> RiskRedContainer to RiskRedOnContainer
        "AMBER" -> WarningAmberContainer to TextPrimary
        else -> RiskGreenContainer to RiskGreenOnContainer
    }

    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = SkyTint,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = null,
                            tint = DeepDuskBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = record.payeeName.ifBlank { record.upiId },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = record.upiId,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (record.amountInr > 0) {
                    Text(
                        text = "₹${record.amountInr.toInt()}",
                        style = MaterialTheme.typography.titleMedium,
                        color = DeepDuskBlue,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = statusBg
                ) {
                    Text(
                        text = record.riskLevel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusFg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

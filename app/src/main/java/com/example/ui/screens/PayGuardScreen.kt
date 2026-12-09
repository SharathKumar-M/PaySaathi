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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.i18n.PaySaathiStrings
import com.example.domain.model.DataUiState
import com.example.domain.model.PayGuardAssessment
import com.example.domain.model.PaymentCheckRecord
import com.example.domain.model.PressureFlag
import com.example.domain.model.RiskLevel
import com.example.ui.components.AppBackground
import com.example.ui.components.FriendlyEmptyCard
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.components.GlassSurface
import com.example.ui.components.RiskVerdictCard
import com.example.ui.components.UpiQrScannerCard
import com.example.ui.components.UpiQrScannerHero
import com.example.ui.theme.DeepDuskBlue
import com.example.ui.theme.GlassBorderColor
import com.example.ui.theme.GlassPanelFill
import com.example.ui.theme.OnPrimaryWhite
import com.example.ui.theme.PeachTint
import com.example.ui.theme.RiskAmberContainer
import com.example.ui.theme.RiskAmberOnContainer
import com.example.ui.theme.RiskGreenContainer
import com.example.ui.theme.RiskGreenOnContainer
import com.example.ui.theme.RiskRedContainer
import com.example.ui.theme.RiskRedOnContainer
import com.example.ui.theme.SkyTint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.OperationUiState

@Composable
fun PayGuardScreen(
    strings: PaySaathiStrings,
    payGuardState: OperationUiState<PayGuardAssessment>,
    isSaved: Boolean,
    isSaving: Boolean,
    historyState: DataUiState<List<PaymentCheckRecord>>,
    isSpeaking: Boolean,
    onEvaluate: (upiId: String, payeeName: String, amountText: String, inputMode: String, flags: List<PressureFlag>) -> Unit,
    onSaveCheck: () -> Unit,
    onResetAssessment: () -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeak: () -> Unit
) {
    var scanMode by remember { mutableStateOf(false) }
    var upiId by remember { mutableStateOf("") }
    var payeeName by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var lastInputMode by remember { mutableStateOf("MANUAL") }
    val selectedFlags = remember { mutableStateListOf<PressureFlag>() }

    val pressureItems = listOf(
        PressureFlag.URGENCY_CALL to strings.pressureUrgentCall,
        PressureFlag.RECEIVE_PIN_TRAP to strings.pressureReceivePin,
        PressureFlag.AUTHORITY_THREAT to strings.pressureAuthorityThreat,
        PressureFlag.REMOTE_ACCESS_APP to strings.pressureRemoteApp,
        PressureFlag.UNKNOWN_COLLECT_REQUEST to strings.pressureUnknownCollect
    )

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
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = strings.payGuardTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = strings.payGuardSubtitle,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextSecondary
                            )
                            UpiQrScannerHero(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp),
                                description = "3D Smartphone scanning UPI QR code"
                            )
                        }
                    }
                }

                // Safety notice
                item {
                    Surface(
                        shape = CircleShape,
                        color = SkyTint,
                        border = BorderStroke(1.dp, GlassBorderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = DeepDuskBlue)
                            Text(
                                text = strings.simulationOnlyNotice,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Input mode toggle: Manual UPI vs Scan QR
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = !scanMode,
                            onClick = {
                                scanMode = false
                                lastInputMode = "MANUAL"
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .testTag("pay_guard_manual_tab"),
                            shape = CircleShape,
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                            label = { Text(strings.manualEntryTab, style = MaterialTheme.typography.labelLarge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepDuskBlue,
                                selectedLabelColor = OnPrimaryWhite,
                                selectedLeadingIconColor = OnPrimaryWhite,
                                containerColor = GlassPanelFill
                            )
                        )
                        FilterChip(
                            selected = scanMode,
                            onClick = { scanMode = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .testTag("pay_guard_scan_tab"),
                            shape = CircleShape,
                            leadingIcon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null) },
                            label = { Text(strings.scanQrTab, style = MaterialTheme.typography.labelLarge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepDuskBlue,
                                selectedLabelColor = OnPrimaryWhite,
                                selectedLeadingIconColor = OnPrimaryWhite,
                                containerColor = GlassPanelFill
                            )
                        )
                    }
                }

                if (scanMode) {
                    item {
                        UpiQrScannerCard(
                            onQrScanned = { qr ->
                                upiId = qr.upiId
                                if (qr.payeeName.isNotBlank()) payeeName = qr.payeeName
                                if (qr.amount.isNotBlank()) amountText = qr.amount
                                lastInputMode = "QR"
                                scanMode = false
                                onResetAssessment()
                            }
                        )
                    }
                }

                // Manual UPI Details Card
                item {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            OutlinedTextField(
                                value = upiId,
                                onValueChange = {
                                    upiId = it
                                    onResetAssessment()
                                },
                                label = { Text(strings.upiIdLabel, style = MaterialTheme.typography.bodyLarge) },
                                placeholder = { Text(strings.upiIdPlaceholder, style = MaterialTheme.typography.bodyLarge) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pay_guard_upi_input"),
                                shape = CircleShape
                            )
                            OutlinedTextField(
                                value = payeeName,
                                onValueChange = { payeeName = it },
                                label = { Text(strings.payeeNameLabel, style = MaterialTheme.typography.bodyLarge) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pay_guard_payee_input"),
                                shape = CircleShape
                            )
                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text(strings.amountLabel, style = MaterialTheme.typography.bodyLarge) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pay_guard_amount_input"),
                                shape = CircleShape
                            )
                        }
                    }
                }

                // Pressure Detector Checklist Card
                item {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        containerColor = PeachTint
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = strings.pressureDetectorTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.pressureDetectorSubtitle,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextSecondary
                            )
                            pressureItems.forEach { (flag, label) ->
                                val checked = flag in selectedFlags
                                Surface(
                                    shape = CircleShape,
                                    color = if (checked) RiskRedContainer else GlassPanelFill,
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (checked) MaterialTheme.colorScheme.error else GlassBorderColor
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (checked) selectedFlags.remove(flag) else selectedFlags.add(flag)
                                            onResetAssessment()
                                        }
                                        .testTag("pressure_flag_${flag.code.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { isNowChecked ->
                                                if (isNowChecked) {
                                                    if (flag !in selectedFlags) selectedFlags.add(flag)
                                                } else {
                                                    selectedFlags.remove(flag)
                                                }
                                                onResetAssessment()
                                            },
                                            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.error)
                                        )
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = if (checked) RiskRedOnContainer else TextPrimary,
                                            fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Primary Evaluate CTA Button
                item {
                    val isLoading = payGuardState is OperationUiState.Loading
                    Button(
                        onClick = {
                            onEvaluate(
                                upiId,
                                payeeName,
                                amountText,
                                lastInputMode,
                                selectedFlags.toList()
                            )
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .testTag("pay_guard_check_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = DeepDuskBlue)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = OnPrimaryWhite,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(strings.checkingSafety, style = MaterialTheme.typography.labelLarge, color = OnPrimaryWhite)
                        } else {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = OnPrimaryWhite, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = strings.runSafetyCheck,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = OnPrimaryWhite
                            )
                        }
                    }
                }

                // Assessment Output
                when (payGuardState) {
                    is OperationUiState.Error -> {
                        item { FriendlyErrorCard(message = payGuardState.message) }
                    }
                    is OperationUiState.Success -> {
                        val result = payGuardState.data
                        val verdictTitle = when (result.riskLevel) {
                            RiskLevel.RED -> strings.riskRedTitle
                            RiskLevel.AMBER -> strings.riskAmberTitle
                            RiskLevel.GREEN -> strings.riskGreenTitle
                        }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                RiskVerdictCard(
                                    riskLevel = result.riskLevel,
                                    title = verdictTitle,
                                    score = result.riskScore,
                                    guidance = result.recommendedGuidance,
                                    reasons = result.reasons,
                                    extraNotice = if (result.unreportedPayee) {
                                        "${strings.unreportedPayeeNotice}\nEngine: ${result.sourceEngine}"
                                    } else {
                                        "Reported by ${result.uniqueReporters} different PaySaathi users (${result.reportRiskLevel.name}).\n${strings.validationDisclaimer}\nEngine: ${result.sourceEngine}"
                                    },
                                    strings = strings,
                                    isSpeaking = isSpeaking,
                                    onSpeak = onSpeak,
                                    onStopSpeak = onStopSpeak,
                                    mlApplicable = result.mlApplicable,
                                    mlProbability = result.mlProbability
                                )

                                OutlinedButton(
                                    onClick = onSaveCheck,
                                    enabled = !isSaved && !isSaving,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .testTag("pay_guard_save_check_button"),
                                    shape = CircleShape,
                                    border = BorderStroke(1.5.dp, DeepDuskBlue)
                                ) {
                                    if (isSaving) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text(strings.checkingSafety, style = MaterialTheme.typography.labelLarge)
                                    } else if (isSaved) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = DeepDuskBlue)
                                        Spacer(Modifier.width(8.dp))
                                        Text(strings.savedSuccessfully, color = DeepDuskBlue, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    } else {
                                        Text(strings.saveCheckHistory, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    else -> Unit
                }

                // History Section
                item {
                    Text(
                        text = strings.homeActivityTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                when (historyState) {
                    is DataUiState.Loading -> item {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                    is DataUiState.Error -> item {
                        FriendlyErrorCard(message = historyState.message)
                    }
                    is DataUiState.Success -> {
                        val list = historyState.data
                        if (list.isEmpty()) {
                            item {
                                FriendlyEmptyCard(
                                    title = strings.homeNoActivityYet,
                                    body = strings.payGuardSubtitle
                                )
                            }
                        } else {
                            items(list, key = { it.id }) { item ->
                                HistoryRowCard(item)
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun HistoryRowCard(item: PaymentCheckRecord) {
    val (bg, fg) = when (item.riskLevel.uppercase()) {
        "RED" -> RiskRedContainer to RiskRedOnContainer
        "AMBER" -> RiskAmberContainer to RiskAmberOnContainer
        else -> RiskGreenContainer to RiskGreenOnContainer
    }
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.upiId,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                if (item.payeeName.isNotBlank()) {
                    Text(
                        text = item.payeeName,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                }
                if (item.amountInr > 0) {
                    Text(
                        text = "₹${item.amountInr}",
                        style = MaterialTheme.typography.labelLarge,
                        color = DeepDuskBlue,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = bg
            ) {
                Text(
                    text = item.riskLevel,
                    style = MaterialTheme.typography.labelMedium,
                    color = fg,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
    }
}

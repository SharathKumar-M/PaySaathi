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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.ui.components.FriendlyEmptyCard
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.components.RiskVerdictCard
import com.example.ui.components.UpiQrScannerCard
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RiskAmberContainer
import com.example.ui.theme.RiskAmberOnContainer
import com.example.ui.theme.RiskGreenContainer
import com.example.ui.theme.RiskGreenOnContainer
import com.example.ui.theme.RiskRedContainer
import com.example.ui.theme.RiskRedOnContainer
import com.example.ui.theme.SoftSage
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldSurface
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

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.payGuardTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = ForestGreen,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.payGuardSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Simulation-only safety notice
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SoftSage,
                    border = BorderStroke(1.dp, ForestGreen.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = ForestGreen)
                        Text(
                            text = strings.simulationOnlyNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Input mode toggle: Manual UPI vs Scan QR (CameraX + ML Kit)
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
                            .heightIn(min = 50.dp)
                            .testTag("pay_guard_manual_tab"),
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        label = { Text(strings.manualEntryTab, style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ForestGreen,
                            selectedLabelColor = PureWhite,
                            selectedLeadingIconColor = PureWhite,
                            containerColor = PureWhite
                        )
                    )
                    FilterChip(
                        selected = scanMode,
                        onClick = { scanMode = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("pay_guard_scan_tab"),
                        leadingIcon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null) },
                        label = { Text(strings.scanQrTab, style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ForestGreen,
                            selectedLabelColor = PureWhite,
                            selectedLeadingIconColor = PureWhite,
                            containerColor = PureWhite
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
                        OutlinedTextField(
                            value = upiId,
                            onValueChange = {
                                upiId = it
                                onResetAssessment()
                            },
                            label = { Text(strings.upiIdLabel) },
                            placeholder = { Text(strings.upiIdPlaceholder) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pay_guard_upi_input"),
                            shape = RoundedCornerShape(16.dp)
                        )
                        OutlinedTextField(
                            value = payeeName,
                            onValueChange = { payeeName = it },
                            label = { Text(strings.payeeNameLabel) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pay_guard_payee_input"),
                            shape = RoundedCornerShape(16.dp)
                        )
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text(strings.amountLabel) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pay_guard_amount_input"),
                            shape = RoundedCornerShape(16.dp)
                        )
                    }
                }
            }

            // Pressure Detector Checklist Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = WarmGoldSurface),
                    border = BorderStroke(1.5.dp, WarmGold)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.pressureDetectorTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = RiskAmberOnContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.pressureDetectorSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = RiskAmberOnContainer
                        )
                        pressureItems.forEach { (flag, label) ->
                            val checked = flag in selectedFlags
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (checked) RiskRedContainer else PureWhite,
                                border = BorderStroke(
                                    1.dp,
                                    if (checked) MaterialTheme.colorScheme.error else SoftSage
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
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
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
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Primary Evaluate CTA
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
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = PureWhite,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(strings.checkingSafety, style = MaterialTheme.typography.titleMedium)
                    } else {
                        Icon(Icons.Default.Shield, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = strings.runSafetyCheck,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Assessment Output (Green / Amber / Red)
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
                                    "Engine: ${result.sourceEngine}"
                                },
                                strings = strings,
                                isSpeaking = isSpeaking,
                                onSpeak = onSpeak,
                                onStopSpeak = onStopSpeak
                            )

                            if (isSaved) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = RiskGreenContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ForestGreen)
                                        Text(
                                            text = strings.savedSuccessfully,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = RiskGreenOnContainer
                                        )
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onSaveCheck,
                                    enabled = !isSaving,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .testTag("pay_guard_save_button"),
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.5.dp, ForestGreen)
                                ) {
                                    Text(
                                        text = if (isSaving) "Saving..." else strings.saveCheckHistory,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ForestGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
                else -> Unit
            }

            // Recent Payment Checks from Firestore
            item {
                Text(
                    text = "Recent Payment Safety Checks",
                    style = MaterialTheme.typography.titleLarge,
                    color = ForestGreen,
                    fontWeight = FontWeight.Bold
                )
            }

            when (historyState) {
                is DataUiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = ForestGreen)
                        }
                    }
                }
                is DataUiState.Error -> {
                    item { FriendlyErrorCard(message = historyState.message) }
                }
                is DataUiState.Success -> {
                    if (historyState.data.isEmpty()) {
                        item {
                            FriendlyEmptyCard(
                                title = "No Saved Payment Checks Yet",
                                body = "When you check a UPI ID or QR code and tap Save, it will appear here for your reference."
                            )
                        }
                    } else {
                        items(historyState.data.take(10), key = { it.id }) { check ->
                            val level = RiskLevel.fromRaw(check.riskLevel)
                            val (pillBg, pillFg) = when (level) {
                                RiskLevel.RED -> RiskRedContainer to RiskRedOnContainer
                                RiskLevel.AMBER -> RiskAmberContainer to RiskAmberOnContainer
                                RiskLevel.GREEN -> RiskGreenContainer to RiskGreenOnContainer
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                border = BorderStroke(1.dp, SoftSage)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = check.upiId,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = buildString {
                                                append(check.inputMode)
                                                if (check.amountInr > 0) append(" • ₹${check.amountInr.toInt()}")
                                                append(" • Score ${check.riskScore}/100")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = pillBg
                                    ) {
                                        Text(
                                            text = level.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = pillFg,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

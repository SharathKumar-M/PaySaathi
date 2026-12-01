package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.core.i18n.PaySaathiStrings
import com.example.core.payment.UpiPaymentIntentHelper
import com.example.domain.model.PayGuardAssessment
import com.example.domain.model.PressureFlag
import com.example.domain.model.RiskLevel
import com.example.domain.model.UpiQrPayload
import com.example.domain.risk.FraudRiskEngine
import com.example.ui.theme.DeepDuskBlue
import com.example.ui.theme.GlassBorderColor
import com.example.ui.theme.OnPrimaryWhite
import com.example.ui.theme.PearlWhite
import com.example.ui.theme.RiskRedAccent
import com.example.ui.theme.SkyTint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.OperationUiState

/**
 * Direct Scan QR Payment Workflow Sheet for Home.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanQrPaymentSheet(
    strings: PaySaathiStrings,
    payGuardState: OperationUiState<PayGuardAssessment>,
    onEvaluateSafety: (upiId: String, payeeName: String, amountText: String, inputMode: String, flags: List<PressureFlag>) -> Unit,
    onResetAssessment: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var scannedPayload by remember { mutableStateOf<UpiQrPayload?>(null) }
    var amountDraft by remember { mutableStateOf("") }
    var noteDraft by remember { mutableStateOf("") }
    var intentError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PearlWhite,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = DeepDuskBlue, modifier = Modifier.size(28.dp))
                    Text(
                        text = "Scan UPI QR Code",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("scan_qr_close_button")) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            if (scannedPayload == null) {
                // Step 1: Camera QR Scanner View
                UpiQrScannerCard(
                    onQrScanned = { payload ->
                        scannedPayload = payload
                        amountDraft = payload.amount
                        noteDraft = payload.note
                        intentError = null
                        onEvaluateSafety(
                            payload.upiId,
                            payload.payeeName,
                            payload.amount,
                            "QR",
                            emptyList()
                        )
                    }
                )
            } else {
                // Step 2: Payment Confirmation & Pay Guard Assessment
                val payload = scannedPayload!!
                Text(
                    text = "Recipient Details",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = payload.upiId,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Recipient UPI ID", style = MaterialTheme.typography.bodyLarge) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                )

                if (payload.payeeName.isNotBlank()) {
                    OutlinedTextField(
                        value = payload.payeeName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Recipient Name", style = MaterialTheme.typography.bodyLarge) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = amountDraft,
                    onValueChange = { input ->
                        amountDraft = input.filter { it.isDigit() || it == '.' }
                        onEvaluateSafety(payload.upiId, payload.payeeName, amountDraft, "QR", emptyList())
                    },
                    label = { Text("Amount (INR)", style = MaterialTheme.typography.bodyLarge) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(color = DeepDuskBlue),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                )

                // Pay Guard Risk Result Card
                when (payGuardState) {
                    is OperationUiState.Loading -> CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    is OperationUiState.Error -> FriendlyErrorCard(message = payGuardState.message)
                    is OperationUiState.Success -> {
                        val result = payGuardState.data
                        val verdictTitle = when (result.riskLevel) {
                            RiskLevel.RED -> strings.riskRedTitle
                            RiskLevel.AMBER -> strings.riskAmberTitle
                            RiskLevel.GREEN -> strings.riskGreenTitle
                        }
                        RiskVerdictCard(
                            riskLevel = result.riskLevel,
                            title = verdictTitle,
                            score = result.riskScore,
                            guidance = result.recommendedGuidance,
                            reasons = result.reasons,
                            extraNotice = null,
                            strings = strings,
                            isSpeaking = false,
                            onSpeak = {},
                            onStopSpeak = {}
                        )
                    }
                    else -> Unit
                }

                if (!intentError.isNullOrBlank()) {
                    FriendlyErrorCard(message = intentError!!)
                }

                // Proceed to Pay via UPI App Intent
                Button(
                    onClick = {
                        UpiPaymentIntentHelper.launchUpiIntent(
                            context = context,
                            upiId = payload.upiId,
                            payeeName = payload.payeeName,
                            amountText = amountDraft,
                            note = noteDraft,
                            onError = { err -> intentError = err }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .testTag("scan_qr_proceed_pay_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = DeepDuskBlue)
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = OnPrimaryWhite, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Pay via UPI App (GPay / PhonePe / Paytm)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = OnPrimaryWhite
                    )
                }

                OutlinedButton(
                    onClick = {
                        scannedPayload = null
                        onResetAssessment()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    shape = CircleShape,
                    border = BorderStroke(1.2.dp, DeepDuskBlue)
                ) {
                    Text("Scan Another QR Code", style = MaterialTheme.typography.labelLarge, color = DeepDuskBlue)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/**
 * Direct Mobile Payment Workflow Sheet for Home.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MobilePaymentSheet(
    strings: PaySaathiStrings,
    payGuardState: OperationUiState<PayGuardAssessment>,
    onEvaluateSafety: (upiId: String, payeeName: String, amountText: String, inputMode: String, flags: List<PressureFlag>) -> Unit,
    onResetAssessment: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mobileInput by remember { mutableStateOf("") }
    var amountDraft by remember { mutableStateOf("") }
    var noteDraft by remember { mutableStateOf("") }
    var intentError by remember { mutableStateOf<String?>(null) }

    val cleanDigits = mobileInput.filter { it.isDigit() }.take(10)
    val isValidMobile = cleanDigits.length == 10 && cleanDigits.first() in '6'..'9'
    val resolvedUpiId = if (isValidMobile) "$cleanDigits@paytm" else ""

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PearlWhite,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Smartphone, contentDescription = null, tint = DeepDuskBlue, modifier = Modifier.size(28.dp))
                    Text(
                        text = "Pay to Mobile Number",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("mobile_pay_close_button")) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            OutlinedTextField(
                value = mobileInput,
                onValueChange = { input ->
                    val filtered = input.filter { it.isDigit() }.take(10)
                    mobileInput = filtered
                    intentError = null
                    if (filtered.length == 10 && filtered.first() in '6'..'9') {
                        val upi = "$filtered@paytm"
                        onEvaluateSafety(upi, "", amountDraft, "MANUAL", emptyList())
                    } else {
                        onResetAssessment()
                    }
                },
                label = { Text("10-Digit Mobile Number", style = MaterialTheme.typography.bodyLarge) },
                placeholder = { Text("e.g. 9876543210", style = MaterialTheme.typography.bodyLarge) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            )

            if (isValidMobile) {
                Surface(
                    shape = CircleShape,
                    color = SkyTint
                ) {
                    Text(
                        text = "Resolved UPI Number: $resolvedUpiId",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DeepDuskBlue,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            OutlinedTextField(
                value = amountDraft,
                onValueChange = { input ->
                    amountDraft = input.filter { it.isDigit() || it == '.' }
                    if (isValidMobile) {
                        onEvaluateSafety(resolvedUpiId, "", amountDraft, "MANUAL", emptyList())
                    }
                },
                label = { Text("Amount (INR)", style = MaterialTheme.typography.bodyLarge) },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(color = DeepDuskBlue),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            )

            when (payGuardState) {
                is OperationUiState.Loading -> CircularProgressIndicator(modifier = Modifier.size(28.dp))
                is OperationUiState.Error -> FriendlyErrorCard(message = payGuardState.message)
                is OperationUiState.Success -> {
                    val result = payGuardState.data
                    val verdictTitle = when (result.riskLevel) {
                        RiskLevel.RED -> strings.riskRedTitle
                        RiskLevel.AMBER -> strings.riskAmberTitle
                        RiskLevel.GREEN -> strings.riskGreenTitle
                    }
                    RiskVerdictCard(
                        riskLevel = result.riskLevel,
                        title = verdictTitle,
                        score = result.riskScore,
                        guidance = result.recommendedGuidance,
                        reasons = result.reasons,
                        extraNotice = null,
                        strings = strings,
                        isSpeaking = false,
                        onSpeak = {},
                        onStopSpeak = {}
                    )
                }
                else -> Unit
            }

            if (!intentError.isNullOrBlank()) {
                FriendlyErrorCard(message = intentError!!)
            }

            Button(
                onClick = {
                    UpiPaymentIntentHelper.launchUpiIntent(
                        context = context,
                        upiId = resolvedUpiId,
                        payeeName = "",
                        amountText = amountDraft,
                        note = noteDraft,
                        onError = { err -> intentError = err }
                    )
                },
                enabled = isValidMobile && amountDraft.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .testTag("mobile_pay_proceed_button"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = DeepDuskBlue)
            ) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = OnPrimaryWhite, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Pay via UPI App (GPay / PhonePe / Paytm)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = OnPrimaryWhite
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

/**
 * Direct Bank Payment Workflow Sheet for Home.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankPaymentSheet(
    strings: PaySaathiStrings,
    payGuardState: OperationUiState<PayGuardAssessment>,
    onEvaluateSafety: (upiId: String, payeeName: String, amountText: String, inputMode: String, flags: List<PressureFlag>) -> Unit,
    onResetAssessment: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var payeeName by remember { mutableStateOf("") }
    var accountNumber by remember { mutableStateOf("") }
    var confirmAccount by remember { mutableStateOf("") }
    var ifscCode by remember { mutableStateOf("") }
    var amountDraft by remember { mutableStateOf("") }
    var intentError by remember { mutableStateOf<String?>(null) }

    val isAccountMatching = accountNumber.isNotBlank() && accountNumber == confirmAccount
    val isIfscValid = ifscCode.trim().length == 11
    val isFormValid = payeeName.isNotBlank() && isAccountMatching && isIfscValid && amountDraft.isNotBlank()
    val bankUpiId = if (isFormValid) "${accountNumber.trim()}@${ifscCode.trim().lowercase()}.ifsc.npci" else ""

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PearlWhite,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.AccountBalance, contentDescription = null, tint = DeepDuskBlue, modifier = Modifier.size(28.dp))
                    Text(
                        text = "Pay to Bank Account",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("bank_pay_close_button")) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            OutlinedTextField(
                value = payeeName,
                onValueChange = { payeeName = it },
                label = { Text("Beneficiary Name", style = MaterialTheme.typography.bodyLarge) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = accountNumber,
                onValueChange = { accountNumber = it.filter { ch -> ch.isLetterOrDigit() } },
                label = { Text("Account Number", style = MaterialTheme.typography.bodyLarge) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = confirmAccount,
                onValueChange = { confirmAccount = it.filter { ch -> ch.isLetterOrDigit() } },
                label = { Text("Confirm Account Number", style = MaterialTheme.typography.bodyLarge) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = ifscCode,
                onValueChange = {
                    ifscCode = it.uppercase().take(11)
                    if (isFormValid) {
                        onEvaluateSafety(bankUpiId, payeeName, amountDraft, "MANUAL", emptyList())
                    }
                },
                label = { Text("IFSC Code (e.g. SBIN0001234)", style = MaterialTheme.typography.bodyLarge) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = amountDraft,
                onValueChange = { input ->
                    amountDraft = input.filter { it.isDigit() || it == '.' }
                    if (isFormValid) {
                        onEvaluateSafety(bankUpiId, payeeName, amountDraft, "MANUAL", emptyList())
                    }
                },
                label = { Text("Transfer Amount (INR)", style = MaterialTheme.typography.bodyLarge) },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(color = DeepDuskBlue),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            )

            when (payGuardState) {
                is OperationUiState.Loading -> CircularProgressIndicator(modifier = Modifier.size(28.dp))
                is OperationUiState.Error -> FriendlyErrorCard(message = payGuardState.message)
                is OperationUiState.Success -> {
                    val result = payGuardState.data
                    val verdictTitle = when (result.riskLevel) {
                        RiskLevel.RED -> strings.riskRedTitle
                        RiskLevel.AMBER -> strings.riskAmberTitle
                        RiskLevel.GREEN -> strings.riskGreenTitle
                    }
                    RiskVerdictCard(
                        riskLevel = result.riskLevel,
                        title = verdictTitle,
                        score = result.riskScore,
                        guidance = result.recommendedGuidance,
                        reasons = result.reasons,
                        extraNotice = null,
                        strings = strings,
                        isSpeaking = false,
                        onSpeak = {},
                        onStopSpeak = {}
                    )
                }
                else -> Unit
            }

            if (!intentError.isNullOrBlank()) {
                FriendlyErrorCard(message = intentError!!)
            }

            Button(
                onClick = {
                    UpiPaymentIntentHelper.launchUpiIntent(
                        context = context,
                        upiId = bankUpiId,
                        payeeName = payeeName,
                        amountText = amountDraft,
                        note = "Bank Transfer via PaySaathi",
                        onError = { err -> intentError = err }
                    )
                },
                enabled = isFormValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .testTag("bank_pay_proceed_button"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = DeepDuskBlue)
            ) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = OnPrimaryWhite, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Pay via UPI App (GPay / PhonePe / Paytm)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = OnPrimaryWhite
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

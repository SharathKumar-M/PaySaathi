package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.evidence.EvidenceFileHelper
import com.example.core.i18n.PaySaathiStrings
import com.example.domain.model.DataUiState
import com.example.domain.model.EvidenceKind
import com.example.domain.model.EvidenceValidationReportResult
import com.example.domain.model.IdentifierType
import com.example.domain.model.IncidentReportRecord
import com.example.domain.model.ReportRiskLevel
import com.example.domain.model.ScamCategories
import com.example.domain.model.SelectedEvidenceItem
import com.example.domain.model.ValidationFieldError
import com.example.ui.components.AppBackground
import com.example.ui.components.EmergencyAfterKit3D
import com.example.ui.components.EvidenceCameraCaptureDialog
import com.example.ui.components.FriendlyEmptyCard
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.components.GlassSurface
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepDuskBlue
import com.example.ui.theme.GlassBorderColor
import com.example.ui.theme.OnPrimaryWhite
import com.example.ui.theme.PeachTint
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RiskAmberAccent
import com.example.ui.theme.RiskAmberContainer
import com.example.ui.theme.RiskAmberOnContainer
import com.example.ui.theme.RiskGreenAccent
import com.example.ui.theme.RiskGreenContainer
import com.example.ui.theme.RiskGreenOnContainer
import com.example.ui.theme.RiskRedAccent
import com.example.ui.theme.RiskRedContainer
import com.example.ui.theme.RiskRedOnContainer
import com.example.ui.theme.SkyTint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.OperationUiState
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AfterKitScreen(
    strings: PaySaathiStrings,
    reportsState: DataUiState<List<IncidentReportRecord>>,
    isSubmitting: Boolean,
    validationState: OperationUiState<EvidenceValidationReportResult>,
    onSubmitValidatedReport: (
        suspectIdentifier: String,
        identifierType: IdentifierType,
        scamCategory: String,
        incidentDatetimeIso: String?,
        rawDescription: String,
        paymentMade: Boolean,
        amountLostText: String,
        transactionReference: String,
        shareToReputation: Boolean,
        evidenceItems: List<SelectedEvidenceItem>,
        onSuccess: () -> Unit
    ) -> Unit,
    onMarkResolved: (String) -> Unit,
    onClearValidationState: () -> Unit
) {
    val context = LocalContext.current

    // Section A: Recipient Details
    var suspectIdentifier by remember { mutableStateOf("") }
    var identifierType by remember { mutableStateOf(IdentifierType.UPI) }
    var selectedCategory by remember { mutableStateOf(ScamCategories.all.first()) }
    var incidentEpochMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var includeIncidentDateTime by remember { mutableStateOf(true) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    // Section B: Incident Details
    var description by remember { mutableStateOf("") }
    var paymentMade by remember { mutableStateOf(false) }
    var amountLostText by remember { mutableStateOf("") }
    var transactionReference by remember { mutableStateOf("") }

    // Section C: Supporting Evidence
    var defaultEvidenceKind by remember { mutableStateOf(EvidenceKind.CHAT_SCREENSHOT) }
    var selectedEvidence by remember { mutableStateOf<List<SelectedEvidenceItem>>(emptyList()) }
    var localEvidenceError by remember { mutableStateOf<String?>(null) }
    var showCameraDialog by remember { mutableStateOf(false) }
    var replaceTargetId by remember { mutableStateOf<String?>(null) }

    // Section D: Consent
    var shareToReputation by remember { mutableStateOf(true) }

    val activeValidationErrors: List<ValidationFieldError> = remember(validationState) {
        val successVal = (validationState as? OperationUiState.Success)?.data
        if (successVal != null && !successVal.validationPassed) successVal.errors else emptyList()
    }
    val errorFields = remember(activeValidationErrors) {
        activeValidationErrors.map { it.field.lowercase() }.toSet()
    }

    val multiPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(EvidenceFileHelper.MAX_EVIDENCE_FILES)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        localEvidenceError = null
        onClearValidationState()
        val remainingSlots = (EvidenceFileHelper.MAX_EVIDENCE_FILES - selectedEvidence.size).coerceAtLeast(0)
        if (remainingSlots == 0) {
            localEvidenceError = "Maximum ${EvidenceFileHelper.MAX_EVIDENCE_FILES} evidence images allowed."
            return@rememberLauncherForActivityResult
        }

        val added = mutableListOf<SelectedEvidenceItem>()
        var runningTotal = selectedEvidence.sumOf { it.sizeBytes }
        for (uri in uris.take(remainingSlots)) {
            val inspected = EvidenceFileHelper.inspectSelectedUri(context, uri, defaultEvidenceKind)
            inspected.fold(
                onSuccess = { item ->
                    if (runningTotal + item.sizeBytes > EvidenceFileHelper.MAX_TOTAL_SIZE_BYTES) {
                        localEvidenceError = "Total upload size cannot exceed 15 MB."
                    } else {
                        runningTotal += item.sizeBytes
                        added += item
                    }
                },
                onFailure = { err ->
                    localEvidenceError = err.localizedMessage ?: "Selected image is invalid."
                }
            )
        }
        if (uris.size > remainingSlots && localEvidenceError == null) {
            localEvidenceError = "Only ${EvidenceFileHelper.MAX_EVIDENCE_FILES} evidence files can be attached per report."
        }
        if (added.isNotEmpty()) {
            selectedEvidence = selectedEvidence + added
        }
    }

    val replacePhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val targetId = replaceTargetId
        replaceTargetId = null
        if (uri == null || targetId == null) return@rememberLauncherForActivityResult
        localEvidenceError = null
        onClearValidationState()

        val existingItem = selectedEvidence.firstOrNull { it.id == targetId } ?: return@rememberLauncherForActivityResult
        val inspected = EvidenceFileHelper.inspectSelectedUri(context, uri, existingItem.kind)
        inspected.fold(
            onSuccess = { replacement ->
                val totalWithoutOld = selectedEvidence.filterNot { it.id == targetId }.sumOf { it.sizeBytes }
                if (totalWithoutOld + replacement.sizeBytes > EvidenceFileHelper.MAX_TOTAL_SIZE_BYTES) {
                    localEvidenceError = "Total upload size cannot exceed 15 MB."
                } else {
                    EvidenceFileHelper.deleteCaptureUriIfPrivateCache(context, existingItem.uriString)
                    selectedEvidence = selectedEvidence.map { if (it.id == targetId) replacement else it }
                }
            },
            onFailure = { err ->
                localEvidenceError = err.localizedMessage ?: "Replacement image is invalid."
            }
        )
    }

    val emergencySteps = remember {
        listOf(
            "1. Call 1930 immediately (National Cyber Crime Helpline) within the golden hour.",
            "2. Call your bank's official helpline on the back of your debit card to block UPI / cards.",
            "3. Save screenshots of the chat, scammer UPI ID, phone number, and UTR / transaction reference.",
            "4. File an official complaint at cybercrime.gov.in with your bank statement.",
            "5. Beware of fake 'recovery agents' — no genuine official charges money to recover stolen funds."
        )
    }

    if (showCameraDialog) {
        EvidenceCameraCaptureDialog(
            defaultKind = defaultEvidenceKind,
            onCaptured = { item ->
                showCameraDialog = false
                localEvidenceError = null
                onClearValidationState()
                val currentTotal = selectedEvidence.sumOf { it.sizeBytes }
                when {
                    selectedEvidence.size >= EvidenceFileHelper.MAX_EVIDENCE_FILES -> {
                        EvidenceFileHelper.deleteCaptureUriIfPrivateCache(context, item.uriString)
                        localEvidenceError = "Maximum ${EvidenceFileHelper.MAX_EVIDENCE_FILES} evidence files allowed."
                    }
                    currentTotal + item.sizeBytes > EvidenceFileHelper.MAX_TOTAL_SIZE_BYTES -> {
                        EvidenceFileHelper.deleteCaptureUriIfPrivateCache(context, item.uriString)
                        localEvidenceError = "Total upload size cannot exceed 15 MB."
                    }
                    else -> {
                        selectedEvidence = selectedEvidence + item
                    }
                }
            },
            onDismiss = { showCameraDialog = false }
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = incidentEpochMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis <= System.currentTimeMillis() + 86_400_000L
                }
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val pickedMillis = datePickerState.selectedDateMillis
                    if (pickedMillis != null) {
                        incidentEpochMillis = mergeDateIntoEpochMillis(incidentEpochMillis, pickedMillis)
                        includeIncidentDateTime = true
                        onClearValidationState()
                    }
                    showDatePicker = false
                }) {
                    Text("OK", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val cal = remember(incidentEpochMillis) {
            Calendar.getInstance().apply { timeInMillis = incidentEpochMillis }
        }
        val timePickerState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Incident Time", fontWeight = FontWeight.Bold) },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(onClick = {
                    incidentEpochMillis = mergeTimeIntoEpochMillis(
                        incidentEpochMillis,
                        timePickerState.hour,
                        timePickerState.minute
                    )
                    includeIncidentDateTime = true
                    onClearValidationState()
                    showTimePicker = false
                }) {
                    Text("OK", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }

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
                                text = strings.afterKitTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.afterKitSubtitle,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextSecondary
                            )
                            EmergencyAfterKit3D(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp),
                                description = "3D Emergency Hotline and Card Freeze"
                            )
                        }
                    }
                }

                // Urgent 1930 Emergency Call Card
                item {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = RiskRedContainer,
                        border = BorderStroke(2.dp, DangerRed),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = strings.emergencyStepsTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = RiskRedOnContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Button(
                                onClick = {
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:1930"))
                                    context.startActivity(dialIntent)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 58.dp)
                                    .testTag("after_kit_call_1930_button"),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                            ) {
                                Icon(Icons.Default.Call, contentDescription = null, tint = OnPrimaryWhite, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = strings.call1930Now,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = OnPrimaryWhite
                                )
                            }
                            emergencySteps.forEach { step ->
                                Text(
                                    text = step,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = RiskRedOnContainer
                                )
                            }
                        }
                    }
                }

                // Safety Guarantee Banner (Never asks for UPI PIN, OTP, CVV, MPIN, Password)
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = SkyTint,
                        border = BorderStroke(1.dp, GlassBorderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = DeepDuskBlue)
                            Text(
                                text = strings.neverAskPinNotice,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Phase 10 Automated Evidence Validation Reporting Form
                item {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.ReportProblem, contentDescription = null, tint = DeepDuskBlue, modifier = Modifier.size(28.dp))
                                Text(
                                    text = strings.reportIncidentTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // --- SECTION A: RECIPIENT DETAILS ---
                            SectionHeaderBadge(step = "A", title = "Recipient Details")

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IdentifierType.reportSupportedTypes.forEach { type ->
                                    FilterChip(
                                        selected = identifierType == type,
                                        onClick = {
                                            identifierType = type
                                            onClearValidationState()
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("after_kit_type_${type.name.lowercase()}"),
                                        shape = CircleShape,
                                        label = { Text(type.name, style = MaterialTheme.typography.labelLarge) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = DeepDuskBlue,
                                            selectedLabelColor = OnPrimaryWhite
                                        )
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = suspectIdentifier,
                                onValueChange = {
                                    suspectIdentifier = it
                                    onClearValidationState()
                                },
                                label = { Text(strings.suspectIdentifierLabel, style = MaterialTheme.typography.bodyLarge) },
                                placeholder = {
                                    Text(
                                        if (identifierType == IdentifierType.UPI) "e.g., scammer@okicici" else "e.g., +919876543210",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                },
                                isError = "suspect_identifier" in errorFields || "identifier_type" in errorFields,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("after_kit_identifier_input"),
                                shape = CircleShape
                            )

                            Text(
                                text = strings.scamCategoryLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ScamCategories.all.forEach { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat,
                                        onClick = {
                                            selectedCategory = cat
                                            if (cat == "QR_SCAM") {
                                                defaultEvidenceKind = EvidenceKind.UPI_QR
                                            }
                                            onClearValidationState()
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier.testTag("after_kit_category_${cat.lowercase()}"),
                                        label = { Text(ScamCategories.displayLabel(cat), style = MaterialTheme.typography.bodySmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = DeepDuskBlue,
                                            selectedLabelColor = OnPrimaryWhite
                                        )
                                    )
                                }
                            }

                            // Incident Date & Time
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = strings.incidentDateTimeLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if ("incident_datetime" in errorFields) DangerRed else TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = if ("incident_datetime" in errorFields) RiskRedContainer else PureWhite,
                                    border = BorderStroke(
                                        1.2.dp,
                                        if ("incident_datetime" in errorFields) DangerRed else GlassBorderColor
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = if (includeIncidentDateTime) {
                                                formatDisplayDateTime(incidentEpochMillis)
                                            } else {
                                                "Date/time omitted (optional)"
                                            },
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { showDatePicker = true },
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("after_kit_pick_date_button")
                                            ) {
                                                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Date", style = MaterialTheme.typography.labelMedium)
                                            }
                                            OutlinedButton(
                                                onClick = { showTimePicker = true },
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("after_kit_pick_time_button")
                                            ) {
                                                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Time", style = MaterialTheme.typography.labelMedium)
                                            }
                                            TextButton(
                                                onClick = {
                                                    incidentEpochMillis = System.currentTimeMillis()
                                                    includeIncidentDateTime = true
                                                    onClearValidationState()
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Now", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }

                            // --- SECTION B: INCIDENT DETAILS ---
                            SectionHeaderBadge(step = "B", title = "Incident Details")

                            OutlinedTextField(
                                value = description,
                                onValueChange = {
                                    description = it
                                    onClearValidationState()
                                },
                                label = { Text(strings.incidentDetailsLabel, style = MaterialTheme.typography.bodyLarge) },
                                minLines = 3,
                                maxLines = 6,
                                isError = "incident_description" in errorFields,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("after_kit_details_input"),
                                shape = RoundedCornerShape(20.dp)
                            )

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = SkyTint,
                                border = BorderStroke(1.dp, GlassBorderColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.paymentMadeQuestion,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = if (paymentMade) {
                                                "Completed payment: enter amount lost and attach a receipt or UPI QR."
                                            } else {
                                                "Attempted scam: no payment receipt needed — attach chat, SMS, call, or QR screenshot."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                    Switch(
                                        checked = paymentMade,
                                        onCheckedChange = { checked ->
                                            paymentMade = checked
                                            if (checked && defaultEvidenceKind == EvidenceKind.CHAT_SCREENSHOT) {
                                                defaultEvidenceKind = EvidenceKind.PAYMENT_RECEIPT
                                            }
                                            onClearValidationState()
                                        },
                                        modifier = Modifier.testTag("after_kit_payment_made_switch"),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = OnPrimaryWhite,
                                            checkedTrackColor = DeepDuskBlue
                                        )
                                    )
                                }
                            }

                            if (paymentMade) {
                                OutlinedTextField(
                                    value = amountLostText,
                                    onValueChange = {
                                        amountLostText = it.filter { ch -> ch.isDigit() || ch == '.' }
                                        onClearValidationState()
                                    },
                                    label = { Text(strings.amountLostLabel, style = MaterialTheme.typography.bodyLarge) },
                                    placeholder = { Text("e.g., 5000", style = MaterialTheme.typography.bodyMedium) },
                                    isError = "amount_lost_inr" in errorFields,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("after_kit_amount_input"),
                                    shape = CircleShape
                                )
                            }

                            OutlinedTextField(
                                value = transactionReference,
                                onValueChange = {
                                    transactionReference = it
                                    onClearValidationState()
                                },
                                label = { Text(strings.transactionRefLabel, style = MaterialTheme.typography.bodyLarge) },
                                placeholder = { Text("e.g., 12-digit UTR or UPI Ref", style = MaterialTheme.typography.bodyMedium) },
                                isError = "transaction_reference" in errorFields,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("after_kit_txn_ref_input"),
                                shape = CircleShape
                            )

                            // --- SECTION C: SUPPORTING EVIDENCE ---
                            SectionHeaderBadge(step = "C", title = strings.supportingEvidenceTitle)

                            val guidanceText = when {
                                identifierType == IdentifierType.PHONE && selectedCategory == "QR_SCAM" ->
                                    "Phone reports require a call-log, SMS, or chat screenshot showing the phone number. You may also attach the UPI QR image as additional context."
                                identifierType == IdentifierType.PHONE ->
                                    "Phone reports require a call-log, SMS, or chat screenshot visibly showing the reported phone number. A UPI QR alone cannot establish phone ownership."
                                selectedCategory == "QR_SCAM" ->
                                    "QR code scams require at least one UPI QR image (UPI_QR). The backend decodes the QR UPI ID and checks it against the reported identifier."
                                paymentMade ->
                                    "Completed payment reports require a Payment Receipt or UPI QR image matching the recipient and amount."
                                else ->
                                    "No payment receipt required for an attempted scam. Attach a WhatsApp/chat, SMS, call log, or QR image."
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if ("evidence_file" in errorFields || "evidence_files" in errorFields || "evidence_kind" in errorFields) {
                                    RiskRedContainer
                                } else {
                                    PeachTint
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if ("evidence_file" in errorFields || "evidence_files" in errorFields || "evidence_kind" in errorFields) {
                                        DangerRed
                                    } else {
                                        GlassBorderColor
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null,
                                        tint = if ("evidence_file" in errorFields || "evidence_kind" in errorFields) DangerRed else DeepDuskBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = guidanceText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary
                                    )
                                }
                            }

                            Text(
                                text = "Evidence type for next upload:",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                EvidenceKind.entries.forEach { kind ->
                                    FilterChip(
                                        selected = defaultEvidenceKind == kind,
                                        onClick = { defaultEvidenceKind = kind },
                                        shape = CircleShape,
                                        modifier = Modifier.testTag("after_kit_kind_${kind.code.lowercase()}"),
                                        label = { Text(kind.label, style = MaterialTheme.typography.bodySmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = DeepDuskBlue,
                                            selectedLabelColor = OnPrimaryWhite
                                        )
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        multiPhotoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = selectedEvidence.size < EvidenceFileHelper.MAX_EVIDENCE_FILES && !isSubmitting,
                                    shape = CircleShape,
                                    border = BorderStroke(1.2.dp, DeepDuskBlue),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag("after_kit_pick_evidence_button")
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = DeepDuskBlue)
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.addFromGalleryButton, color = DeepDuskBlue, style = MaterialTheme.typography.labelMedium)
                                }

                                OutlinedButton(
                                    onClick = { showCameraDialog = true },
                                    enabled = selectedEvidence.size < EvidenceFileHelper.MAX_EVIDENCE_FILES && !isSubmitting,
                                    shape = CircleShape,
                                    border = BorderStroke(1.2.dp, DeepDuskBlue),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .testTag("after_kit_camera_evidence_button")
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = DeepDuskBlue)
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.capturePhotoButton, color = DeepDuskBlue, style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            if (!localEvidenceError.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = RiskRedContainer,
                                    border = BorderStroke(1.dp, DangerRed),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = localEvidenceError!!,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = RiskRedOnContainer,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            // Selected evidence previews + per-file kind selector + replace/remove
                            if (selectedEvidence.isNotEmpty()) {
                                val totalBytes = selectedEvidence.sumOf { it.sizeBytes }
                                Text(
                                    text = "Attached (${selectedEvidence.size}/${EvidenceFileHelper.MAX_EVIDENCE_FILES}) • ${EvidenceFileHelper.formatReadableSize(totalBytes)} / 15 MB",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextSecondary
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    selectedEvidence.forEachIndexed { idx, item ->
                                        EvidencePreviewItemCard(
                                            index = idx,
                                            item = item,
                                            onChangeKind = { newKind ->
                                                onClearValidationState()
                                                selectedEvidence = selectedEvidence.map {
                                                    if (it.id == item.id) it.copy(kind = newKind) else it
                                                }
                                            },
                                            onReplace = {
                                                replaceTargetId = item.id
                                                replacePhotoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            onRemove = {
                                                onClearValidationState()
                                                EvidenceFileHelper.deleteCaptureUriIfPrivateCache(context, item.uriString)
                                                selectedEvidence = selectedEvidence.filterNot { it.id == item.id }
                                            }
                                        )
                                    }
                                }
                            }

                            // --- SECTION D: CONSENT ---
                            SectionHeaderBadge(step = "D", title = "Consent & Community Protection")

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = PeachTint,
                                border = BorderStroke(1.dp, GlassBorderColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = strings.shareToReputationToggle,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = strings.consentExplainBody,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary
                                            )
                                        }
                                        Switch(
                                            checked = shareToReputation,
                                            onCheckedChange = {
                                                shareToReputation = it
                                                onClearValidationState()
                                            },
                                            modifier = Modifier.testTag("after_kit_share_consent_switch"),
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = OnPrimaryWhite,
                                                checkedTrackColor = DeepDuskBlue
                                            )
                                        )
                                    }
                                    Text(
                                        text = strings.validationDisclaimer,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }

                            // Validation Response Output (Success or Exact Errors)
                            when (validationState) {
                                is OperationUiState.Error -> {
                                    FriendlyErrorCard(message = validationState.message)
                                }
                                is OperationUiState.Success -> {
                                    EvidenceValidationOutcomeCard(
                                        result = validationState.data,
                                        strings = strings
                                    )
                                }
                                else -> Unit
                            }

                            Button(
                                onClick = {
                                    localEvidenceError = null
                                    val isoDateTime = if (includeIncidentDateTime) {
                                        formatIso8601(incidentEpochMillis)
                                    } else {
                                        null
                                    }
                                    onSubmitValidatedReport(
                                        suspectIdentifier,
                                        identifierType,
                                        selectedCategory,
                                        isoDateTime,
                                        description,
                                        paymentMade,
                                        amountLostText,
                                        transactionReference,
                                        shareToReputation,
                                        selectedEvidence
                                    ) {
                                        suspectIdentifier = ""
                                        description = ""
                                        amountLostText = ""
                                        transactionReference = ""
                                        selectedEvidence = emptyList()
                                    }
                                },
                                enabled = !isSubmitting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 58.dp)
                                    .testTag("after_kit_submit_button"),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = DeepDuskBlue)
                            ) {
                                if (isSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        color = OnPrimaryWhite,
                                        strokeWidth = 2.5.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("Validating evidence...", style = MaterialTheme.typography.labelLarge, color = OnPrimaryWhite)
                                } else {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = OnPrimaryWhite, modifier = Modifier.size(26.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = strings.submitReportButton,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = OnPrimaryWhite
                                    )
                                }
                            }
                        }
                    }
                }

                // Reported Incidents List
                item {
                    Text(
                        text = strings.myReportsTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                when (reportsState) {
                    is DataUiState.Loading -> item { CircularProgressIndicator(modifier = Modifier.size(28.dp)) }
                    is DataUiState.Error -> item { FriendlyErrorCard(message = reportsState.message) }
                    is DataUiState.Success -> {
                        val list = reportsState.data
                        if (list.isEmpty()) {
                            item {
                                FriendlyEmptyCard(
                                    title = strings.noReportsEmpty,
                                    body = strings.afterKitSubtitle
                                )
                            }
                        } else {
                            items(list, key = { it.id }) { item ->
                                IncidentRowCard(
                                    item = item,
                                    onResolve = { onMarkResolved(item.id) }
                                )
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
private fun SectionHeaderBadge(step: String, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = DeepDuskBlue,
            modifier = Modifier.size(28.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = step,
                    style = MaterialTheme.typography.labelLarge,
                    color = OnPrimaryWhite,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            fontWeight = FontWeight.Bold
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EvidencePreviewItemCard(
    index: Int,
    item: SelectedEvidenceItem,
    onChangeKind: (EvidenceKind) -> Unit,
    onReplace: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = PureWhite,
        border = BorderStroke(1.2.dp, GlassBorderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("evidence_item_card_$index")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AsyncImage(
                    model = Uri.parse(item.uriString),
                    contentDescription = "Evidence preview ${index + 1}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Evidence #${index + 1} • ${item.kind.label}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "${EvidenceFileHelper.formatReadableSize(item.sizeBytes)} • ${item.mimeType}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                IconButton(
                    onClick = onReplace,
                    modifier = Modifier.testTag("evidence_replace_button_$index")
                ) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = "Replace evidence", tint = DeepDuskBlue)
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("evidence_remove_button_$index")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove evidence", tint = DangerRed)
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EvidenceKind.entries.forEach { kind ->
                    FilterChip(
                        selected = item.kind == kind,
                        onClick = { onChangeKind(kind) },
                        shape = CircleShape,
                        label = { Text(kind.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepDuskBlue,
                            selectedLabelColor = OnPrimaryWhite
                        )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EvidenceValidationOutcomeCard(
    result: EvidenceValidationReportResult,
    strings: PaySaathiStrings
) {
    if (result.validationPassed && result.reportSaved) {
        val (riskBg, riskFg, riskBorder) = when (result.reportRiskLevel) {
            ReportRiskLevel.HIGH_REPORT_BASED_RISK -> Triple(RiskRedContainer, RiskRedOnContainer, RiskRedAccent)
            ReportRiskLevel.CAUTION -> Triple(RiskAmberContainer, RiskAmberOnContainer, RiskAmberAccent)
            else -> Triple(RiskGreenContainer, RiskGreenOnContainer, RiskGreenAccent)
        }
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = RiskGreenContainer,
            border = BorderStroke(1.5.dp, RiskGreenAccent),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("after_kit_validation_success_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = RiskGreenAccent, modifier = Modifier.size(28.dp))
                    Column {
                        Text(
                            text = "Evidence validation passed",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = RiskGreenOnContainer
                        )
                        Text(
                            text = "Report submitted successfully",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RiskGreenOnContainer
                        )
                    }
                }

                if (result.duplicate) {
                    Surface(shape = CircleShape, color = RiskAmberContainer) {
                        Text(
                            text = "Duplicate report updated (unique reporter count unchanged)",
                            style = MaterialTheme.typography.labelMedium,
                            color = RiskAmberOnContainer,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = riskBg,
                    border = BorderStroke(1.dp, riskBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Reported by ${result.uniqueReporters} different PaySaathi users.",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = riskFg,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(shape = CircleShape, color = PureWhite) {
                            Text(
                                text = result.reportRiskLevel.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = riskFg,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                if (result.validationChecks.isNotEmpty() || !result.qrUpiId.isNullOrBlank()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        result.validationChecks.forEach { (checkKey, passed) ->
                            Surface(
                                shape = CircleShape,
                                color = PureWhite
                            ) {
                                Text(
                                    text = "${if (passed) "✓" else "✕"} ${formatCheckLabel(checkKey)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (passed) RiskGreenOnContainer else RiskRedOnContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (!result.qrUpiId.isNullOrBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = PureWhite
                            ) {
                                Text(
                                    text = "QR Context: ${result.qrUpiId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DeepDuskBlue,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = strings.validationDisclaimer,
                    style = MaterialTheme.typography.bodySmall,
                    color = RiskGreenOnContainer
                )
            }
        }
    } else {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = RiskRedContainer,
            border = BorderStroke(1.5.dp, DangerRed),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("after_kit_validation_error_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = DangerRed, modifier = Modifier.size(28.dp))
                    Column {
                        Text(
                            text = "Validation Failed — Report Not Saved",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = RiskRedOnContainer
                        )
                        Text(
                            text = "Please fix the highlighted fields or replace your evidence and retry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = RiskRedOnContainer
                        )
                    }
                }

                result.errors.forEach { err ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PureWhite,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${formatCheckLabel(err.field)} (${err.code})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = DangerRed
                            )
                            Text(
                                text = err.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IncidentRowCard(
    item: IncidentReportRecord,
    onResolve: () -> Unit
) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.suspectIdentifier,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = ScamCategories.displayLabel(item.scamCategory),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (item.status == "RESOLVED" || item.status == "VALIDATED") {
                        RiskGreenContainer
                    } else {
                        RiskRedContainer
                    }
                ) {
                    Text(
                        text = item.status,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.status == "RESOLVED" || item.status == "VALIDATED") {
                            RiskGreenOnContainer
                        } else {
                            RiskRedOnContainer
                        },
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            if (item.status != "RESOLVED") {
                OutlinedButton(
                    onClick = onResolve,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = CircleShape,
                    border = BorderStroke(1.2.dp, DeepDuskBlue)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = DeepDuskBlue)
                    Spacer(Modifier.width(6.dp))
                    Text("Mark Resolved", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = DeepDuskBlue)
                }
            }
        }
    }
}

private fun formatCheckLabel(raw: String): String =
    raw.replace('_', ' ')
        .lowercase(Locale.US)
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }

private fun formatDisplayDateTime(epochMillis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(epochMillis))

private fun formatIso8601(epochMillis: Long): String {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        java.time.Instant.ofEpochMilli(epochMillis)
            .atZone(java.time.ZoneId.systemDefault())
            .toOffsetDateTime()
            .format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME)
    } else {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date(epochMillis))
    }
}

private fun mergeDateIntoEpochMillis(existingMillis: Long, pickedDateUtcMillis: Long): Long {
    val existing = Calendar.getInstance().apply { timeInMillis = existingMillis }
    val utcPicked = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = pickedDateUtcMillis }
    existing.set(
        utcPicked.get(Calendar.YEAR),
        utcPicked.get(Calendar.MONTH),
        utcPicked.get(Calendar.DAY_OF_MONTH)
    )
    return existing.timeInMillis
}

private fun mergeTimeIntoEpochMillis(existingMillis: Long, hour: Int, minute: Int): Long {
    val cal = Calendar.getInstance().apply { timeInMillis = existingMillis }
    cal.set(Calendar.HOUR_OF_DAY, hour)
    cal.set(Calendar.MINUTE, minute)
    cal.set(Calendar.SECOND, 0)
    return cal.timeInMillis
}

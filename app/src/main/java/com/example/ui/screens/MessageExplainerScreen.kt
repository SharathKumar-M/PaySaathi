package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.PaySaathiStrings
import com.example.core.share.SharedMessageError
import com.example.domain.model.DataUiState
import com.example.domain.model.MessageAnalysisRecord
import com.example.domain.model.MessageExplanationResult
import com.example.domain.model.RiskLevel
import com.example.ui.components.AppBackground
import com.example.ui.components.FriendlyEmptyCard
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.components.GlassSurface
import com.example.ui.components.MessageFraudAnalyzer3D
import com.example.ui.components.RiskVerdictCard
import com.example.ui.theme.DeepDuskBlue
import com.example.ui.theme.GlassBorderColor
import com.example.ui.theme.OnPrimaryWhite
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
fun MessageExplainerScreen(
    strings: PaySaathiStrings,
    explainerState: OperationUiState<MessageExplanationResult>,
    historyState: DataUiState<List<MessageAnalysisRecord>>,
    isSpeaking: Boolean,
    draftText: String,
    isImportedFromMessages: Boolean,
    shareError: SharedMessageError?,
    onTextChange: (String) -> Unit,
    onClearText: () -> Unit,
    onDismissShareError: () -> Unit,
    onAnalyze: (rawText: String, bitmap: Bitmap?, sourceType: String) -> Unit,
    onReset: () -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeak: () -> Unit
) {
    val context = LocalContext.current
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var showImportGuideDialog by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            imageUri = uri
            selectedBitmap = loadBitmapFromUri(context, uri)
            onReset()
        }
    }

    val sampleScamText =
        "Dear customer, your bank account electricity bill is unpaid. Service will be disconnected today at 9 PM. Call manager immediately on 9876543210 to prevent action."

    AppBackground {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .testTag("explainer_lazy_list"),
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
                                text = strings.explainerTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = strings.explainerSubtitle,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextSecondary
                            )
                            MessageFraudAnalyzer3D(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp),
                                description = "3D SMS Scanner with magnifying glass"
                            )
                        }
                    }
                }

                // On-Device Privacy Guaranty Banner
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
                            Icon(Icons.Default.Lock, contentDescription = null, tint = DeepDuskBlue)
                            Text(
                                text = strings.privacyMaskReady,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Share Import Error Card (non-fatal, localized)
                if (shareError != null) {
                    item {
                        ShareImportErrorCard(
                            message = shareError.toLocalizedMessage(strings),
                            onDismiss = onDismissShareError
                        )
                    }
                }

                // Input Card (Paste SMS, Import from Messages, or Pick Screenshot)
                item {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (isImportedFromMessages) {
                                Surface(
                                    shape = CircleShape,
                                    color = SkyTint,
                                    border = BorderStroke(1.dp, DeepDuskBlue.copy(alpha = 0.3f)),
                                    modifier = Modifier.testTag("imported_from_messages_badge")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MarkEmailRead,
                                            contentDescription = null,
                                            tint = DeepDuskBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = strings.importedFromMessagesBadge,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = DeepDuskBlue,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = draftText,
                                onValueChange = onTextChange,
                                label = { Text(strings.pasteMessageLabel, style = MaterialTheme.typography.bodyLarge) },
                                placeholder = { Text(strings.pasteMessageHint, style = MaterialTheme.typography.bodyLarge) },
                                minLines = 3,
                                maxLines = 6,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("explainer_text_input"),
                                shape = RoundedCornerShape(20.dp)
                            )

                            OutlinedButton(
                                onClick = { showImportGuideDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("explainer_import_messages_button"),
                                shape = CircleShape,
                                border = BorderStroke(1.2.dp, DeepDuskBlue)
                            ) {
                                Icon(Icons.Default.Sms, contentDescription = null, tint = DeepDuskBlue)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = strings.importFromMessagesButton,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = DeepDuskBlue,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        onClearText()
                                        onTextChange(sampleScamText)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("explainer_sample_button"),
                                    shape = CircleShape,
                                    border = BorderStroke(1.2.dp, DeepDuskBlue)
                                ) {
                                    Text(
                                        text = "Use Sample",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DeepDuskBlue,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = { photoPickerLauncher.launch("image/*") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("explainer_pick_image_button"),
                                    shape = CircleShape,
                                    border = BorderStroke(1.2.dp, DeepDuskBlue)
                                ) {
                                    Icon(Icons.Default.Image, contentDescription = null, tint = DeepDuskBlue)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = strings.pickScreenshot,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DeepDuskBlue,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (draftText.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = onClearText,
                                        modifier = Modifier.testTag("explainer_clear_text_button")
                                    ) {
                                        Text(
                                            text = strings.clearImportedText,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = DeepDuskBlue
                                        )
                                    }
                                }
                            }

                            if (selectedBitmap != null) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, GlassBorderColor),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Image(
                                            bitmap = selectedBitmap!!.asImageBitmap(),
                                            contentDescription = "Selected screenshot preview",
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 160.dp)
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                selectedBitmap = null
                                                imageUri = null
                                                onReset()
                                            },
                                            shape = CircleShape,
                                            modifier = Modifier.heightIn(min = 44.dp)
                                        ) {
                                            Text("Remove Image", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }

                            val isLoading = explainerState is OperationUiState.Loading
                            Button(
                                onClick = {
                                    val sourceType = if (selectedBitmap != null) "SCREENSHOT" else "TEXT"
                                    onAnalyze(draftText, selectedBitmap, sourceType)
                                },
                                enabled = !isLoading && (draftText.isNotBlank() || selectedBitmap != null),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 58.dp)
                                    .testTag("explainer_analyze_button"),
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
                                    Text(strings.analyzingMessage, style = MaterialTheme.typography.labelLarge, color = OnPrimaryWhite)
                                } else {
                                    Icon(Icons.Default.Psychology, contentDescription = null, tint = OnPrimaryWhite, modifier = Modifier.size(28.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = strings.analyzeMessage,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = OnPrimaryWhite
                                    )
                                }
                            }
                        }
                    }
                }

                // Output Result
                when (explainerState) {
                    is OperationUiState.Error -> {
                        item { FriendlyErrorCard(message = explainerState.message) }
                    }
                    is OperationUiState.Success -> {
                        val result = explainerState.data
                        val verdictTitle = when (result.riskLevel) {
                            RiskLevel.RED -> strings.riskRedTitle
                            RiskLevel.AMBER -> strings.riskAmberTitle
                            RiskLevel.GREEN -> strings.riskGreenTitle
                        }
                        item {
                            RiskVerdictCard(
                                riskLevel = result.riskLevel,
                                title = verdictTitle,
                                score = null,
                                guidance = result.summary,
                                reasons = result.redFlags,
                                extraNotice = "Recommended Action: ${result.recommendedAction}\nPattern: ${result.fraudPattern}",
                                strings = strings,
                                isSpeaking = isSpeaking,
                                onSpeak = onSpeak,
                                onStopSpeak = onStopSpeak
                            )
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
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("explainer_history_heading")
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
                                    body = strings.explainerSubtitle
                                )
                            }
                        } else {
                            items(list, key = { it.id }) { item ->
                                AnalysisRowCard(item)
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showImportGuideDialog) {
        AlertDialog(
            onDismissRequest = { showImportGuideDialog = false },
            modifier = Modifier.testTag("import_messages_dialog"),
            title = {
                Text(
                    text = strings.importMessagesDialogTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    strings.importMessagesSteps.forEach { step ->
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SkyTint,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = strings.importMessagesFallbackNote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showImportGuideDialog = false },
                    modifier = Modifier.testTag("import_messages_dialog_close"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = DeepDuskBlue)
                ) {
                    Text(
                        text = strings.importMessagesDialogDismiss,
                        color = OnPrimaryWhite,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        )
    }
}

@Composable
private fun ShareImportErrorCard(
    message: String,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = RiskAmberContainer,
        border = BorderStroke(1.dp, RiskAmberOnContainer.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("share_import_error_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.WarningAmber,
                contentDescription = null,
                tint = RiskAmberOnContainer
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = RiskAmberOnContainer,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("share_import_error_dismiss")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss",
                    tint = RiskAmberOnContainer
                )
            }
        }
    }
}

private fun SharedMessageError.toLocalizedMessage(strings: PaySaathiStrings): String = when (this) {
    SharedMessageError.UNSUPPORTED_MIME_TYPE -> strings.shareErrorUnsupportedMime
    SharedMessageError.MISSING_EXTRA_TEXT -> strings.shareErrorMissingText
    SharedMessageError.EMPTY_MESSAGE -> strings.shareErrorEmptyMessage
    SharedMessageError.OVERSIZED_MESSAGE -> strings.shareErrorOversized
    SharedMessageError.MALFORMED_CONTENT -> strings.shareErrorMalformed
}

@Composable
private fun AnalysisRowCard(item: MessageAnalysisRecord) {
    val (bg, fg) = when (item.riskLevel.uppercase()) {
        "RED" -> RiskRedContainer to RiskRedOnContainer
        "AMBER" -> SkyTint to TextPrimary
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
                    text = item.maskedExcerpt,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary,
                    maxLines = 2
                )
                Text(
                    text = "Pattern: ${item.fraudPattern}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Spacer(Modifier.width(8.dp))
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

private fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        }
    } catch (_: Exception) {
        null
    }
}

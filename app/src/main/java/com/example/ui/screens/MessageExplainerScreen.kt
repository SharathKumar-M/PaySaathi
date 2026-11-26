package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.PaySaathiStrings
import com.example.core.security.PrivacyMasker
import com.example.domain.model.DataUiState
import com.example.domain.model.MessageAnalysisRecord
import com.example.domain.model.MessageExplanationResult
import com.example.domain.model.RiskLevel
import com.example.domain.model.ScamCategories
import com.example.ui.components.FriendlyEmptyCard
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.components.RiskVerdictCard
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftSage
import com.example.viewmodel.OperationUiState

@Composable
fun MessageExplainerScreen(
    strings: PaySaathiStrings,
    explainerState: OperationUiState<MessageExplanationResult>,
    historyState: DataUiState<List<MessageAnalysisRecord>>,
    isSpeaking: Boolean,
    onAnalyze: (rawText: String, screenshot: Bitmap?) -> Unit,
    onReset: () -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeak: () -> Unit
) {
    val context = LocalContext.current
    var rawMessage by remember { mutableStateOf("") }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var imageError by remember { mutableStateOf<String?>(null) }

    val liveMaskPreview = remember(rawMessage) {
        PrivacyMasker.maskSensitiveText(rawMessage)
    }

    // Zero-permission Android Photo Picker (Google Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                        decoder.isMutableRequired = false
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                // Downscale large screenshots safely to keep Gemini multimodal payload well under 20MB
                selectedBitmap = downscaleBitmap(decoded, maxDimension = 1280)
                imageError = null
                onReset()
            } catch (e: Exception) {
                imageError = e.localizedMessage ?: "Could not load selected screenshot."
            }
        }
    }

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
                        text = strings.explainerTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = ForestGreen,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.explainerSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Automatic OTP & Sensitive Info Masking Privacy Badge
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
                        Icon(Icons.Default.PrivacyTip, contentDescription = null, tint = ForestGreen)
                        Text(
                            text = if (liveMaskPreview.maskedCount > 0) {
                                "${strings.privacyMaskBadgePrefix} ${liveMaskPreview.maskedCount} sensitive code(s) before analysis."
                            } else {
                                strings.privacyMaskReady
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Message Input + Screenshot Picker Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SoftSage)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OutlinedTextField(
                            value = rawMessage,
                            onValueChange = {
                                rawMessage = it
                                onReset()
                            },
                            label = { Text(strings.pasteMessageLabel) },
                            placeholder = { Text(strings.pasteMessageHint) },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("explainer_message_input"),
                            shape = RoundedCornerShape(16.dp)
                        )

                        if (selectedBitmap != null) {
                            Image(
                                bitmap = selectedBitmap!!.asImageBitmap(),
                                contentDescription = "Selected message screenshot",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        }

                        if (!imageError.isNullOrBlank()) {
                            FriendlyErrorCard(message = imageError!!)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                                    .testTag("explainer_pick_screenshot_button"),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.5.dp, ForestGreen)
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, tint = ForestGreen)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (selectedBitmap != null) strings.changeScreenshot else strings.pickScreenshot,
                                    color = ForestGreen,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (selectedBitmap != null) {
                                OutlinedButton(
                                    onClick = { selectedBitmap = null },
                                    modifier = Modifier
                                        .heightIn(min = 50.dp)
                                        .testTag("explainer_clear_screenshot_button"),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = strings.clearScreenshot)
                                }
                            }
                        }

                        val isLoading = explainerState is OperationUiState.Loading
                        Button(
                            onClick = { onAnalyze(rawMessage, selectedBitmap) },
                            enabled = !isLoading && (rawMessage.isNotBlank() || selectedBitmap != null),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("explainer_analyze_button"),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = PureWhite,
                                    strokeWidth = 2.5.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(strings.analyzingMessage, style = MaterialTheme.typography.titleMedium)
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = strings.analyzeMessage,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // AI Explanation Verdict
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
                            extraNotice = buildString {
                                append("Pattern: ${ScamCategories.displayLabel(result.fraudPattern)}\n")
                                append("Next Step: ${result.recommendedAction}")
                                if (result.maskedCount > 0) {
                                    append("\nPrivacy: ${result.maskedCount} sensitive code(s) were masked before analysis.")
                                }
                            },
                            strings = strings,
                            isSpeaking = isSpeaking,
                            onSpeak = onSpeak,
                            onStopSpeak = onStopSpeak
                        )
                    }
                }
                else -> Unit
            }

            // Saved Message History
            item {
                Text(
                    text = "Recent Explained Messages",
                    style = MaterialTheme.typography.titleLarge,
                    color = ForestGreen,
                    fontWeight = FontWeight.Bold
                )
            }

            when (historyState) {
                is DataUiState.Loading -> {
                    item {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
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
                                title = "No Explained Messages Yet",
                                body = "Paste any suspicious SMS or WhatsApp screenshot above and Saathi will explain it in simple words."
                            )
                        }
                    } else {
                        items(historyState.data.take(10), key = { it.id }) { item ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                border = BorderStroke(1.dp, SoftSage)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = ScamCategories.displayLabel(item.fraudPattern),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = ForestGreen,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${item.riskLevel} • ${item.sourceType}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = item.maskedExcerpt,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                    Text(
                                        text = item.summary,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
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

private fun downscaleBitmap(source: Bitmap, maxDimension: Int): Bitmap {
    val width = source.width
    val height = source.height
    if (width <= maxDimension && height <= maxDimension) return source
    val scale = maxDimension.toFloat() / maxOf(width, height).toFloat()
    val targetW = (width * scale).toInt().coerceAtLeast(1)
    val targetH = (height * scale).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(source, targetW, targetH, true)
}

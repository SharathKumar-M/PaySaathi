package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.PaySaathiStrings
import com.example.domain.model.RiskLevel
import com.example.domain.model.SaathiChatMessage
import com.example.ui.theme.DeepDuskBlue
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.OnPrimaryWhite
import com.example.ui.theme.PearlWhite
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
import com.example.ui.theme.Sand
import com.example.ui.theme.SoftDuskShadow
import com.example.ui.theme.SoftSage
import com.example.ui.theme.Taupe
import com.example.ui.theme.WarmCream
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldSurface

@Composable
fun LanguagePillRow(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppLanguage.entries.forEach { lang ->
            val isSelected = lang == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(lang) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("lang_chip_${lang.code}"),
                shape = CircleShape,
                label = {
                    Text(
                        text = lang.nativeName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ForestGreen,
                    selectedLabelColor = PureWhite,
                    containerColor = PureWhite,
                    labelColor = ForestGreen
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = Color(0x40FFFFFF),
                    selectedBorderColor = ForestGreen
                )
            )
        }
    }
}

@Composable
fun ReadAloudButton(
    textToSpeak: String,
    isSpeaking: Boolean,
    strings: PaySaathiStrings,
    onSpeak: (String) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = { if (isSpeaking) onStop() else onSpeak(textToSpeak) },
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("read_aloud_button"),
        shape = CircleShape,
        border = BorderStroke(1.2.dp, ForestGreen),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = SoftSage.copy(alpha = 0.55f),
            contentColor = ForestGreen
        )
    ) {
        Icon(
            imageVector = if (isSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
            contentDescription = if (isSpeaking) strings.stopListening else strings.listen
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (isSpeaking) strings.stopListening else strings.listen,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
fun RiskVerdictCard(
    riskLevel: RiskLevel,
    title: String,
    score: Int?,
    guidance: String,
    reasons: List<String>,
    extraNotice: String?,
    strings: PaySaathiStrings,
    isSpeaking: Boolean,
    onSpeak: (String) -> Unit,
    onStopSpeak: () -> Unit,
    modifier: Modifier = Modifier,
    mlApplicable: Boolean? = null,
    mlProbability: Float? = null
) {
    val (bg, fg, border, icon) = when (riskLevel) {
        RiskLevel.RED -> Quadruple(RiskRedContainer, RiskRedOnContainer, RiskRedAccent, Icons.Default.Dangerous)
        RiskLevel.AMBER -> Quadruple(RiskAmberContainer, RiskAmberOnContainer, RiskAmberAccent, Icons.Default.WarningAmber)
        RiskLevel.GREEN -> Quadruple(RiskGreenContainer, RiskGreenOnContainer, RiskGreenAccent, Icons.Default.VerifiedUser)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(28.dp))
            .testTag("risk_verdict_card_${riskLevel.name.lowercase()}"),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = bg),
        border = BorderStroke(1.5.dp, border)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = border,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = PureWhite,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = fg,
                        fontWeight = FontWeight.Bold
                    )
                    if (score != null) {
                        Text(
                            text = "Risk Score: $score / 100",
                            style = MaterialTheme.typography.labelLarge,
                            color = fg.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            if (mlApplicable != null) {
                Surface(
                    shape = CircleShape,
                    color = PureWhite.copy(alpha = 0.90f)
                ) {
                    val statusText = if (mlApplicable) {
                        "Transaction model assessed"
                    } else {
                        "Transaction model unavailable (Rules & Community Database active)"
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = fg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Text(
                text = guidance,
                style = MaterialTheme.typography.bodyLarge,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )

            if (reasons.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    reasons.forEach { reason ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("•", color = fg, fontWeight = FontWeight.Bold)
                            Text(
                                text = reason,
                                style = MaterialTheme.typography.bodyMedium,
                                color = fg
                            )
                        }
                    }
                }
            }

            if (!extraNotice.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PureWhite.copy(alpha = 0.85f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = extraNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = fg,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            val spokenSummary = buildString {
                append(title).append(". ")
                append(guidance).append(" ")
                reasons.take(2).forEach { append(it).append(" ") }
            }
            ReadAloudButton(
                textToSpeak = spokenSummary,
                isSpeaking = isSpeaking,
                strings = strings,
                onSpeak = onSpeak,
                onStop = onStopSpeak
            )
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun FriendlyErrorCard(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(24.dp))
            .testTag("friendly_error_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = RiskRedContainer),
        border = BorderStroke(1.5.dp, RiskRedAccent)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = "Error",
                    tint = RiskRedAccent
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = RiskRedOnContainer,
                    modifier = Modifier.weight(1f)
                )
            }
            if (onRetry != null) {
                OutlinedButton(
                    onClick = onRetry,
                    shape = CircleShape,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Try Again")
                }
            }
        }
    }
}

@Composable
fun FriendlyEmptyCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(24.dp))
            .testTag("friendly_empty_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, SoftSage)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ForestGreen,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Floating Saathi companion button shown across every main screen.
 */
@Composable
fun FloatingSaathiButton(
    strings: PaySaathiStrings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 54.dp)
            .shadow(10.dp, CircleShape, ambientColor = SoftDuskShadow, spotColor = SoftDuskShadow)
            .testTag("floating_saathi_button"),
        shape = CircleShape,
        containerColor = DeepDuskBlue,
        contentColor = OnPrimaryWhite,
        icon = {
            SaathiAvatarIllustration(size = 32.dp, description = strings.askSaathi)
        },
        text = {
            Text(
                text = strings.askSaathi,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = OnPrimaryWhite
            )
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaathiAssistantSheet(
    strings: PaySaathiStrings,
    language: AppLanguage,
    messages: List<SaathiChatMessage>,
    isStreaming: Boolean,
    errorMessage: String?,
    isListening: Boolean,
    isSpeaking: Boolean,
    onDismiss: () -> Unit,
    onSendQuestion: (String) -> Unit,
    onStartVoiceInput: () -> Unit,
    onStopVoiceInput: () -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember { mutableStateOf("") }
    var micPermissionError by remember { mutableStateOf<String?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionError = null
            onStartVoiceInput()
        } else {
            micPermissionError = "Microphone permission is needed to speak with Saathi. You can still type below."
        }
    }

    val starterPrompts = remember(language) {
        when (language) {
            AppLanguage.ENGLISH -> listOf(
                "Do I need UPI PIN to receive money?",
                "Someone says my bank KYC expired",
                "What is Digital Arrest scam?"
            )
            AppLanguage.HINDI -> listOf(
                "क्या पैसे पाने के लिए UPI PIN डालना होता है?",
                "कोई कह रहा है मेरा बैंक KYC बंद हो जाएगा",
                "डिजिटल अरेस्ट स्कैम क्या है?"
            )
            AppLanguage.KANNADA -> listOf(
                "ಹಣ ಪಡೆಯಲು UPI PIN ಹಾಕಬೇಕೇ?",
                "ಬ್ಯಾಂಕ್ KYC ಮುಗಿಯುತ್ತದೆ ಎಂದು ಕರೆ ಬಂದಿದೆ",
                "ಡಿಜಿಟಲ್ ಅರೆಸ್ಟ್ ವಂಚನೆ ಎಂದರೇನು?"
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            onStopVoiceInput()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = PearlWhite,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SaathiAvatarIllustration(size = 48.dp, description = strings.saathiTitle)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.saathiTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = ForestGreen,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.saathiSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        onStopVoiceInput()
                        onDismiss()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("saathi_close_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close Saathi")
                }
            }

            // Safety pledge banner
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = WarmGoldSurface,
                border = BorderStroke(1.dp, WarmGold)
            ) {
                Text(
                    text = strings.saathiDisclaimer,
                    style = MaterialTheme.typography.bodySmall,
                    color = RiskAmberOnContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            if (messages.isEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(starterPrompts) { prompt ->
                        OutlinedButton(
                            onClick = { onSendQuestion(prompt) },
                            shape = CircleShape,
                            border = BorderStroke(1.2.dp, ForestGreen.copy(alpha = 0.4f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = PureWhite,
                                contentColor = ForestGreen
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(prompt, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = if (msg.fromUser) ForestGreen else PureWhite,
                            border = if (msg.fromUser) null else BorderStroke(1.dp, SoftSage),
                            modifier = Modifier.fillMaxWidth(0.88f)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (msg.text.isBlank() && msg.streaming) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = ForestGreen
                                        )
                                        Text(
                                            text = strings.analyzingMessage,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = ForestGreen
                                        )
                                    }
                                } else {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (msg.fromUser) PureWhite else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (!msg.fromUser && msg.text.isNotBlank() && !msg.streaming) {
                                    ReadAloudButton(
                                        textToSpeak = msg.text,
                                        isSpeaking = isSpeaking,
                                        strings = strings,
                                        onSpeak = onSpeakText,
                                        onStop = onStopSpeaking
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                FriendlyErrorCard(message = errorMessage)
            }
            if (!micPermissionError.isNullOrBlank()) {
                FriendlyErrorCard(message = micPermissionError!!)
            }

            // Large Voice Input Button
            Button(
                onClick = {
                    if (isListening) {
                        onStopVoiceInput()
                    } else {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            onStartVoiceInput()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("saathi_voice_mic_button"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isListening) RiskRedAccent else WarmGold,
                    contentColor = if (isListening) PureWhite else Color(0xFF182620)
                )
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = strings.speakNow
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isListening) strings.listeningNow else strings.speakNow,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            // Text Input + Send Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text(strings.saathiInputHint) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("saathi_question_input"),
                    shape = CircleShape,
                    maxLines = 3
                )
                Button(
                    onClick = {
                        if (draft.isNotBlank() && !isStreaming) {
                            val toSend = draft.trim()
                            draft = ""
                            onSendQuestion(toSend)
                        }
                    },
                    enabled = draft.isNotBlank() && !isStreaming,
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("saathi_send_button"),
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send question",
                        tint = PureWhite
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

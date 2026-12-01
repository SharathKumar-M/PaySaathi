package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import com.example.domain.model.DataUiState
import com.example.domain.model.IdentifierType
import com.example.domain.model.IncidentReportRecord
import com.example.domain.model.ScamCategories
import com.example.ui.components.AppBackground
import com.example.ui.components.EmergencyAfterKit3D
import com.example.ui.components.FriendlyEmptyCard
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.components.GlassSurface
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepDuskBlue
import com.example.ui.theme.GlassBorderColor
import com.example.ui.theme.OnPrimaryWhite
import com.example.ui.theme.PeachTint
import com.example.ui.theme.RiskGreenContainer
import com.example.ui.theme.RiskGreenOnContainer
import com.example.ui.theme.RiskRedContainer
import com.example.ui.theme.RiskRedOnContainer
import com.example.ui.theme.SkyTint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AfterKitScreen(
    strings: PaySaathiStrings,
    reportsState: DataUiState<List<IncidentReportRecord>>,
    isSubmitting: Boolean,
    feedbackMessage: String?,
    onSubmitReport: (
        suspectIdentifier: String,
        identifierType: IdentifierType,
        scamCategory: String,
        rawDescription: String,
        amountLostText: String,
        shareToReputation: Boolean,
        onSuccess: () -> Unit
    ) -> Unit,
    onMarkResolved: (String) -> Unit,
    onClearFeedback: () -> Unit
) {
    val context = LocalContext.current
    var suspectIdentifier by remember { mutableStateOf("") }
    var identifierType by remember { mutableStateOf(IdentifierType.UPI) }
    var selectedCategory by remember { mutableStateOf(ScamCategories.all.first()) }
    var description by remember { mutableStateOf("") }
    var amountLostText by remember { mutableStateOf("0") }
    var shareToReputation by remember { mutableStateOf(true) }

    val emergencySteps = remember {
        listOf(
            "1. Call 1930 immediately (National Cyber Crime Helpline) within the golden hour.",
            "2. Call your bank's official helpline on the back of your debit card to block UPI / cards.",
            "3. Save screenshots of the chat, scammer UPI ID, phone number, and UTR / transaction reference.",
            "4. File an official complaint at cybercrime.gov.in with your bank statement.",
            "5. Beware of fake 'recovery agents' — no genuine official charges money to recover stolen funds."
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

                // Incident Reporting Form
                item {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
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

                            // Identifier Type selector
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IdentifierType.entries.forEach { type ->
                                    FilterChip(
                                        selected = identifierType == type,
                                        onClick = { identifierType = type },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("after_kit_type_${type.name.lowercase()}"),
                                        shape = CircleShape,
                                        label = { Text(type.name, style = MaterialTheme.typography.labelMedium) },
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
                                    onClearFeedback()
                                },
                                label = { Text(strings.suspectIdentifierLabel, style = MaterialTheme.typography.bodyLarge) },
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
                                ScamCategories.all.take(6).forEach { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = cat },
                                        shape = CircleShape,
                                        label = { Text(ScamCategories.displayLabel(cat), style = MaterialTheme.typography.bodySmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = DeepDuskBlue,
                                            selectedLabelColor = OnPrimaryWhite
                                        )
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                label = { Text(strings.incidentDetailsLabel, style = MaterialTheme.typography.bodyLarge) },
                                minLines = 3,
                                maxLines = 6,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("after_kit_details_input"),
                                shape = RoundedCornerShape(20.dp)
                            )

                            OutlinedTextField(
                                value = amountLostText,
                                onValueChange = { amountLostText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text(strings.amountLostLabel, style = MaterialTheme.typography.bodyLarge) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("after_kit_amount_input"),
                                shape = CircleShape
                            )

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = PeachTint,
                                border = BorderStroke(1.dp, GlassBorderColor)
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
                                            text = "Share with Community Reputation DB",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = strings.shareToReputationToggle,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = TextSecondary
                                        )
                                    }
                                    Switch(
                                        checked = shareToReputation,
                                        onCheckedChange = { shareToReputation = it },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = OnPrimaryWhite,
                                            checkedTrackColor = DeepDuskBlue
                                        )
                                    )
                                }
                            }

                            if (!feedbackMessage.isNullOrBlank()) {
                                Surface(
                                    shape = CircleShape,
                                    color = RiskGreenContainer
                                ) {
                                    Text(
                                        text = feedbackMessage,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = RiskGreenOnContainer,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    onSubmitReport(
                                        suspectIdentifier,
                                        identifierType,
                                        selectedCategory,
                                        description,
                                        amountLostText,
                                        shareToReputation
                                    ) {
                                        suspectIdentifier = ""
                                        description = ""
                                        amountLostText = "0"
                                    }
                                },
                                enabled = !isSubmitting && suspectIdentifier.isNotBlank() && description.isNotBlank(),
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
                                    Text("Submitting...", style = MaterialTheme.typography.labelLarge, color = OnPrimaryWhite)
                                } else {
                                    Icon(Icons.Default.ReportProblem, contentDescription = null, tint = OnPrimaryWhite, modifier = Modifier.size(28.dp))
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
                                    title = strings.homeNoActivityYet,
                                    body = strings.afterKitSubtitle
                                )
                            }
                        } else {
                            items(list, key = { it.id }) { item ->
                                IncidentRowCard(
                                    item = item,
                                    strings = strings,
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
private fun IncidentRowCard(
    item: IncidentReportRecord,
    strings: PaySaathiStrings,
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
                Column {
                    Text(
                        text = item.suspectIdentifier,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = item.scamCategory,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (item.status == "RESOLVED") RiskGreenContainer else RiskRedContainer
                ) {
                    Text(
                        text = item.status,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.status == "RESOLVED") RiskGreenOnContainer else RiskRedOnContainer,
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

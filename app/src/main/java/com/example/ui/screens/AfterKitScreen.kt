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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.ui.components.FriendlyEmptyCard
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RiskGreenContainer
import com.example.ui.theme.RiskGreenOnContainer
import com.example.ui.theme.RiskRedAccent
import com.example.ui.theme.RiskRedContainer
import com.example.ui.theme.RiskRedOnContainer
import com.example.ui.theme.SoftSage
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldSurface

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
                        text = strings.afterKitTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = ForestGreen,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.afterKitSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Urgent 1930 Emergency Call Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = RiskRedContainer),
                    border = BorderStroke(2.dp, RiskRedAccent)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RiskRedAccent)
                        ) {
                            Icon(Icons.Default.Call, contentDescription = null, tint = PureWhite)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = strings.call1930Now,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = PureWhite
                            )
                        }
                        emergencySteps.forEach { step ->
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodyMedium,
                                color = RiskRedOnContainer
                            )
                        }
                    }
                }
            }

            // Incident Reporting Form
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.5.dp, SoftSage)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.ReportProblem, contentDescription = null, tint = ForestGreen)
                            Text(
                                text = strings.reportIncidentTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = ForestGreen,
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
                                    label = { Text(type.name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ForestGreen,
                                        selectedLabelColor = PureWhite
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
                            label = { Text(strings.suspectIdentifierLabel) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("after_kit_identifier_input"),
                            shape = RoundedCornerShape(16.dp)
                        )

                        Text(
                            text = strings.scamCategoryLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = ForestGreen,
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
                                    label = { Text(ScamCategories.displayLabel(cat)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ForestGreen,
                                        selectedLabelColor = PureWhite
                                    )
                                )
                            }
                        }

                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text(strings.incidentDetailsLabel) },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("after_kit_details_input"),
                            shape = RoundedCornerShape(16.dp)
                        )

                        OutlinedTextField(
                            value = amountLostText,
                            onValueChange = { amountLostText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text(strings.amountLostLabel) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("after_kit_amount_input"),
                            shape = RoundedCornerShape(16.dp)
                        )

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = WarmGoldSurface,
                            border = BorderStroke(1.dp, WarmGold)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = strings.shareToReputationToggle,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = shareToReputation,
                                    onCheckedChange = { shareToReputation = it },
                                    colors = SwitchDefaults.colors(checkedTrackColor = ForestGreen),
                                    modifier = Modifier.testTag("after_kit_share_reputation_switch")
                                )
                            }
                        }

                        if (!feedbackMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = RiskGreenContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = feedbackMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = RiskGreenOnContainer,
                                    modifier = Modifier.padding(12.dp)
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
                            enabled = !isSubmitting && suspectIdentifier.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("after_kit_submit_button"),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = PureWhite,
                                    strokeWidth = 2.5.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Submitting securely...")
                            } else {
                                Text(
                                    text = strings.submitReportButton,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // User's Submitted Reports List
            item {
                Text(
                    text = strings.myReportsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = ForestGreen,
                    fontWeight = FontWeight.Bold
                )
            }

            when (reportsState) {
                is DataUiState.Loading -> {
                    item {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = ForestGreen)
                        }
                    }
                }
                is DataUiState.Error -> {
                    item { FriendlyErrorCard(message = reportsState.message) }
                }
                is DataUiState.Success -> {
                    if (reportsState.data.isEmpty()) {
                        item {
                            FriendlyEmptyCard(
                                title = strings.myReportsTitle,
                                body = strings.noReportsEmpty
                            )
                        }
                    } else {
                        items(reportsState.data, key = { it.id }) { report ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                border = BorderStroke(1.dp, SoftSage)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = report.suspectIdentifier,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (report.status == "RESOLVED") RiskGreenContainer else WarmGoldSurface
                                        ) {
                                            Text(
                                                text = report.status,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (report.status == "RESOLVED") RiskGreenOnContainer else ForestGreen,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${ScamCategories.displayLabel(report.scamCategory)} • ${report.identifierType}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ForestGreen
                                    )
                                    Text(
                                        text = report.maskedDescription,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (report.status != "RESOLVED" && report.id.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = { onMarkResolved(report.id) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ForestGreen)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Mark as Resolved", color = ForestGreen)
                                        }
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

package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.PaySaathiStrings
import com.example.domain.model.DataUiState
import com.example.domain.model.FraudPatternCount
import com.example.domain.model.ScamCategories
import com.example.domain.model.ScamReputationRecord
import com.example.ui.components.FriendlyEmptyCard
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RiskAmberAccent
import com.example.ui.theme.RiskAmberContainer
import com.example.ui.theme.RiskAmberOnContainer
import com.example.ui.theme.RiskRedAccent
import com.example.ui.theme.RiskRedContainer
import com.example.ui.theme.RiskRedOnContainer
import com.example.ui.theme.SoftSage
import com.example.ui.theme.WarmGold
import com.example.viewmodel.ReputationLookupState

@Composable
fun ReputationPatternsScreen(
    strings: PaySaathiStrings,
    lookupState: ReputationLookupState,
    communityState: DataUiState<List<ScamReputationRecord>>,
    fraudPatterns: List<FraudPatternCount>,
    onSearch: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val maxPatternCount = remember(fraudPatterns) {
        (fraudPatterns.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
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
                        text = strings.reputationTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = ForestGreen,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.reputationSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Live Reputation Search Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.5.dp, SoftSage)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text(strings.lookupHint) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reputation_search_input"),
                            shape = RoundedCornerShape(16.dp)
                        )
                        Button(
                            onClick = { onSearch(query) },
                            enabled = query.isNotBlank() && lookupState !is ReputationLookupState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .testTag("reputation_search_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.searchReputation, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Lookup Result (Never labels unreported payee as safe!)
            when (lookupState) {
                is ReputationLookupState.Loading -> {
                    item {
                        Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = ForestGreen)
                        }
                    }
                }
                is ReputationLookupState.Error -> {
                    item { FriendlyErrorCard(message = lookupState.message) }
                }
                is ReputationLookupState.NotReported -> {
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reputation_not_reported_card"),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = RiskAmberContainer),
                            border = BorderStroke(2.dp, RiskAmberAccent)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WarningAmber,
                                        contentDescription = null,
                                        tint = RiskAmberOnContainer
                                    )
                                    Text(
                                        text = strings.notReportedTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = RiskAmberOnContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "Searched: ${lookupState.searchedQuery}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = RiskAmberOnContainer
                                )
                                Text(
                                    text = strings.notReportedBody,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = RiskAmberOnContainer
                                )
                            }
                        }
                    }
                }
                is ReputationLookupState.Found -> {
                    val rec = lookupState.record
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reputation_found_card"),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = RiskRedContainer),
                            border = BorderStroke(2.dp, RiskRedAccent)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Dangerous,
                                        contentDescription = null,
                                        tint = RiskRedAccent,
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Text(
                                        text = strings.reportedWarningTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = RiskRedOnContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "${rec.identifierDisplay} (${rec.identifierType})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = RiskRedOnContainer,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Total Reports: ${rec.reportCount} • Pattern: ${ScamCategories.displayLabel(rec.primaryCategory)}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = RiskRedOnContainer
                                )
                                Text(
                                    text = "STOP: Do not transfer money or share any OTP/PIN with this identifier.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = RiskRedOnContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
                ReputationLookupState.Idle -> Unit
            }

            // Live Fraud Pattern Detection Analytics (strictly from real records)
            item {
                Text(
                    text = strings.fraudPatternsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = ForestGreen,
                    fontWeight = FontWeight.Bold
                )
            }

            if (fraudPatterns.isEmpty()) {
                item {
                    FriendlyEmptyCard(
                        title = strings.fraudPatternsTitle,
                        body = strings.noPatternsEmpty
                    )
                }
            } else {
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
                            fraudPatterns.forEach { pattern ->
                                val fraction = (pattern.count.toFloat() / maxPatternCount.toFloat()).coerceIn(0.12f, 1f)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = pattern.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${pattern.count}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ForestGreen,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(SoftSage)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(fraction)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(ForestGreen)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Community Reported Identifiers Feed
            item {
                Text(
                    text = "Community Reported Identifiers",
                    style = MaterialTheme.typography.titleLarge,
                    color = ForestGreen,
                    fontWeight = FontWeight.Bold
                )
            }

            when (communityState) {
                is DataUiState.Loading -> {
                    item {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = ForestGreen)
                        }
                    }
                }
                is DataUiState.Error -> {
                    item { FriendlyErrorCard(message = communityState.message) }
                }
                is DataUiState.Success -> {
                    if (communityState.data.isEmpty()) {
                        item {
                            FriendlyEmptyCard(
                                title = "Community Reputation Database Is Ready",
                                body = "No community scam identifiers have been reported yet. Reports shared via After Kit appear here anonymously (with zero personal reporter info)."
                            )
                        }
                    } else {
                        items(communityState.data.take(25), key = { it.id }) { rec ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = PureWhite),
                                border = BorderStroke(1.dp, WarmGold)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rec.identifierDisplay,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${ScamCategories.displayLabel(rec.primaryCategory)} • ${rec.identifierType}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = RiskRedContainer
                                    ) {
                                        Text(
                                            text = "${rec.reportCount} report(s)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = RiskRedOnContainer,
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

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.domain.model.ReportRiskLevel
import com.example.domain.model.ScamCategories
import com.example.domain.model.ScamReputationRecord
import com.example.ui.components.AppBackground
import com.example.ui.components.FriendlyEmptyCard
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.components.GlassSurface
import com.example.ui.components.ReputationPatterns3D
import com.example.ui.theme.DeepDuskBlue
import com.example.ui.theme.OnPrimaryWhite
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RiskAmberAccent
import com.example.ui.theme.RiskAmberContainer
import com.example.ui.theme.RiskAmberOnContainer
import com.example.ui.theme.RiskGreenContainer
import com.example.ui.theme.RiskGreenOnContainer
import com.example.ui.theme.RiskRedAccent
import com.example.ui.theme.RiskRedContainer
import com.example.ui.theme.RiskRedOnContainer
import com.example.ui.theme.SkyTint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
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
                                text = strings.reputationTitle,
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.reputationSubtitle,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextSecondary
                            )
                            ReputationPatterns3D(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp),
                                description = "3D Threat Radar and Community Reports"
                            )
                        }
                    }
                }

                // Live Reputation Search Card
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
                                value = query,
                                onValueChange = { query = it },
                                placeholder = { Text(strings.lookupHint, style = MaterialTheme.typography.bodyLarge) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reputation_search_input"),
                                shape = CircleShape
                            )
                            Button(
                                onClick = { onSearch(query) },
                                enabled = query.isNotBlank() && lookupState !is ReputationLookupState.Loading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 58.dp)
                                    .testTag("reputation_search_button"),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = DeepDuskBlue)
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null, tint = OnPrimaryWhite, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(strings.searchReputation, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge, color = OnPrimaryWhite)
                            }
                        }
                    }
                }

                // Lookup Result
                when (lookupState) {
                    is ReputationLookupState.Loading -> {
                        item {
                            Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = DeepDuskBlue)
                            }
                        }
                    }
                    is ReputationLookupState.Error -> {
                        item { FriendlyErrorCard(message = lookupState.message) }
                    }
                    is ReputationLookupState.NotReported -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = WarningAmberContainer,
                                border = BorderStroke(1.5.dp, WarningAmber),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(32.dp))
                                    Column {
                                        Text(
                                            text = "Unreported Payee",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = WarningAmber,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = strings.unreportedPayeeNotice,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = WarningAmber
                                        )
                                    }
                                }
                            }
                        }
                    }
                    is ReputationLookupState.Found -> {
                        val record = lookupState.record
                        val (bg, fg, borderColor) = when (record.reportRiskLevel) {
                            ReportRiskLevel.HIGH_REPORT_BASED_RISK ->
                                Triple(RiskRedContainer, RiskRedOnContainer, RiskRedAccent)
                            ReportRiskLevel.CAUTION ->
                                Triple(RiskAmberContainer, RiskAmberOnContainer, RiskAmberAccent)
                            else ->
                                Triple(RiskAmberContainer, RiskAmberOnContainer, WarningAmber)
                        }
                        item {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = bg,
                                border = BorderStroke(1.5.dp, borderColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Dangerous, contentDescription = null, tint = borderColor, modifier = Modifier.size(32.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Reported by ${record.uniqueReporters} different PaySaathi users.",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = fg,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Category: ${ScamCategories.displayLabel(record.primaryCategory)}",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = fg
                                            )
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(shape = CircleShape, color = PureWhite) {
                                            Text(
                                                text = record.reportRiskLevel.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = fg,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = strings.validationDisclaimer,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = fg
                                    )
                                }
                            }
                        }
                    }
                    else -> Unit
                }

                // Top Community Reports List
                item {
                    Text(
                        text = strings.homeReputationShortcut,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                when (communityState) {
                    is DataUiState.Loading -> item { CircularProgressIndicator(modifier = Modifier.size(28.dp)) }
                    is DataUiState.Error -> item { FriendlyErrorCard(message = communityState.message) }
                    is DataUiState.Success -> {
                        val list = communityState.data
                        if (list.isEmpty()) {
                            item {
                                FriendlyEmptyCard(
                                    title = strings.homeNoActivityYet,
                                    body = strings.reputationSubtitle
                                )
                            }
                        } else {
                            items(list, key = { it.identifierDisplay }) { rep ->
                                val (badgeBg, badgeFg) = when (rep.reportRiskLevel) {
                                    ReportRiskLevel.HIGH_REPORT_BASED_RISK -> RiskRedContainer to RiskRedOnContainer
                                    ReportRiskLevel.CAUTION -> RiskAmberContainer to RiskAmberOnContainer
                                    ReportRiskLevel.LOW_REPORTS -> RiskAmberContainer to RiskAmberOnContainer
                                    ReportRiskLevel.NO_REPORTS -> RiskGreenContainer to RiskGreenOnContainer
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
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = rep.identifierDisplay,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary
                                            )
                                            Text(
                                                text = ScamCategories.displayLabel(rep.primaryCategory),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextSecondary
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Surface(
                                            shape = CircleShape,
                                            color = badgeBg
                                        ) {
                                            Text(
                                                text = "${rep.uniqueReporters} users",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = badgeFg,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Real-Time Fraud Pattern Radar Graphs
                item {
                    Text(
                        text = strings.homeReputationShortcutDesc,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(fraudPatterns, key = { it.categoryCode }) { pattern ->
                    val fraction = pattern.count.toFloat() / maxPatternCount.toFloat()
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
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = pattern.categoryCode,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = DeepDuskBlue
                                )
                                Text(
                                    text = "${pattern.count} signals",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(CircleShape)
                                    .background(SkyTint)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(fraction.coerceIn(0.08f, 1.0f))
                                        .clip(CircleShape)
                                        .background(DeepDuskBlue)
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

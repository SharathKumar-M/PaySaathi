package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.PaySaathiStrings
import com.example.domain.model.DataUiState
import com.example.domain.model.ScamGymProgressRecord
import com.example.domain.scamgym.ScamGymCatalog
import com.example.domain.scamgym.ScamGymScenario
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.components.ReadAloudButton
import com.example.ui.components.ScamGymBannerIllustration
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

@Composable
fun ScamGymScreen(
    language: AppLanguage,
    strings: PaySaathiStrings,
    progressState: DataUiState<List<ScamGymProgressRecord>>,
    isSpeaking: Boolean,
    onSelectAnswer: (scenarioId: String, choiceId: String, safeChoice: Boolean) -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeak: () -> Unit
) {
    val scenarios = remember { ScamGymCatalog.scenarios }
    val localSelection = remember { mutableStateMapOf<String, String>() }

    val savedMap = remember(progressState) {
        (progressState as? DataUiState.Success)?.data?.associateBy { it.scenarioId } ?: emptyMap()
    }
    val completedSafeCount = scenarios.count { s -> savedMap[s.id]?.correct == true }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Mandatory Synthetic Practice Label Banner
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = RiskAmberContainer,
                    border = BorderStroke(1.5.dp, WarmGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scam_gym_synthetic_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.School, contentDescription = null, tint = RiskAmberOnContainer)
                        Text(
                            text = strings.scamGymPracticeBanner,
                            style = MaterialTheme.typography.labelLarge,
                            color = RiskAmberOnContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Friendly Trophy Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                ) {
                    ScamGymBannerIllustration(modifier = Modifier.fillMaxSize())
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                            .fillMaxWidth(0.72f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = strings.scamGymTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Safe Drills Mastered: $completedSafeCount / ${scenarios.size}",
                            style = MaterialTheme.typography.titleSmall,
                            color = WarmGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (progressState is DataUiState.Error) {
                item { FriendlyErrorCard(message = progressState.message) }
            }

            items(scenarios, key = { it.id }) { scenario ->
                val chosenId = localSelection[scenario.id] ?: savedMap[scenario.id]?.selectedChoice
                ScamGymScenarioCard(
                    scenario = scenario,
                    language = language,
                    strings = strings,
                    selectedChoiceId = chosenId,
                    isSpeaking = isSpeaking,
                    onChoose = { choiceId, safeChoice ->
                        localSelection[scenario.id] = choiceId
                        onSelectAnswer(scenario.id, choiceId, safeChoice)
                    },
                    onSpeak = onSpeak,
                    onStopSpeak = onStopSpeak
                )
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ScamGymScenarioCard(
    scenario: ScamGymScenario,
    language: AppLanguage,
    strings: PaySaathiStrings,
    selectedChoiceId: String?,
    isSpeaking: Boolean,
    onChoose: (String, Boolean) -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeak: () -> Unit
) {
    val selectedChoice = scenario.choices.firstOrNull { it.id == selectedChoiceId }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scam_gym_card_${scenario.id}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(
            width = 1.5.dp,
            color = when {
                selectedChoice?.safeChoice == true -> ForestGreen
                selectedChoice != null -> MaterialTheme.colorScheme.error
                else -> SoftSage
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SoftSage
                ) {
                    Text(
                        text = scenario.channel,
                        style = MaterialTheme.typography.labelMedium,
                        color = ForestGreen,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                if (selectedChoice?.safeChoice == true) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Completed safely",
                        tint = ForestGreen
                    )
                }
            }

            Text(
                text = scenario.title(language),
                style = MaterialTheme.typography.titleLarge,
                color = ForestGreen,
                fontWeight = FontWeight.Bold
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = scenario.prompt(language),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(14.dp)
                )
            }

            ReadAloudButton(
                textToSpeak = "${scenario.title(language)}. ${scenario.prompt(language)}",
                isSpeaking = isSpeaking,
                strings = strings,
                onSpeak = onSpeak,
                onStop = onStopSpeak
            )

            // Interactive Decision Buttons
            scenario.choices.forEach { choice ->
                val isSelected = choice.id == selectedChoiceId
                if (isSelected) {
                    Button(
                        onClick = { onChoose(choice.id, choice.safeChoice) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("gym_choice_${scenario.id}_${choice.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (choice.safeChoice) ForestGreen else MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text(
                            text = choice.label(language),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = { onChoose(choice.id, choice.safeChoice) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("gym_choice_${scenario.id}_${choice.id}"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, ForestGreen.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = choice.label(language),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
            }

            // Coaching Feedback once answered
            if (selectedChoice != null) {
                val bg = if (selectedChoice.safeChoice) RiskGreenContainer else RiskRedContainer
                val fg = if (selectedChoice.safeChoice) RiskGreenOnContainer else RiskRedOnContainer
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = bg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = fg)
                            Text(
                                text = if (selectedChoice.safeChoice) "Great Safety Instinct!" else "Watch Out — That's a Trap!",
                                style = MaterialTheme.typography.titleSmall,
                                color = fg,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = scenario.coaching(language),
                            style = MaterialTheme.typography.bodyMedium,
                            color = fg
                        )
                        scenario.cluesEn.forEach { clue ->
                            Text(
                                text = "• $clue",
                                style = MaterialTheme.typography.bodySmall,
                                color = fg
                            )
                        }
                    }
                }
            }
        }
    }
}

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.domain.scamgym.ScamGymChoice
import com.example.domain.scamgym.ScamGymScenario
import com.example.ui.components.AppBackground
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.components.GlassSurface
import com.example.ui.components.ReadAloudButton
import com.example.ui.components.ScamGymBannerIllustration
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
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer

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

    AppBackground {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Synthetic Practice Label Banner
                item {
                    Surface(
                        shape = CircleShape,
                        color = WarningAmberContainer,
                        border = BorderStroke(1.2.dp, WarningAmber),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scam_gym_synthetic_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.School, contentDescription = null, tint = WarningAmber)
                            Text(
                                text = strings.scamGymPracticeBanner,
                                style = MaterialTheme.typography.bodyLarge,
                                color = WarningAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Trophy Banner (3D Canvas Header)
                item {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                        ) {
                            ScamGymBannerIllustration(modifier = Modifier.fillMaxSize())
                            Column(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(horizontal = 22.dp, vertical = 16.dp)
                                    .fillMaxWidth(0.72f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = strings.scamGymTitle,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Safe Drills Mastered: $completedSafeCount / ${scenarios.size}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = DeepDuskBlue,
                                    fontWeight = FontWeight.Bold
                                )
                            }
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
                        onChoose = { choice ->
                            localSelection[scenario.id] = choice.id
                            onSelectAnswer(scenario.id, choice.id, choice.safeChoice)
                        },
                        onSpeak = onSpeak,
                        onStopSpeak = onStopSpeak
                    )
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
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
    onChoose: (ScamGymChoice) -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeak: () -> Unit
) {
    val title = scenario.title(language)
    val body = scenario.prompt(language)
    val explanation = scenario.coaching(language)

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scam_gym_scenario_${scenario.id}"),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                scenario.choices.forEach { choice ->
                    val choiceText = choice.label(language)
                    val isChosen = selectedChoiceId == choice.id

                    val (containerColor, contentColor, borderColor) = when {
                        !isChosen -> Triple(SkyTint, TextPrimary, GlassBorderColor)
                        choice.safeChoice -> Triple(RiskGreenContainer, RiskGreenOnContainer, RiskGreenOnContainer)
                        else -> Triple(RiskRedContainer, RiskRedOnContainer, MaterialTheme.colorScheme.error)
                    }

                    OutlinedButton(
                        onClick = { onChoose(choice) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("scam_gym_choice_${scenario.id}_${choice.id}"),
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = containerColor,
                            contentColor = contentColor
                        ),
                        border = BorderStroke(1.5.dp, borderColor)
                    ) {
                        Text(
                            text = choiceText,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            if (!selectedChoiceId.isNullOrBlank()) {
                val selectedChoice = scenario.choices.firstOrNull { it.id == selectedChoiceId }
                if (selectedChoice != null) {
                    val (bg, fg, border) = if (selectedChoice.safeChoice) {
                        Triple(RiskGreenContainer, RiskGreenOnContainer, RiskGreenOnContainer)
                    } else {
                        Triple(RiskRedContainer, RiskRedOnContainer, MaterialTheme.colorScheme.error)
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = bg,
                        border = BorderStroke(1.5.dp, border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (selectedChoice.safeChoice) Icons.Default.CheckCircle else Icons.Default.Info,
                                    contentDescription = null,
                                    tint = fg
                                )
                                Text(
                                    text = if (selectedChoice.safeChoice) "Safe Choice!" else "Scam Risk Warning!",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = fg,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = explanation,
                                style = MaterialTheme.typography.bodyLarge,
                                color = fg
                            )
                        }
                    }

                    ReadAloudButton(
                        textToSpeak = "$title. $explanation",
                        isSpeaking = isSpeaking,
                        strings = strings,
                        onSpeak = onSpeak,
                        onStop = onStopSpeak
                    )
                }
            }
        }
    }
}

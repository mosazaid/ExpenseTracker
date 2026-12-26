package com.mousa.mizani.presentation.feature.features

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.mousa.mizani.R
import com.mousa.mizani.data.preferences.GameFeature
import com.mousa.mizani.domain.features.FeatureChoices
import com.mousa.mizani.domain.features.HomeCard
import com.mousa.mizani.domain.features.ToolGroup
import com.mousa.mizani.presentation.common.AppTopBar
import com.mousa.mizani.presentation.feature.gamification.text
import com.mousa.mizani.presentation.feature.settings.components.SettingsGroupHeader
import com.mousa.mizani.presentation.feature.settings.components.SettingsSwitchRow

/** Shown once after the guide (or after the update for existing users). */
@Composable
fun FeatureSetupScreen(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: FeatureChoicesViewModel = hiltViewModel()) {
    Column(modifier = modifier.fillMaxSize()) {
        Text(
            stringResource(R.string.features_setup_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp)
        )
        FeatureChoicesBody(viewModel, Modifier.weight(1f))
        Button(
            onClick = { viewModel.finishSetup(onDone) },
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) { Text(stringResource(R.string.features_setup_done)) }
    }
}

/** Settings → Show and hide features. */
@Composable
fun FeatureSettingsScreen(navController: NavController, viewModel: FeatureChoicesViewModel = hiltViewModel()) {
    Scaffold(topBar = { AppTopBar(title = stringResource(R.string.features_title), navController = navController, canNavigateBack = true) }) { padding ->
        FeatureChoicesBody(viewModel, Modifier.padding(padding))
    }
}

@Composable
private fun FeatureChoicesBody(viewModel: FeatureChoicesViewModel, modifier: Modifier = Modifier) {
    val choices by viewModel.choices.collectAsState()
    val motivation by viewModel.motivation.collectAsState()
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            stringResource(R.string.features_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
        PresetButtons(onPreset = viewModel::applyPreset)

        SettingsGroupHeader(stringResource(R.string.features_group_cards))
        HomeCard.entries.forEach { card ->
            val text = card.text()
            SettingsSwitchRow(stringResource(text.title), stringResource(text.summary), choices.shows(card)) { viewModel.setCard(card, it) }
        }
        HorizontalDivider()

        SettingsGroupHeader(stringResource(R.string.features_group_tools))
        ToolGroup.entries.forEach { tool ->
            val text = tool.text()
            SettingsSwitchRow(stringResource(text.title), stringResource(text.summary), choices.shows(tool)) { viewModel.setTool(tool, it) }
        }
        HorizontalDivider()

        SettingsGroupHeader(stringResource(R.string.game_settings_title))
        GameFeature.entries.forEach { feature ->
            val text = feature.text()
            SettingsSwitchRow(stringResource(text.title), stringResource(text.summary), feature in motivation) {
                viewModel.setMotivation(feature, it)
            }
        }
    }
}

@Composable
private fun PresetButtons(onPreset: (FeatureChoices) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(onClick = { onPreset(FeatureChoices.SIMPLE) }, modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.features_preset_simple))
        }
        OutlinedButton(onClick = { onPreset(FeatureChoices.EVERYTHING) }, modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.features_preset_everything))
        }
    }
}

private data class ChoiceText(@StringRes val title: Int, @StringRes val summary: Int)

private fun HomeCard.text(): ChoiceText = when (this) {
    HomeCard.MONTH_SUMMARY -> ChoiceText(R.string.features_card_month, R.string.features_card_month_summary)
    HomeCard.HEALTH_SCORE -> ChoiceText(R.string.features_card_health, R.string.features_card_health_summary)
    HomeCard.PLAN_BUDGETS -> ChoiceText(R.string.features_card_plan, R.string.features_card_plan_summary)
    HomeCard.INSIGHTS -> ChoiceText(R.string.features_card_insights, R.string.features_card_insights_summary)
    HomeCard.SMS_INBOX -> ChoiceText(R.string.features_card_sms, R.string.features_card_sms_summary)
    HomeCard.RECENT_ACTIVITY -> ChoiceText(R.string.features_card_recent, R.string.features_card_recent_summary)
    HomeCard.LOAN_BANNERS -> ChoiceText(R.string.features_card_loans, R.string.features_card_loans_summary)
}

private fun ToolGroup.text(): ChoiceText = when (this) {
    ToolGroup.ISLAMIC -> ChoiceText(R.string.features_tool_islamic, R.string.features_tool_islamic_summary)
    ToolGroup.TRAVEL -> ChoiceText(R.string.features_tool_travel, R.string.features_tool_travel_summary)
    ToolGroup.PLANNING_EXTRAS -> ChoiceText(R.string.features_tool_planning, R.string.features_tool_planning_summary)
}

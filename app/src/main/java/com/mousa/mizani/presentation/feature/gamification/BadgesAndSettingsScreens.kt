package com.mousa.mizani.presentation.feature.gamification

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.mousa.mizani.R
import com.mousa.mizani.data.preferences.GameFeature
import com.mousa.mizani.domain.gamification.Badge
import com.mousa.mizani.presentation.common.AppTopBar
import com.mousa.mizani.presentation.feature.settings.components.SettingsSwitchRow

private const val LOCKED_ALPHA = 0.4f

/** The quiet badge shelf in More (B3): earned badges in colour, the rest greyed with how to earn them. */
@Composable
fun BadgesScreen(navController: NavController, viewModel: GamificationViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) { viewModel.refresh() }
    Scaffold(topBar = { AppTopBar(title = stringResource(R.string.game_badges_title), navController = navController, canNavigateBack = true) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    stringResource(R.string.game_badges_count, state.earnedBadges.size, Badge.entries.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(Badge.entries, key = { it.name }) { badge -> BadgeRow(badge, isEarned = badge in state.earnedBadges) }
        }
    }
}

@Composable
private fun BadgeRow(badge: Badge, isEarned: Boolean) {
    val text = badge.text()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().alpha(if (isEarned) 1f else LOCKED_ALPHA)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (isEarned) text.emoji else "🔒", style = MaterialTheme.typography.headlineSmall)
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(text.title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(stringResource(text.howTo), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Settings → Motivation: one switch per gamification feature. */
@Composable
fun MotivationSettingsScreen(navController: NavController, viewModel: GamificationViewModel = hiltViewModel()) {
    val enabled by viewModel.enabledFeatures.collectAsState()
    Scaffold(topBar = { AppTopBar(title = stringResource(R.string.game_settings_title), navController = navController, canNavigateBack = true) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            Text(
                stringResource(R.string.game_settings_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
            GameFeature.entries.forEach { feature ->
                val text = feature.text()
                SettingsSwitchRow(
                    title = stringResource(text.title),
                    summary = stringResource(text.summary),
                    checked = feature in enabled,
                    onCheckedChange = { viewModel.setFeatureEnabled(feature, it) }
                )
            }
        }
    }
}

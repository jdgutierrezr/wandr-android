package com.kotlin.wandr.ui.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kotlin.wandr.domain.model.QuestHistoryItem
import com.kotlin.wandr.ui.components.BadgeStyle
import com.kotlin.wandr.ui.components.StatusBadge
import com.kotlin.wandr.ui.components.WandrTopBar
import com.kotlin.wandr.ui.theme.WandrTheme

@Composable
fun CompletedQuestsRoute(
    onBack: () -> Unit,
    onOpenQuest: (questId: String) -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CompletedQuestsScreen(
        history = state.history,
        isLoading = state.isLoading && state.history.isEmpty(),
        isShowingSavedData = state.isShowingSavedData,
        onBack = onBack,
        onOpenQuest = onOpenQuest,
    )
}

@Composable
fun CompletedQuestsScreen(
    history: List<QuestHistoryItem>,
    isLoading: Boolean,
    isShowingSavedData: Boolean,
    onBack: () -> Unit,
    onOpenQuest: (questId: String) -> Unit = {},
) {
    Scaffold(
        topBar = { WandrTopBar(title = "Completed quests", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        when {
            isLoading -> Centered(padding) { CircularProgressIndicator() }
            history.isEmpty() -> Centered(padding) {
                Text("No completed quests yet", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Finish a quest and it will show up here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WandrTheme.colors.textSecondary,
                )
            }
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = WandrTheme.spacing.screen, vertical = WandrTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.md),
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                if (isShowingSavedData) {
                    item { StatusBadge(text = "Offline · showing saved data", style = BadgeStyle.Neutral) }
                }
                items(history, key = { "${it.questId}-${it.completedAt}" }) { item ->
                    CompletedQuestRow(item, onClick = { onOpenQuest(item.questId) })
                }
            }
        }
    }
}

@Composable
private fun Centered(padding: PaddingValues, content: @Composable () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().padding(padding).padding(WandrTheme.spacing.screen),
    ) { content() }
}

@Preview(showBackground = true)
@Composable
private fun CompletedQuestsScreenPreview() {
    WandrTheme {
        CompletedQuestsScreen(history = emptyList(), isLoading = false, isShowingSavedData = false, onBack = {})
    }
}


package com.kotlin.wandr.ui.feature.sponsoredquest

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kotlin.wandr.domain.model.ActiveUser
import com.kotlin.wandr.domain.model.SponsoredQuest

@Composable
fun SponsoredQuestRoute(
    onBack: () -> Unit,
    onOpenQuest: (String) -> Unit,
    viewModel: SponsoredQuestViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    SponsoredQuestScreen(
        state = state,
        onBack = onBack,
        onRefresh = viewModel::refresh,
        onOpenQuest = onOpenQuest,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SponsoredQuestScreen(
    state: SponsoredQuestUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenQuest: (String) -> Unit,
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector =
                                Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor =
                        MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->

        if (state.isLoading && state.user == null) {

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

        } else {

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(
                    horizontal = 20.dp,
                    vertical = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {

                item {
                    Text(
                        text = "Sponsored Quest",
                        style =
                            MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }

                if (state.isOffline || state.isSaved) {
                    item {
                        SponsoredQuestOfflineNotice(
                            isSaved = state.isSaved,
                            onRefresh = onRefresh,
                        )
                    }
                }

                if (state.isLoading) {
                    item {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                state.errorMessage?.let {
                    item {
                        Column(
                            verticalArrangement =
                                Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Could not load sponsored quests.",
                                color = MaterialTheme.colorScheme.error,
                            )

                            OutlinedButton(onClick = onRefresh) {
                                Text("Retry")
                            }
                        }
                    }
                }

                val user = state.user

                if (user != null) {

                    item {
                        Text(
                            text = user.name,
                            style =
                                MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    item {
                        UserActivityCard(user = user)
                    }

                    when {

                        user.completedQuests < 5 -> {
                            item {
                                SponsoredQuestMessage(
                                    message = "Complete at least 5 quests " +
                                            "this month to unlock sponsored " +
                                            "quest opportunities.",
                                )
                            }
                        }

                        user.hasTriedSponsoredQuest -> {
                            item {
                                SponsoredQuestMessage(
                                    message = "You have already tried " +
                                            "a sponsored quest.",
                                )
                            }
                        }

                        user.sponsoredQuests.isEmpty() -> {
                            item {
                                SponsoredQuestMessage(
                                    message = "No sponsored quests " +
                                            "available right now.",
                                )
                            }
                        }

                        else -> {

                            item {
                                Text(
                                    text = "Sponsored for you",
                                    style =
                                        MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color =
                                        MaterialTheme.colorScheme.secondary,
                                )
                            }

                            items(
                                items = user.sponsoredQuests,
                                key = { it.id },
                            ) { quest ->

                                Column(
                                    verticalArrangement =
                                        Arrangement.spacedBy(10.dp),
                                ) {

                                    SponsoredQuestCard(
                                        quest = quest,
                                        onClick = {
                                            onOpenQuest(quest.questId)
                                        },
                                    )

                                    Text(
                                        text = "Recommended because you " +
                                                "completed ${user.completedQuests} " +
                                                "quests this month.",
                                        style =
                                            MaterialTheme.typography.bodySmall,
                                        color =
                                            MaterialTheme.colorScheme
                                                .onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserActivityCard(
    user: ActiveUser,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {

            Text(
                text = "${user.completedQuests} quests completed this month",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            Text(
                text = if (user.hasTriedSponsoredQuest) {
                    "You have already tried a sponsored quest"
                } else {
                    "You haven't tried a sponsored quest yet"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SponsoredQuestCard(
    quest: SponsoredQuest,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp,
        ),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {

            Surface(
                modifier = Modifier.size(64.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondary,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MusicNote,
                        contentDescription = null,
                        modifier = Modifier.size(30.dp),
                        tint = MaterialTheme.colorScheme.onSecondary,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {

                Text(
                    text = quest.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )

                Text(
                    text = "Sponsored by ${quest.sponsorName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccessTime,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint =
                            MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Text(
                        text = "${quest.duration} min",
                        style = MaterialTheme.typography.labelSmall,
                        color =
                            MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SponsoredQuestMessage(
    message: String,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(18.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SponsoredQuestOfflineNotice(
    isSaved: Boolean,
    onRefresh: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {

            Text(
                text = if (isSaved) {
                    "Showing saved sponsored quest information. " +
                            "Data may be outdated."
                } else {
                    "No internet connection."
                },
                style = MaterialTheme.typography.bodySmall,
            )

            TextButton(onClick = onRefresh) {
                Text("Retry")
            }
        }
    }
}

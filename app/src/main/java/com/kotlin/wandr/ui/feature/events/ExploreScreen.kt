package com.kotlin.wandr.ui.feature.events

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.kotlin.wandr.domain.model.Event
import com.kotlin.wandr.domain.model.Quest
import com.kotlin.wandr.ui.components.OfflineNotice
import com.kotlin.wandr.ui.components.isOfflineError
import com.kotlin.wandr.ui.components.CoverImage
import com.kotlin.wandr.ui.components.MainTab
import com.kotlin.wandr.ui.components.QuestRow
import com.kotlin.wandr.ui.components.SecondaryButton
import com.kotlin.wandr.ui.components.WandrBottomBar
import androidx.compose.material3.Scaffold
import com.kotlin.wandr.ui.components.WandrTopBar
import com.kotlin.wandr.ui.feature.quest.QuestDetailSheet
import com.kotlin.wandr.ui.theme.WandrTheme
import java.time.ZoneId
import java.util.Locale
import java.time.format.DateTimeFormatter
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.runtime.saveable.rememberSaveable

@Composable
fun ExploreRoute(
    onSelectTab: (MainTab) -> Unit = {},
    onOpenTracker: (questId: String) -> Unit = {},
    viewModel: ExploreViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var openQuestId by rememberSaveable { mutableStateOf<String?>(null) }

    ExploreScreen(
        state = state,
        onRefresh = viewModel::refresh,
        onSearchQueryChanged = viewModel::onSearchQueryChanged,
        onCategorySelected = viewModel::onCategorySelected,
        onSelectTab = onSelectTab,
        onOpenQuest = { openQuestId = it },
        onToggleAllQuests = viewModel::toggleAllQuests,
        onRetryAllQuests = viewModel::loadAllQuests,
    )

    openQuestId?.let { id ->
        QuestDetailSheet(
            questId = id,
            onDismiss = { openQuestId = null },
            onOpenTracker = onOpenTracker,
        )
    }
}

@Composable
fun ExploreScreen(
    state: ExploreUiState,
    onRefresh: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onCategorySelected: (String) -> Unit,
    onSelectTab: (MainTab) -> Unit = {},
    onOpenQuest: (String) -> Unit = {},
    onToggleAllQuests: () -> Unit = {},
    onRetryAllQuests: () -> Unit = {},
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }

    val categories = listOf("All", "Outdoor", "Food", "Culture", "Music")

    Scaffold(
        topBar = { WandrTopBar(title = "Explore") },
        bottomBar = { WandrBottomBar(selected = MainTab.EXPLORE, onSelect = onSelectTab) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        onSearchQueryChanged(it)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search quests in Bogotá.") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null)
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                    ),
                )

                Spacer(Modifier.height(20.dp))
            }

            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "This Week",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = WandrTheme.colors.textSecondary,
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    categories.forEach { category ->
                        ExploreCategoryChip(
                            text = category,
                            selected = selectedCategory == category,
                            onClick = {
                                selectedCategory = category
                                onCategorySelected(category)
                            },
                        )
                    }
                }

                Spacer(Modifier.height(28.dp))
            }

            item {
                ExploreSectionHeader(
                    title = "Featured Experiences",
                    onSeeAll = null,
                )

                Spacer(Modifier.height(12.dp))

                if (state.isLoadingEvents && state.events.isEmpty()) {
                    LoadingExploreSection()
                } else if (state.filteredEvents.isEmpty()) {
                    EmptyEventsSection()
                } else {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        state.filteredEvents.take(8).forEach { event ->
                            EventExploreCard(event)
                        }
                    }
                }

                Spacer(Modifier.height(34.dp))
            }

            item {
                ExploreSectionHeader(
                    title = "Featured Quests",
                    count = state.filteredQuests.size,
                    onSeeAll = null,
                )

                Spacer(Modifier.height(12.dp))

                if (state.isLoadingQuests && state.quests.isEmpty()) {
                    LoadingExploreSection()
                } else if (state.filteredQuests.isEmpty()) {
                    EmptyQuestsSection()
                } else {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        state.filteredQuests.take(8).forEach { quest ->
                            FeaturedQuestCard(quest, onClick = { onOpenQuest(quest.id) })
                        }
                    }
                }
            }

            item {
                if (state.isShowingSavedData) {
                    Spacer(Modifier.height(18.dp))
                    OfflineNotice("Offline · showing saved activities")
                }
            }

            item {
                if (isOfflineError(state.errorMessage)) {
                    if (!state.isShowingSavedData) {
                        Spacer(Modifier.height(18.dp))
                        OfflineNotice("You're offline. Some content may not be available")
                    }
                } else if (state.errorMessage != null) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            state.errorMessage,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        TextButton(onClick = onRefresh) { Text("Retry") }
                    }
                }
            }

            item {
                Spacer(Modifier.height(34.dp))

                SecondaryButton(
                    text = if (state.showAllQuests) "Hide all quests" else "See all quests",
                    onClick = onToggleAllQuests,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = Icons.Outlined.Explore,
                )
            }

            if (state.showAllQuests) {
                allQuestsItems(state = state, onOpenQuest = onOpenQuest, onRetry = onRetryAllQuests)
            }
        }
    }
}

@Composable
private fun ExploreCategoryChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = if (selected) null else androidx.compose.foundation.BorderStroke(
            1.dp,
            WandrTheme.colors.border,
        ),
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
            color = if (selected) Color.White else MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun ExploreSectionHeader(
    title: String,
    count: Int? = null,
    onSeeAll: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (count != null) {
            Text(
                count.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = WandrTheme.colors.textSecondary,
            )
        }
        if (onSeeAll != null) {
            TextButton(onClick = onSeeAll) { Text("See all") }
        }
    }
}

@Composable
private fun EventExploreCard(event: Event) {
    Card(
        modifier = Modifier.width(235.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column {
            CoverImage(
                imageUrl = event.coverImageUrl,
                contentDescription = event.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp),
            )

            Column(Modifier.padding(14.dp)) {
                Text(
                    event.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.AccessTime,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = WandrTheme.colors.textSecondary,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        formatEventDate(event),
                        style = MaterialTheme.typography.bodySmall,
                        color = WandrTheme.colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (event.placeName != null) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        event.placeName,
                        style = MaterialTheme.typography.bodySmall,
                        color = WandrTheme.colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedQuestCard(quest: Quest, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .width(250.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column {
            Box {
                CoverImage(
                    imageUrl = quest.coverImageUrl,
                    contentDescription = quest.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                )
                if (quest.tags.isNotEmpty()) {
                    Text(
                        quest.tags.first().uppercase(),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Column(Modifier.padding(14.dp)) {
                Text(
                    quest.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.AccessTime,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = WandrTheme.colors.textSecondary,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "${quest.estimatedDurationMin ?: 0} min",
                        style = MaterialTheme.typography.bodySmall,
                        color = WandrTheme.colors.textSecondary,
                    )
                }
            }
        }
    }
}

private fun LazyListScope.allQuestsItems(
    state: ExploreUiState,
    onOpenQuest: (String) -> Unit,
    onRetry: () -> Unit,
) {
    item { Spacer(Modifier.height(16.dp)) }

    when {
        state.isLoadingAllQuests -> item { LoadingExploreSection() }
        state.allQuestsError != null -> item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    state.allQuestsError,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(onClick = onRetry) { Text("Retry") }
            }
        }
        state.allQuests.isEmpty() -> item {
            Text(
                "You've already started or finished every quest. Nice!",
                modifier = Modifier.padding(vertical = 20.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = WandrTheme.colors.textSecondary,
            )
        }
        else -> {
            item {
                Text(
                    "${state.allQuests.size} quests you haven't tried yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = WandrTheme.colors.textSecondary,
                )
            }
            items(state.allQuests, key = { it.id }) { quest ->
                val subtitle = remember(quest) {
                    listOfNotNull(
                        quest.placeName,
                        quest.distanceKm?.let { String.format(Locale.US, "%.1f km", it) },
                    ).joinToString(" · ")
                }

                Spacer(Modifier.height(12.dp))

                QuestRow(
                    title = quest.title,
                    subtitle = subtitle,
                    imageUrl = quest.coverImageUrl,
                    xp = quest.pointsReward,
                    onClick = { onOpenQuest(quest.id) },
                )
            }
        }
    }
}

@Composable
private fun EmptyEventsSection() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Outlined.CalendarMonth,
            contentDescription = null,
            modifier = Modifier.size(34.dp),
            tint = WandrTheme.colors.successBorder,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "No events found.",
            style = MaterialTheme.typography.bodyLarge,
            color = WandrTheme.colors.textSecondary,
        )
    }
}

@Composable
private fun EmptyQuestsSection() {
    Text(
        "No quests match your search or category.",
        modifier = Modifier.padding(vertical = 28.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = WandrTheme.colors.textSecondary,
    )
}

@Composable
private fun LoadingExploreSection() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.CircularProgressIndicator()
    }
}

private val EVENT_DATE_FORMAT = DateTimeFormatter.ofPattern("EEE · h:mm a")

private fun formatEventDate(event: Event): String =
    event.startsAt
        .atZone(ZoneId.systemDefault())
        .format(EVENT_DATE_FORMAT)

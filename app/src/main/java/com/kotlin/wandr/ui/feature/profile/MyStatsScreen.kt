package com.kotlin.wandr.ui.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kotlin.wandr.domain.model.CategoryShare
import com.kotlin.wandr.domain.model.MonthCount
import com.kotlin.wandr.domain.model.MyStats
import com.kotlin.wandr.domain.model.TimeSlot
import com.kotlin.wandr.domain.model.TimeSlotShare
import com.kotlin.wandr.ui.components.BadgeStyle
import com.kotlin.wandr.ui.components.SecondaryButton
import com.kotlin.wandr.ui.components.SectionLabel
import com.kotlin.wandr.ui.components.StatusBadge
import com.kotlin.wandr.ui.components.WandrCard
import com.kotlin.wandr.ui.components.WandrTopBar
import com.kotlin.wandr.ui.theme.WandrTheme
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val SAVED_DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM HH:mm", Locale.US)

@Composable
fun MyStatsRoute(
    onBack: () -> Unit,
    viewModel: MyStatsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    MyStatsScreen(state = state, onBack = onBack, onRefresh = viewModel::load)
}

@Composable
fun MyStatsScreen(
    state: MyStatsUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
) {
    Scaffold(
        topBar = {
            WandrTopBar(
                title = "My stats",
                onBack = onBack,
                actions = {
                    IconButton(onClick = onRefresh, enabled = !state.isLoading) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        val stats = state.stats
        when {
            stats == null && state.isLoading -> Centered(padding) { CircularProgressIndicator() }
            stats == null -> Centered(padding) {
                Text("We couldn't load your stats", style = MaterialTheme.typography.titleMedium)
                SecondaryText("${state.errorMessage.orEmpty()}. They will load when you're online.")
                SecondaryButton(text = "Try again", onClick = onRefresh, leadingIcon = Icons.Rounded.Refresh)
            }
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = WandrTheme.spacing.screen, vertical = WandrTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.md),
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                if (state.isShowingSaved) {
                    item { SavedStatsBadge(stats.calculatedAtMillis) }
                }
                if (stats.completed == 0) {
                    item { SecondaryText("Complete your first quest to see your stats.") }
                } else {
                    item { SummaryCard(stats) }
                    item { PlacesCard(stats) }
                    item { CategoriesCard(stats.topCategories) }
                    item { ActiveHoursCard(stats.mainTimeSlot, stats.timeSlots) }
                    item { MonthsCard(stats.months) }
                }
            }
        }
    }
}

@Composable
private fun SavedStatsBadge(calculatedAtMillis: Long) {
    val date = Instant.ofEpochMilli(calculatedAtMillis)
        .atZone(ZoneId.systemDefault())
        .format(SAVED_DATE_FORMAT)
    StatusBadge(text = "Offline · calculated on $date", style = BadgeStyle.Neutral)
}

@Composable
private fun SummaryCard(stats: MyStats) {
    StatsCard(title = "Quests") {
        Row(Modifier.fillMaxWidth()) {
            BigNumber("${stats.completed}", "Completed", Modifier.weight(1f))
            BigNumber("${stats.abandoned}", "Abandoned", Modifier.weight(1f))
            BigNumber(stats.completionRate?.let { "$it%" } ?: "—", "Completion rate", Modifier.weight(1f))
        }
    }
}

@Composable
private fun PlacesCard(stats: MyStats) {
    StatsCard(title = "Places") {
        Row(Modifier.fillMaxWidth()) {
            BigNumber("${stats.distinctPlaces}", "Places visited", Modifier.weight(1f))
            BigNumber(String.format(Locale.US, "≈ %.1f km", stats.distanceKm), "Distance", Modifier.weight(1f))
        }
        SecondaryText("Straight-line distance between the places you visited, in order.")
    }
}

@Composable
private fun CategoriesCard(categories: List<CategoryShare>) {
    StatsCard(title = "Favorite categories") {
        categories.forEach { share ->
            ShareRow(label = share.category.replaceFirstChar { it.uppercase() }, percent = share.percent)
        }
    }
}

@Composable
private fun ActiveHoursCard(mainSlot: TimeSlot?, slots: List<TimeSlotShare>) {
    StatsCard(title = "Active hours") {
        if (mainSlot != null) {
            Text(mainSlot.sentence, style = MaterialTheme.typography.titleMedium)
        }
        slots.forEach { ShareRow(label = it.slot.label, percent = it.percent) }
    }
}

@Composable
private fun MonthsCard(months: List<MonthCount>) {
    val max = months.maxOfOrNull { it.completed }?.coerceAtLeast(1) ?: 1
    StatsCard(title = "Quests per month") {
        Row(horizontalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm), modifier = Modifier.fillMaxWidth()) {
            months.forEach { month ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text("${month.completed}", style = MaterialTheme.typography.labelMedium)
                    Box(contentAlignment = Alignment.BottomCenter, modifier = Modifier.fillMaxWidth().height(100.dp)) {
                        // An empty month still shows a thin baseline
                        val fraction = (month.completed.toFloat() / max).coerceAtLeast(0.03f)
                        Bar(Modifier.fillMaxWidth(0.7f).fillMaxHeight(fraction))
                    }
                    SecondaryText(shortMonth(month.month))
                }
            }
        }
    }
}

@Composable
private fun StatsCard(title: String, content: @Composable () -> Unit) {
    WandrCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm)) {
            SectionLabel(title)
            content()
        }
    }
}

@Composable
private fun BigNumber(value: String, label: String, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge)
        SecondaryText(label)
    }
}

/** A label, its percentage and a horizontal bar of that size. */
@Composable
private fun ShareRow(label: String, percent: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.xs)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text("$percent%", style = MaterialTheme.typography.labelMedium)
        }
        Bar(Modifier.fillMaxWidth(percent / 100f).height(8.dp))
    }
}

@Composable
private fun Bar(modifier: Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)))
}

@Composable
private fun SecondaryText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = WandrTheme.colors.textSecondary,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun Centered(padding: PaddingValues, content: @Composable () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().padding(padding).padding(WandrTheme.spacing.screen),
    ) { content() }
}

private val TimeSlot.label: String
    get() = when (this) {
        TimeSlot.MORNING -> "Morning (6:00 – 11:59)"
        TimeSlot.AFTERNOON -> "Afternoon (12:00 – 17:59)"
        TimeSlot.NIGHT -> "Night (18:00 – 5:59)"
    }

private val TimeSlot.sentence: String
    get() = when (this) {
        TimeSlot.MORNING -> "You're most active in the morning"
        TimeSlot.AFTERNOON -> "You're most active in the afternoon"
        TimeSlot.NIGHT -> "You're most active at night"
    }

/** "2026-11" → "Nov". */
private fun shortMonth(month: String): String =
    YearMonth.parse(month).month.getDisplayName(TextStyle.SHORT, Locale.US)

@Preview(showBackground = true)
@Composable
private fun MyStatsScreenPreview() {
    WandrTheme {
        MyStatsScreen(
            state = MyStatsUiState(
                isLoading = false,
                stats = MyStats(
                    completed = 9,
                    abandoned = 3,
                    completionRate = 75,
                    distinctPlaces = 7,
                    topCategories = listOf(CategoryShare("park", 45), CategoryShare("museum", 33)),
                    mainTimeSlot = TimeSlot.AFTERNOON,
                    timeSlots = listOf(
                        TimeSlotShare(TimeSlot.MORNING, 22),
                        TimeSlotShare(TimeSlot.AFTERNOON, 56),
                        TimeSlotShare(TimeSlot.NIGHT, 22),
                    ),
                    months = listOf(
                        MonthCount("2026-06", 0),
                        MonthCount("2026-07", 1),
                        MonthCount("2026-08", 2),
                        MonthCount("2026-09", 0),
                        MonthCount("2026-10", 4),
                        MonthCount("2026-11", 2),
                    ),
                    distanceKm = 12.4,
                    calculatedAtMillis = 0,
                ),
            ),
            onBack = {},
            onRefresh = {},
        )
    }
}

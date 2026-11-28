package com.kotlin.wandr.ui.feature.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kotlin.wandr.domain.model.JournalPhotoLoadDay
import com.kotlin.wandr.domain.model.JournalPhotoLoadReport
import com.kotlin.wandr.domain.model.JournalPhotoSource
import com.kotlin.wandr.ui.components.BadgeStyle
import com.kotlin.wandr.ui.components.SecondaryButton
import com.kotlin.wandr.ui.components.SectionLabel
import com.kotlin.wandr.ui.components.StatusBadge
import com.kotlin.wandr.ui.components.WandrCard
import com.kotlin.wandr.ui.components.WandrProgressBar
import com.kotlin.wandr.ui.components.WandrTopBar
import com.kotlin.wandr.ui.theme.WandrTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun JournalPhotoLoadRoute(
    onBack: () -> Unit,
    viewModel: JournalPhotoLoadViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.onErrorShown()
        }
    }

    JournalPhotoLoadScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onRefresh = viewModel::load,
    )
}

@Composable
fun JournalPhotoLoadScreen(
    state: JournalPhotoLoadUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
) {
    Scaffold(
        topBar = {
            WandrTopBar(
                title = "Photo journal load",
                onBack = onBack,
                actions = {
                    IconButton(onClick = onRefresh, enabled = !state.isLoading) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        val report = state.report
        when {
            report == null && state.isLoading -> Centered(padding) { CircularProgressIndicator() }
            report == null -> Centered(padding) {
                Text("We couldn't load the report", style = MaterialTheme.typography.titleMedium)
                Text(
                    "It is calculated on the server, so it needs an internet connection.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WandrTheme.colors.textSecondary,
                )
                SecondaryButton(text = "Try again", onClick = onRefresh, leadingIcon = Icons.Rounded.Refresh)
            }
            report.loads == 0 -> Centered(padding) {
                Text("No measurements yet", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Open the Photo journal a few times and the results show up here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WandrTheme.colors.textSecondary,
                )
            }
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = WandrTheme.spacing.screen, vertical = WandrTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.md),
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                item { StatusBadge(text = "Internal · team analytics (BQ16, Type 1)", style = BadgeStyle.Neutral) }
                item { AnswerCard(report) }
                if (report.thumbnails.isNotEmpty()) item { SourcesCard("Thumbnails (grid)", report.thumbnails) }
                if (report.fullSize.isNotEmpty()) item { SourcesCard("Full size (detail)", report.fullSize) }
                if (report.days.isNotEmpty()) item { DaysCard(report.days) }
            }
        }
    }
}

@Composable
private fun AnswerCard(report: JournalPhotoLoadReport) {
    val cache = report.cachePct ?: 0.0
    WandrCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm)) {
            SectionLabel("Thumbnails from the cache")
            Text("${pct(cache)}%", style = MaterialTheme.typography.titleLarge)
            WandrProgressBar(progress = (cache / 100).toFloat())
            Text(
                "Average: ${report.avgMs ?: 0} ms per thumbnail over ${report.thumbnailLoads} loads in the last 30 days",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun SourcesCard(title: String, sources: List<JournalPhotoSource>) {
    WandrCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm)) {
            SectionLabel(title)
            sources.forEach { SourceRow(it) }
        }
    }
}

@Composable
private fun SourceRow(source: JournalPhotoSource) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(sourceName(source.source), style = MaterialTheme.typography.titleSmall)
            Text(
                "${source.loads} loads · avg ${source.avgMs ?: 0} ms · p95 ${source.p95Ms ?: 0} ms",
                style = MaterialTheme.typography.bodySmall,
                color = WandrTheme.colors.textSecondary,
            )
        }
        Text("${pct(source.sharePct)}%", style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun DaysCard(days: List<JournalPhotoLoadDay>) {
    val format = remember { DateTimeFormatter.ofPattern("MMM d", Locale.US) }
    WandrCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm)) {
            SectionLabel("By day (thumbnails)")
            days.forEach { day ->
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(day.day.format(format), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${day.loads} loads · ${day.avgMs ?: 0} ms · ${pct(day.cachePct)}% cache",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WandrTheme.colors.textSecondary,
                    )
                }
            }
        }
    }
}

private fun sourceName(source: String) = when (source) {
    "memory" -> "Memory cache"
    "disk" -> "Disk cache"
    "network" -> "Network"
    else -> source.replaceFirstChar { it.uppercase() }
}

private fun pct(value: Double) = String.format(Locale.US, "%.1f", value)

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
private fun JournalPhotoLoadScreenPreview() {
    WandrTheme {
        JournalPhotoLoadScreen(
            state = JournalPhotoLoadUiState(
                isLoading = false,
                report = JournalPhotoLoadReport(
                    sources = listOf(
                        JournalPhotoSource("disk", "thumbnail", 41, 20, 45, 52.6),
                        JournalPhotoSource("memory", "thumbnail", 21, 0, 0, 26.9),
                        JournalPhotoSource("network", "thumbnail", 16, 1857, 4977, 20.5),
                    ),
                    days = listOf(JournalPhotoLoadDay(LocalDate.of(2026, 11, 28), 78, 393, 79.5)),
                ),
            ),
            snackbarHostState = SnackbarHostState(),
            onBack = {},
            onRefresh = {},
        )
    }
}

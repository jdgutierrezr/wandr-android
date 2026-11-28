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
import androidx.compose.material3.HorizontalDivider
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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kotlin.wandr.domain.model.ActivityInsights
import com.kotlin.wandr.domain.model.CommonValue
import com.kotlin.wandr.domain.model.GroupSummary
import com.kotlin.wandr.ui.components.BadgeStyle
import com.kotlin.wandr.ui.components.OfflineNotice
import com.kotlin.wandr.ui.components.SecondaryButton
import com.kotlin.wandr.ui.components.SectionLabel
import com.kotlin.wandr.ui.components.StatusBadge
import com.kotlin.wandr.ui.components.WandrCard
import com.kotlin.wandr.ui.components.WandrTopBar
import com.kotlin.wandr.ui.theme.WandrTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val REPORT_DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM HH:mm", Locale.US)

@Composable
fun ActivityInsightsRoute(
    onBack: () -> Unit,
    viewModel: ActivityInsightsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    ActivityInsightsScreen(state = state, onBack = onBack, onRefresh = viewModel::load)
}

@Composable
fun ActivityInsightsScreen(
    state: ActivityInsightsUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
) {
    Scaffold(
        topBar = {
            WandrTopBar(
                title = "Activity insights",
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
        val report = state.report
        when {
            report == null && state.isLoading -> CenteredColumn(padding) { CircularProgressIndicator() }
            report == null -> CenteredColumn(padding) {
                Text("We couldn't load the report", style = MaterialTheme.typography.titleMedium)
                Text(
                    "${state.errorMessage.orEmpty()}. It will load when you're online.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WandrTheme.colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
                SecondaryButton(text = "Try again", onClick = onRefresh, leadingIcon = Icons.Rounded.Refresh)
            }
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = WandrTheme.spacing.screen, vertical = WandrTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.md),
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                if (state.isShowingSaved) {
                    item { OfflineNotice("Offline · calculated on ${formatDate(report.calculatedAtMillis)}") }
                }
                item { StatusBadge(text = "Internal · team analytics (BQ9, Type 3)", style = BadgeStyle.Neutral) }
                item { UsersCard(report) }
                item { ComparisonCard(report.inactive, report.active) }
            }
        }
    }
}

@Composable
private fun UsersCard(report: ActivityInsights) {
    val total = report.inactive.users + report.active.users
    WandrCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm)) {
            SectionLabel("Inactive for 14 days or more")
            Text("${report.inactive.users} of $total users", style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun ComparisonCard(inactive: GroupSummary, active: GroupSummary) {
    WandrCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.md)) {
            ComparisonRow("", "Inactive", "Active")
            HorizontalDivider(color = WandrTheme.colors.border)
            ComparisonRow("Age range", inactive.ageRange.label(), active.ageRange.label())
            ComparisonRow("Occupation", inactive.occupation.label(), active.occupation.label())
            ComparisonRow(
                "Notifications off",
                "${inactive.notificationsOffPercent}%",
                "${active.notificationsOffPercent}%",
            )
            ComparisonRow("Channel", inactive.notificationChannel.label(), active.notificationChannel.label())
            ComparisonRow("Top category", inactive.topCategory.label(), active.topCategory.label())
            ComparisonRow(
                "Completed quests (avg)",
                formatAverage(inactive.averageCompleted),
                formatAverage(active.averageCompleted),
            )
            ComparisonRow(
                "Abandoned quests (avg)",
                formatAverage(inactive.averageAbandoned),
                formatAverage(active.averageAbandoned),
            )
        }
    }
}

@Composable
private fun ComparisonRow(label: String, inactive: String, active: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm), modifier = Modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = WandrTheme.colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        Text(inactive, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
        Text(active, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
    }
}

/** "in_app" with 40 → "In app (40%)". */
private fun CommonValue?.label(): String =
    if (this == null) "—" else "${value.replace('_', ' ').replaceFirstChar { it.uppercase() }} ($percent%)"

private fun formatAverage(value: Double): String = String.format(Locale.US, "%.1f", value)

private fun formatDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(REPORT_DATE_FORMAT)

@Composable
private fun CenteredColumn(padding: PaddingValues, content: @Composable () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxSize().padding(padding).padding(WandrTheme.spacing.screen),
    ) { content() }
}

@Preview(showBackground = true)
@Composable
private fun ActivityInsightsScreenPreview() {
    val group = GroupSummary(8, CommonValue("18-24", 50), CommonValue("student", 40), 62,
        CommonValue("in_app", 38), CommonValue("park", 45), 1.4, 0.8)
    WandrTheme {
        ActivityInsightsScreen(
            state = ActivityInsightsUiState(isLoading = false, report = ActivityInsights(group, group, 0)),
            onBack = {},
            onRefresh = {},
        )
    }
}

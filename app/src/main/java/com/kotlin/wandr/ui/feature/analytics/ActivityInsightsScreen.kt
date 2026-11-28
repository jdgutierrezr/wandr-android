package com.kotlin.wandr.ui.feature.analytics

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.WorkOutline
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kotlin.wandr.domain.model.ActivityInsights
import com.kotlin.wandr.domain.model.CommonValue
import com.kotlin.wandr.domain.model.GroupSummary
import com.kotlin.wandr.ui.components.OfflineNotice
import com.kotlin.wandr.ui.components.SecondaryButton
import com.kotlin.wandr.ui.components.SectionLabel
import com.kotlin.wandr.ui.components.WandrCard
import com.kotlin.wandr.ui.components.WandrTopBar
import com.kotlin.wandr.ui.theme.WandrTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val REPORT_DATE_FORMAT = DateTimeFormatter.ofPattern("d MMM yyyy 'at' h:mm a", Locale.US)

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
                title = "Inactive users",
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
                verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.lg),
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                if (state.isShowingSaved) {
                    item { OfflineNotice("Could not update the analysis. Showing the saved one.") }
                }
                item { InactiveCountCard(report) }
                item { InCommonCard(report.inactive) }
                item { ComparisonCard(report.inactive, report.active) }
                item {
                    Text(
                        "Updated ${formatDate(report.calculatedAtMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = WandrTheme.colors.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun InactiveCountCard(report: ActivityInsights) {
    val inactive = report.inactive.users
    val total = inactive + report.active.users
    InsightsCard {
        SectionLabel("Not opened in 2 weeks")
        Row(horizontalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm)) {
            Text(
                "$inactive",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                "of $total users",
                style = MaterialTheme.typography.titleMedium,
                color = WandrTheme.colors.textSecondary,
                modifier = Modifier.alignByBaseline(),
            )
        }
        val fraction = if (total == 0) 0f else inactive.toFloat() / total
        Box(Modifier.fillMaxWidth().height(6.dp).background(WandrTheme.colors.border, CircleShape)) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(MaterialTheme.colorScheme.primary, CircleShape))
        }
    }
}

@Composable
private fun InCommonCard(inactive: GroupSummary) {
    InsightsCard {
        SectionLabel("What they have in common")
        TraitRow(Icons.Outlined.Group, "Age range", inactive.ageRange.label())
        TraitRow(Icons.Outlined.WorkOutline, "Occupation", inactive.occupation.label())
        TraitRow(Icons.Outlined.GridView, "Favorite category", inactive.topCategory.label())
    }
}

@Composable
private fun TraitRow(icon: ImageVector, label: String, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WandrTheme.spacing.md),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ComparisonCard(inactive: GroupSummary, active: GroupSummary) {
    InsightsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Inactive vs active", modifier = Modifier.weight(1f))
            ColumnTitle("Inactive", MaterialTheme.colorScheme.primary)
            ColumnTitle("Active", WandrTheme.colors.textSecondary)
        }
        ComparisonRow(
            "Notifications off",
            "${inactive.notificationsOffPercent}%",
            "${active.notificationsOffPercent}%",
        )
        ComparisonRow(
            "Never finished a quest",
            "${inactive.neverFinishedPercent}%",
            "${active.neverFinishedPercent}%",
        )
        ComparisonRow(
            "Abandon more than finish",
            "${inactive.abandonMorePercent}%",
            "${active.abandonMorePercent}%",
        )
        ComparisonRow(
            "Avg. quests completed",
            formatAverage(inactive.averageCompleted),
            formatAverage(active.averageCompleted),
        )
    }
}

/** Width of the Inactive and Active columns, so the titles and numbers line up. */
private val ValueColumnWidth = 72.dp

@Composable
private fun ColumnTitle(text: String, color: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        textAlign = TextAlign.End,
        modifier = Modifier.width(ValueColumnWidth),
    )
}

@Composable
private fun ComparisonRow(label: String, inactive: String, active: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(
            inactive,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.End,
            modifier = Modifier.width(ValueColumnWidth),
        )
        Text(
            active,
            style = MaterialTheme.typography.titleMedium,
            color = WandrTheme.colors.textSecondary,
            textAlign = TextAlign.End,
            modifier = Modifier.width(ValueColumnWidth),
        )
    }
}

@Composable
private fun InsightsCard(content: @Composable () -> Unit) {
    WandrCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.md)) { content() }
    }
}

/** "student" → "Student". */
private fun CommonValue?.label(): String =
    this?.value?.replaceFirstChar { it.uppercase() } ?: "—"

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
    val inactive = GroupSummary(12, CommonValue("45+", 42), CommonValue("employee", 40), 25,
        CommonValue("culture", 45), 50, 8, 2.2)
    val active = inactive.copy(users = 5, notificationsOffPercent = 0, neverFinishedPercent = 20,
        abandonMorePercent = 0, averageCompleted = 4.0)
    WandrTheme {
        ActivityInsightsScreen(
            state = ActivityInsightsUiState(isLoading = false, report = ActivityInsights(inactive, active, 0)),
            onBack = {},
            onRefresh = {},
        )
    }
}

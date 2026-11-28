package com.kotlin.wandr.ui.feature.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.decode.DataSource
import coil3.request.ImageRequest
import com.kotlin.wandr.core.image.PhotoJournalImages
import com.kotlin.wandr.data.repository.PhotoLink
import com.kotlin.wandr.domain.model.CategoryStat
import com.kotlin.wandr.domain.model.JournalPhoto
import com.kotlin.wandr.domain.model.PhotoJournal
import com.kotlin.wandr.ui.components.BadgeStyle
import com.kotlin.wandr.ui.components.SecondaryButton
import com.kotlin.wandr.ui.components.SectionLabel
import com.kotlin.wandr.ui.components.StatusBadge
import com.kotlin.wandr.ui.components.WandrCard
import com.kotlin.wandr.ui.components.WandrChip
import com.kotlin.wandr.ui.components.WandrProgressBar
import com.kotlin.wandr.ui.components.WandrTopBar
import com.kotlin.wandr.ui.theme.WandrTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.TimeMark
import kotlin.time.TimeSource

@Composable
fun PhotoJournalRoute(
    onBack: () -> Unit,
    viewModel: PhotoJournalViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.onErrorShown()
        }
    }

    PhotoJournalScreen(
        state = state,
        imageLoader = viewModel.images.loader,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onRefresh = viewModel::refresh,
        onSelectCategory = viewModel::selectCategory,
        onOpenPhoto = viewModel::openPhoto,
        onPhotoLoaded = viewModel::onPhotoLoaded,
    )

    state.openPhoto?.let { photo ->
        PhotoDetailSheet(
            photo = photo,
            link = state.links[photo.path],
            imageLoader = viewModel.images.loader,
            onPhotoLoaded = viewModel::onPhotoLoaded,
            onDismiss = viewModel::closePhoto,
        )
    }
}

@Composable
fun PhotoJournalScreen(
    state: PhotoJournalUiState,
    imageLoader: ImageLoader,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSelectCategory: (String?) -> Unit,
    onOpenPhoto: (JournalPhoto) -> Unit,
    onPhotoLoaded: (Long, String, Boolean, String) -> Unit,
) {
    Scaffold(
        topBar = {
            WandrTopBar(
                title = "Photo journal",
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
        val journal = state.journal
        when {
            journal == null && state.isLoading -> Centered(Modifier.padding(padding)) {
                CircularProgressIndicator()
                if (state.isSlow) SlowNotice()
            }
            journal == null -> Centered(Modifier.padding(padding)) {
                Text(
                    if (state.isOffline) "You're offline" else "We couldn't load your journal",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "Your photo journal will load when you're back online.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WandrTheme.colors.textSecondary,
                )
                if (!state.isOffline) SecondaryButton(text = "Try again", onClick = onRefresh, leadingIcon = Icons.Rounded.Refresh)
            }
            journal.completedQuests == 0 -> Centered(Modifier.padding(padding)) {
                Text("No completed quests yet", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Finish a quest with a photo and it shows up here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WandrTheme.colors.textSecondary,
                )
            }
            else -> JournalGrid(
                state = state,
                journal = journal,
                imageLoader = imageLoader,
                onSelectCategory = onSelectCategory,
                onOpenPhoto = onOpenPhoto,
                onPhotoLoaded = onPhotoLoaded,
                modifier = Modifier.fillMaxSize().padding(padding),
            )
        }
    }
}

@Composable
private fun JournalGrid(
    state: PhotoJournalUiState,
    journal: PhotoJournal,
    imageLoader: ImageLoader,
    onSelectCategory: (String?) -> Unit,
    onOpenPhoto: (JournalPhoto) -> Unit,
    onPhotoLoaded: (Long, String, Boolean, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = WandrTheme.spacing
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(horizontal = spacing.screen, vertical = spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
        modifier = modifier,
    ) {
        if (state.isOffline) {
            fullRow {
                StatusBadge(
                    text = "You're offline. Showing your journal saved on ${journal.savedAtMillis.asDateTime()}",
                    style = BadgeStyle.Neutral,
                    icon = Icons.Rounded.CloudOff,
                )
            }
        }
        if (state.isSlow) fullRow { SlowNotice() }
        fullRow { SummaryCard(journal) }
        fullRow { CategoriesCard(journal) }
        fullRow { SectionLabel("Your proofs", modifier = Modifier.padding(top = spacing.sm)) }
        fullRow { CategoryChips(journal, state.selectedCategory, onSelectCategory) }

        items(state.visiblePhotos, key = { it.path }) { photo ->
            PhotoCell(
                photo = photo,
                link = state.links[photo.path],
                isOffline = state.isOffline,
                imageLoader = imageLoader,
                onClick = { onOpenPhoto(photo) },
                onPhotoLoaded = onPhotoLoaded,
            )
        }

        fullRow {
            Text(
                "Updated ${journal.savedAtMillis.asDateTime()}",
                style = MaterialTheme.typography.bodySmall,
                color = WandrTheme.colors.textSecondary,
                modifier = Modifier.fillMaxWidth().padding(top = spacing.md),
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.fullRow(content: @Composable () -> Unit) {
    item(span = { GridItemSpan(maxLineSpan) }) { content() }
}

@Composable
private fun SummaryCard(journal: PhotoJournal) {
    WandrCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm)) {
            SectionLabel("Quests with photo proof")
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${journal.documentedQuests}", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                Text(
                    " of ${journal.completedQuests} completed",
                    style = MaterialTheme.typography.titleMedium,
                    color = WandrTheme.colors.textSecondary,
                    modifier = Modifier.weight(1f).padding(bottom = 4.dp),
                )
                Text("${journal.percent}%", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            }
            WandrProgressBar(progress = journal.percent / 100f)
            Text(
                "${journal.documentedQuests} of your ${journal.completedQuests} completed " +
                    "${if (journal.completedQuests == 1) "quest" else "quests"} have photo proof.",
                style = MaterialTheme.typography.bodySmall,
                color = WandrTheme.colors.textSecondary,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(WandrTheme.spacing.xs)) {
                Icon(Icons.Rounded.Collections, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    "${journal.photos.size} ${if (journal.photos.size == 1) "photo" else "photos"} saved",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun CategoriesCard(journal: PhotoJournal) {
    WandrCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Most documented categories", modifier = Modifier.weight(1f))
                journal.topCategory?.let { top ->
                    Icon(Icons.Rounded.WorkspacePremium, contentDescription = "Top category", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Text(" ${top.name}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                }
            }
            journal.categories.forEach { CategoryRow(it) }
        }
    }
}

@Composable
private fun CategoryRow(stat: CategoryStat) {
    Column(verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.xs)) {
        Row {
            Text(stat.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text("${stat.documented} of ${stat.completed}", style = MaterialTheme.typography.bodySmall, color = WandrTheme.colors.textSecondary)
        }
        WandrProgressBar(progress = if (stat.completed == 0) 0f else stat.documented.toFloat() / stat.completed)
    }
}

@Composable
private fun CategoryChips(journal: PhotoJournal, selected: String?, onSelect: (String?) -> Unit) {
    val counts = journal.photos.groupingBy { it.category }.eachCount()
    Row(
        horizontalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm),
        modifier = Modifier.horizontalScroll(rememberScrollState()),
    ) {
        WandrChip(label = "All", selected = selected == null, onClick = { onSelect(null) })
        counts.entries.sortedByDescending { it.value }.forEach { (category, count) ->
            WandrChip(label = "$category · $count", selected = selected == category, onClick = { onSelect(category) })
        }
    }
}

@Composable
private fun PhotoCell(
    photo: JournalPhoto,
    link: PhotoLink?,
    isOffline: Boolean,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
    onPhotoLoaded: (Long, String, Boolean, String) -> Unit,
) {
    val url = link?.url
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .aspectRatio(1f)
            .clip(MaterialTheme.shapes.medium)
            .background(WandrTheme.colors.successContainer)
            .clickable(onClick = onClick),
    ) {
        when {
            url != null -> {
                var failed by remember(url) { mutableStateOf(false) }
                var loading by remember(url) { mutableStateOf(true) }
                AsyncImage(
                    model = rememberMeasuredRequest(photo.path, url, PhotoJournalImages.THUMBNAIL_PX, "thumbnail", onPhotoLoaded),
                    imageLoader = imageLoader,
                    contentDescription = photo.questTitle,
                    contentScale = ContentScale.Crop,
                    onLoading = { loading = true },
                    onSuccess = { loading = false },
                    onError = { failed = true; loading = false },
                    modifier = Modifier.fillMaxSize(),
                )
                if (failed) {
                    Icon(Icons.Rounded.BrokenImage, contentDescription = "Photo not available", tint = WandrTheme.colors.textSecondary)
                } else if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            }
            link == null -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            // not on the phone and no internet
            isOffline -> Icon(Icons.Rounded.CloudOff, contentDescription = "Available when you're online", tint = WandrTheme.colors.textSecondary)
            else -> Icon(Icons.Rounded.BrokenImage, contentDescription = "Photo not available", tint = WandrTheme.colors.textSecondary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotoDetailSheet(
    photo: JournalPhoto,
    link: PhotoLink?,
    imageLoader: ImageLoader,
    onPhotoLoaded: (Long, String, Boolean, String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm),
            modifier = Modifier.fillMaxWidth().padding(bottom = WandrTheme.spacing.lg),
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = WandrTheme.spacing.screen)) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Done") }
            }
            val url = link?.url
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f).background(WandrTheme.colors.successContainer),
            ) {
                if (url != null) {
                    // the big version is only asked for here
                    AsyncImage(
                        model = rememberMeasuredRequest(photo.path, url, PhotoJournalImages.FULL_PX, "full", onPhotoLoaded),
                        imageLoader = imageLoader,
                        contentDescription = photo.questTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(Icons.Rounded.CloudOff, contentDescription = "Available when you're online", tint = WandrTheme.colors.textSecondary)
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.xs),
                modifier = Modifier.padding(horizontal = WandrTheme.spacing.screen),
            ) {
                Text(photo.questTitle, style = MaterialTheme.typography.titleLarge)
                photo.placeName?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = WandrTheme.colors.textSecondary) }
                Text(photo.category, style = MaterialTheme.typography.bodyMedium, color = WandrTheme.colors.textSecondary)
                Text(photo.takenAtMillis.asLongDate(), style = MaterialTheme.typography.bodyMedium, color = WandrTheme.colors.textSecondary)
            }
        }
    }
}

/**
 * Same request every time for the same photo and size. The cache key is the storage path,
 * not the signed URL: the URL changes on every sign, so it would never hit the cache.
 */
@Composable
private fun rememberMeasuredRequest(
    path: String,
    url: String,
    sizePx: Int,
    sizeLabel: String,
    onPhotoLoaded: (Long, String, Boolean, String) -> Unit,
): ImageRequest {
    val context = LocalContext.current
    val report by rememberUpdatedState(onPhotoLoaded)
    return remember(path, url, sizePx) {
        var start: TimeMark? = null
        fun elapsed() = start?.elapsedNow()?.inWholeMilliseconds ?: 0L
        ImageRequest.Builder(context)
            .data(url)
            .memoryCacheKey("$path@$sizePx")
            .diskCacheKey(path)
            .size(sizePx)
            .listener(
                onStart = { start = TimeSource.Monotonic.markNow() },
                onSuccess = { _, result -> report(elapsed(), result.dataSource.label(), true, sizeLabel) },
                onError = { _, _ -> report(elapsed(), "error", false, sizeLabel) },
            )
            .build()
    }
}

private fun DataSource.label() = when (this) {
    DataSource.MEMORY_CACHE, DataSource.MEMORY -> "memory"
    DataSource.DISK -> "disk"
    DataSource.NETWORK -> "network"
}

@Composable
private fun SlowNotice() {
    StatusBadge(text = "Slow connection. Showing what's saved while it loads...", style = BadgeStyle.Neutral)
}

@Composable
private fun Centered(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxSize().padding(WandrTheme.spacing.screen),
    ) { content() }
}

private val DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy 'at' h:mm a", Locale.US)
private val LONG_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.US)

private fun Long.asDateTime(): String = DATE_TIME.format(Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()))

private fun Long.asLongDate(): String = LONG_DATE.format(Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()))

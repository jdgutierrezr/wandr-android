package com.kotlin.wandr.ui.feature.quest

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import com.kotlin.wandr.core.storage.CameraPhoto
import java.io.File
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kotlin.wandr.domain.model.ActiveQuest
import com.kotlin.wandr.domain.model.LiveDistance
import com.kotlin.wandr.domain.model.ObjectiveResult
import com.kotlin.wandr.domain.model.Place
import com.kotlin.wandr.domain.model.QuestObjective
import com.kotlin.wandr.domain.model.StepRisk
import com.kotlin.wandr.ui.components.LinkButton
import com.kotlin.wandr.ui.components.OfflineNotice
import com.kotlin.wandr.ui.components.BadgeStyle
import com.kotlin.wandr.ui.components.DangerButton
import com.kotlin.wandr.ui.components.IconCircle
import com.kotlin.wandr.ui.components.MetaText
import com.kotlin.wandr.ui.components.ObjectiveItem
import com.kotlin.wandr.ui.components.ObjectiveState
import com.kotlin.wandr.ui.components.PrimaryButton
import com.kotlin.wandr.ui.components.SectionLabel
import com.kotlin.wandr.ui.components.StatusBadge
import com.kotlin.wandr.ui.components.WandrCard
import com.kotlin.wandr.ui.components.WandrProgressBar
import com.kotlin.wandr.ui.components.WandrTopBar
import com.kotlin.wandr.ui.components.XpBadge
import com.kotlin.wandr.ui.theme.WandrTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * Active Quest / Navigation (View 09): progress, destination, steps, "Navigate" and "Give up".
 *
 * - Progress comes from Room (`activeQuests`), so it is kept offline and after closing the app.
 * - The destination comes from the cached quest detail ([QuestDetailViewModel], same `questId`).
 * - "Navigate" reports NAVIGATION_STARTED (BQ8) and opens the maps app (external service).
 * - Photo steps use the camera.
 */
@Composable
fun ActiveQuestRoute(
    questId: String,
    onBack: () -> Unit,
    viewModel: ActiveQuestViewModel = hiltViewModel(),
    detailViewModel: QuestDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val detailState by detailViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var askToAbandon by remember { mutableStateOf(false) }
    var askToDelete by remember { mutableStateOf(false) }
    var abandonRequested by rememberSaveable { mutableStateOf(false) }
    // Step waiting for its photo while the camera is open
    var photoObjectiveId by rememberSaveable { mutableStateOf<String?>(null) }
    var photoPath by rememberSaveable { mutableStateOf<String?>(null) }

    // full size photo, written by the camera app into a temporary file
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val objectiveId = photoObjectiveId
        val path = photoPath
        photoObjectiveId = null
        photoPath = null
        if (objectiveId != null && path != null) {
            if (saved) viewModel.completeObjectiveWithPhotoFile(questId, objectiveId, path)
            else File(path).delete()
        }
    }

    // photo picker: no storage permission needed, the user only shares the photo they pick
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val objectiveId = photoObjectiveId
        photoObjectiveId = null
        if (uri != null && objectiveId != null) {
            scope.launch {
                val file = withContext(Dispatchers.IO) { CameraPhoto.copyFrom(context, uri) }
                if (file != null) viewModel.completeObjectiveWithPhotoFile(questId, objectiveId, file.path)
            }
        }
    }
    // step that asked "camera or gallery?"
    var photoSourceFor by remember { mutableStateOf<String?>(null) }

    val quest = state.quests.firstOrNull { it.questId == questId }

    var hasLocationPermission by remember { mutableStateOf(context.hasLocationPermission()) }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        hasLocationPermission = granted.values.any { it }
    }
    LaunchedEffect(Unit) {
        if (!hasLocationPermission) askLocation.launch(LOCATION_PERMISSIONS)
    }
    val destination = detailState.detail?.place?.location
    // Only while the screen is visible: the GPS stops when the user leaves or the app goes to the background
    LifecycleResumeEffect(destination, hasLocationPermission) {
        if (destination != null && hasLocationPermission) viewModel.trackDistanceTo(destination)
        onPauseOrDispose { viewModel.stopTrackingDistance() }
    }

    // After giving up, the quest leaves the active list: go back
    LaunchedEffect(abandonRequested, quest, state.abandoningQuestId) {
        if (abandonRequested && quest == null && state.abandoningQuestId == null) onBack()
    }
    LaunchedEffect(state.notice) {
        state.notice?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.onNoticeShown()
        }
    }
    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let {
            abandonRequested = false
            snackbarHostState.showSnackbar(it)
            viewModel.onErrorShown()
        }
    }

    ActiveQuestScreen(
        quest = quest,
        place = detailState.detail?.place,
        isLoading = state.isLoading,
        isShowingSavedData = state.isShowingSavedData,
        submittingObjectiveId = state.submittingObjectiveId,
        isAbandoning = state.abandoningQuestId == questId,
        lastResult = state.lastResult,
        riskyStep = state.riskiestStepFor(questId),
        liveDistance = state.liveDistance,
        locationStatus = state.locationStatus,
        hasLocationPermission = hasLocationPermission,
        onAllowLocation = { askLocation.launch(LOCATION_PERMISSIONS) },
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onCheckObjective = { objective ->
            if (objective.requiresPhoto) {
                photoSourceFor = objective.id
            } else {
                viewModel.completeObjective(questId, objective.id)
            }
        },
        onNavigate = { place ->
            if (!context.openDirections(place)) {
                scope.launch { snackbarHostState.showSnackbar("No maps app found on this phone") }
            }
        },
        onAbandon = { askToAbandon = true },
        onDelete = { askToDelete = true },
        onResultShown = {
            val finished = state.lastResult?.questCompleted == true
            viewModel.onResultShown()
            if (finished) onBack()
        },
        pendingObjectiveIds = state.pendingObjectiveIds,
        hasUnsavedPhoto = state.unsavedPhoto != null,
        onSavePhotoToGallery = viewModel::savePhotoToGallery,
        onDismissUnsavedPhoto = viewModel::dismissUnsavedPhoto,
    )

    photoSourceFor?.let { objectiveId ->
        AlertDialog(
            onDismissRequest = { photoSourceFor = null },
            title = { Text("Add your photo proof") },
            text = { Text("Take a new photo or choose one from your gallery.") },
            confirmButton = {
                TextButton(onClick = {
                    photoSourceFor = null
                    val file = CameraPhoto.newFile(context)
                    photoObjectiveId = objectiveId
                    photoPath = file.path
                    takePhoto.launch(CameraPhoto.uriFor(context, file))
                }) { Text("Take photo") }
            },
            dismissButton = {
                TextButton(onClick = {
                    photoSourceFor = null
                    photoObjectiveId = objectiveId
                    pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text("Choose from gallery") }
            },
        )
    }

    if (askToAbandon) {
        AlertDialog(
            onDismissRequest = { askToAbandon = false },
            title = { Text("Give up this quest?") },
            text = { Text("It will no longer be in progress. You can start it again later from its details.") },
            confirmButton = {
                TextButton(onClick = {
                    askToAbandon = false
                    abandonRequested = true
                    viewModel.abandonQuest(questId)
                }) { Text("Give up", color = WandrTheme.colors.danger) }
            },
            dismissButton = { TextButton(onClick = { askToAbandon = false }) { Text("Keep going") } },
        )
    }

    if (askToDelete) {
        AlertDialog(
            onDismissRequest = { askToDelete = false },
            title = { Text("Delete this quest?") },
            text = { Text("Your progress and photos for this quest are erased and it goes back to not started. It does not count as given up.") },
            confirmButton = {
                TextButton(onClick = {
                    askToDelete = false
                    abandonRequested = true
                    viewModel.deleteQuest(questId)
                }) { Text("Delete", color = WandrTheme.colors.danger) }
            },
            dismissButton = { TextButton(onClick = { askToDelete = false }) { Text("Keep going") } },
        )
    }
}

@Composable
fun ActiveQuestScreen(
    quest: ActiveQuest?,
    place: Place?,
    isLoading: Boolean,
    isShowingSavedData: Boolean,
    submittingObjectiveId: String?,
    isAbandoning: Boolean,
    lastResult: ObjectiveResult?,
    /** Smart feature: the step where most people give up this quest (BQ8 data). */
    riskyStep: StepRisk?,
    /** Context-aware: distance from the GPS to the place. Null = unknown (no permission / no fix). */
    liveDistance: LiveDistance?,
    locationStatus: LocationStatus,
    hasLocationPermission: Boolean,
    onAllowLocation: () -> Unit,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onCheckObjective: (QuestObjective) -> Unit,
    onNavigate: (Place) -> Unit,
    onAbandon: () -> Unit,
    onResultShown: () -> Unit,
    onDelete: () -> Unit = {},
    pendingObjectiveIds: Set<String> = emptySet(),
    hasUnsavedPhoto: Boolean = false,
    onSavePhotoToGallery: () -> Unit = {},
    onDismissUnsavedPhoto: () -> Unit = {},
) {
    Scaffold(
        topBar = { WandrTopBar(title = "Active Quest", onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (quest == null) {
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                if (isLoading || lastResult != null) CircularProgressIndicator()
                else Text("This quest is not in progress", style = MaterialTheme.typography.titleMedium)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = WandrTheme.spacing.screen, vertical = WandrTheme.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.md),
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                if (isShowingSavedData) {
                    item { OfflineNotice("Offline · your progress is saved on the phone") }
                }
                if (quest.objectives.any { it.id in pendingObjectiveIds }) {
                    item { StatusBadge(text = "Pending sync · it will be sent when you're online", style = BadgeStyle.Neutral) }
                }
                item { ProgressHeader(quest) }
                if (liveDistance?.hasArrived == true) {
                    item { ArrivedBanner(nextStep = quest.nextObjective?.title) }
                }
                item {
                    DestinationCard(
                        place = place,
                        liveDistance = liveDistance,
                        locationStatus = locationStatus,
                        hasLocationPermission = hasLocationPermission,
                        onAllowLocation = onAllowLocation,
                        onNavigate = onNavigate,
                    )
                }
                item { SectionLabel("Objectives", trailing = "${quest.completedCount} of ${quest.totalCount}") }
                items(quest.objectives, key = { it.id }) { objective ->
                    val isDone = objective.id in quest.completedObjectiveIds
                    val isNext = objective.id == quest.nextObjective?.id
                    // A lazy item stacks its children like a Box, so the hint and the step go in a Column
                    Column {
                        // Smart feature: warn before the step where most people give up, until it is done
                        if (!isDone && riskyStep != null && riskyStep.stepOrderIndex == objective.orderIndex) {
                            DropoffHint(riskyStep, isNext = isNext, modifier = Modifier.padding(bottom = WandrTheme.spacing.sm))
                        }
                        ObjectiveItem(
                            title = objective.title,
                            state = when {
                                isDone -> ObjectiveState.Done
                                objective.id == submittingObjectiveId -> ObjectiveState.InProgress
                                else -> ObjectiveState.Pending
                            },
                            subtitle = when {
                                isDone && objective.id in pendingObjectiveIds -> "Done · pending sync"
                                isDone -> "Done"
                                isNext && objective.requiresPhoto -> "Tap to take the photo"
                                isNext -> "Tap when you finish this step"
                                else -> "Step ${objective.orderIndex}"
                            },
                            requiresPhoto = objective.requiresPhoto,
                            // Steps are checked in order, one at a time
                            onClick = if (isNext && submittingObjectiveId == null) ({ onCheckObjective(objective) }) else null,
                        )
                    }
                }
                item {
                    DangerButton(
                        text = if (isAbandoning) "Giving up…" else "Give up quest",
                        onClick = { if (!isAbandoning) onAbandon() },
                        leadingIcon = Icons.Outlined.Flag,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    LinkButton(
                        text = "Delete quest",
                        onClick = onDelete,
                        enabled = !isAbandoning,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (lastResult != null) ResultDialog(lastResult, onDismiss = onResultShown)

    if (hasUnsavedPhoto) {
        AlertDialog(
            onDismissRequest = onDismissUnsavedPhoto,
            title = { Text("Not enough space") },
            text = {
                Text(
                    "The phone is too full to keep this photo until you're back online. " +
                        "You can save it in your public gallery, or check the step again when you have internet.",
                )
            },
            confirmButton = { TextButton(onClick = onSavePhotoToGallery) { Text("Save to gallery") } },
            dismissButton = { TextButton(onClick = onDismissUnsavedPhoto) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ArrivedBanner(nextStep: String?) {
    WandrCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.primary,
        borderColor = MaterialTheme.colorScheme.primary,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.xs)) {
            Text("You've arrived!", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimary)
            Text(
                nextStep?.let { "Next step: $it" } ?: "Check your steps below.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

@Composable
private fun DropoffHint(risk: StepRisk, isNext: Boolean, modifier: Modifier = Modifier) {
    WandrCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = WandrTheme.colors.successContainer,
        borderColor = WandrTheme.colors.successBorder,
        contentPadding = WandrTheme.spacing.md,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.xs)) {
            MetaText(if (isNext) "Tricky step ahead" else "Tricky step later on", Icons.Rounded.Lightbulb)
            Text(risk.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun ProgressHeader(quest: ActiveQuest) {
    WandrCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm)) {
            StatusBadge(text = "In Progress")
            Text(quest.questTitle, style = MaterialTheme.typography.headlineSmall)
            WandrProgressBar(progress = if (quest.totalCount == 0) 0f else quest.completedCount.toFloat() / quest.totalCount)
            Text(
                "${quest.completedCount} of ${quest.totalCount} steps done",
                style = MaterialTheme.typography.bodySmall,
                color = WandrTheme.colors.textSecondary,
            )
        }
    }
}

@Composable
private fun DestinationCard(
    place: Place?,
    liveDistance: LiveDistance?,
    locationStatus: LocationStatus,
    hasLocationPermission: Boolean,
    onAllowLocation: () -> Unit,
    onNavigate: (Place) -> Unit,
) {
    WandrCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm)) {
            SectionLabel("Destination")
            if (place == null) {
                Text("Loading the place…", style = MaterialTheme.typography.bodyMedium, color = WandrTheme.colors.textSecondary)
            } else {
                Text(place.name, style = MaterialTheme.typography.titleMedium)
                place.address?.let { MetaText(it, Icons.Outlined.LocationOn) }
                when {
                    // Live from the GPS, updated while the user walks
                    liveDistance != null -> StatusBadge(text = liveDistance.label, icon = Icons.Rounded.MyLocation)
                    !hasLocationPermission -> TextButton(onClick = onAllowLocation) {
                        Text("Allow location to see how far you are")
                    }
                    locationStatus == LocationStatus.SEARCHING ->
                        MetaText("Finding your location…", Icons.Rounded.MyLocation)
                    locationStatus == LocationStatus.NO_FIX ->
                        MetaText("Location unavailable. Turn on location to see the distance", Icons.Rounded.MyLocation)
                    // Otherwise, the distance calculated when the quest list was loaded
                    place.distanceKm != null -> MetaText("%.1f km away".format(place.distanceKm), Icons.Rounded.Directions)
                }
                PrimaryButton(
                    text = "Navigate",
                    onClick = { onNavigate(place) },
                    leadingIcon = Icons.Rounded.Directions,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ResultDialog(result: ObjectiveResult, onDismiss: () -> Unit) {
    val trophy: (@Composable () -> Unit)? =
        if (result.questCompleted) { { IconCircle(Icons.Rounded.EmojiEvents) } } else null
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = trophy,
        title = { Text(if (result.questCompleted) "Quest completed!" else "Step done") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.sm)) {
                if (result.questCompleted) {
                    XpBadge(result.xpEarned)
                    result.currentStreak?.let { Text("Streak: $it ${if (it == 1) "day" else "days"}") }
                    if (result.newBadges.isNotEmpty()) Text("New badges: " + result.newBadges.joinToString { it.name })
                } else {
                    Text("${result.completedObjectives} of ${result.totalObjectives} steps done. Keep going!")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(if (result.questCompleted) "Done" else "OK") } },
    )
}

private fun Context.openDirections(place: Place): Boolean {
    val lat = place.location.latitude
    val lng = place.location.longitude
    val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(place.name)})")
    return try {
        startActivity(Intent(Intent.ACTION_VIEW, uri))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}

private val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

private fun Context.hasLocationPermission(): Boolean = LOCATION_PERMISSIONS.any {
    ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun ActiveQuestScreenPreview() {
    WandrTheme {
        ActiveQuestScreen(
            quest = ActiveQuest(
                completionId = "c1", questId = "q1", questTitle = "Climb Monserrate", startedAt = Instant.EPOCH,
                objectives = previewDetail.objectives, completedObjectiveIds = setOf("o1"),
            ),
            place = null,
            isLoading = false, isShowingSavedData = false, submittingObjectiveId = null, isAbandoning = false,
            lastResult = null,
            riskyStep = StepRisk(questId = "q1", stepOrderIndex = 2, abandons = 3, questAbandons = 4),
            liveDistance = LiveDistance(meters = 350.0),
            locationStatus = LocationStatus.LIVE,
            hasLocationPermission = true,
            onAllowLocation = {},
            snackbarHostState = SnackbarHostState(),
            onBack = {}, onCheckObjective = {}, onNavigate = {}, onAbandon = {}, onResultShown = {},
        )
    }
}


package com.kotlin.wandr.ui.feature.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kotlin.wandr.domain.model.AppNotification
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime

@Composable
fun NotificationsRoute(
    onBack: () -> Unit,
    viewModel: NotificationsViewModel = hiltViewModel(),
) {

    val state by viewModel.uiState.collectAsStateWithLifecycle()

    NotificationsScreen(
        state = state,
        onBack = onBack,
        onRefresh = viewModel::refresh,
        onMarkAsRead = viewModel::markAsRead,
        onMarkAllAsRead = viewModel::markAllAsRead,
        onDismissError = viewModel::dismissError,
        onSponsoredPreferenceChanged = viewModel::setSponsoredNotificationsEnabled,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    state: NotificationsUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onMarkAsRead: (String) -> Unit,
    onMarkAllAsRead: () -> Unit,
    onDismissError: () -> Unit,
    onSponsoredPreferenceChanged: (Boolean) -> Unit = {},
) {

    val snackbarHostState = remember {
        SnackbarHostState()
    }

    LaunchedEffect(state.errorMessage) {

        state.errorMessage?.let { message ->

            snackbarHostState.showSnackbar(message)

            onDismissError()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,

        snackbarHost = {
            SnackbarHost(snackbarHostState)
        },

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

                actions = {

                    TextButton(
                        onClick = onMarkAllAsRead,
                        enabled = state.hasUnread,
                    ) {
                        Text("Mark all as read")
                    }
                },

                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor =
                        MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),

            contentPadding = PaddingValues(
                horizontal = 20.dp,
                vertical = 12.dp,
            ),

            verticalArrangement =
                Arrangement.spacedBy(14.dp),
        ) {

            item {

                Text(
                    text = "Notifications",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            item {

                SponsoredNotificationPreferenceCard(
                    enabled = state.sponsoredNotificationsEnabled,
                    isUpdating = state.isUpdatingSponsoredPreference,
                    onEnabledChanged = onSponsoredPreferenceChanged,
                )
            }

            item {

                Text(
                    text = if (state.unreadCount == 1) {
                        "1 unread notification"
                    } else {
                        "${state.unreadCount} unread notifications"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (
                state.isOffline ||
                state.isSaved ||
                state.pendingReadCount > 0
            ) {

                item {

                    NotificationOfflineNotice(
                        state = state,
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

            if (
                state.notifications.isEmpty() &&
                !state.isLoading
            ) {

                item {

                    EmptyNotifications(
                        isOffline = state.isOffline,
                        onRefresh = onRefresh,
                    )
                }
            }

            items(
                items = state.notifications,
                key = { it.id },
            ) { notification ->

                NotificationCard(
                    notification = notification,
                    onClick = {
                        onMarkAsRead(notification.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun SponsoredNotificationPreferenceCard(
    enabled: Boolean?,
    isUpdating: Boolean,
    onEnabledChanged: (Boolean) -> Unit,
) {

    Card(
        modifier = Modifier.fillMaxWidth(),

        shape = RoundedCornerShape(16.dp),

        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    ) {

        Row(
            modifier = Modifier.padding(16.dp),

            horizontalArrangement =
                Arrangement.spacedBy(12.dp),

            verticalAlignment = Alignment.CenterVertically,
        ) {

            Icon(
                imageVector = Icons.Outlined.Campaign,

                contentDescription = null,

                tint = MaterialTheme.colorScheme.primary,

                modifier = Modifier.size(26.dp),
            )

            Column(
                modifier = Modifier.weight(1f),

                verticalArrangement =
                    Arrangement.spacedBy(6.dp),
            ) {

                Text(
                    text = "Sponsored notifications",

                    style = MaterialTheme.typography.titleSmall,

                    fontWeight = FontWeight.SemiBold,
                )

                Text(
                    text = "Allow this Android device to generate " +
                            "sponsored quest recommendations.",

                    style = MaterialTheme.typography.bodySmall,

                    color =
                        MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Switch(
                checked = enabled == true,

                onCheckedChange = onEnabledChanged,

                enabled = enabled != null && !isUpdating,
            )
        }
    }
}

@Composable
private fun NotificationCard(
    notification: AppNotification,
    onClick: () -> Unit,
) {

    val relativeTime = remember(notification.createdAt) {
        formatNotificationTime(notification.createdAt)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),

        shape = RoundedCornerShape(16.dp),

        colors = CardDefaults.cardColors(
            containerColor =
                MaterialTheme.colorScheme.surface,
        ),

        elevation = CardDefaults.cardElevation(
            defaultElevation = 1.dp,
        ),
    ) {

        Row(
            modifier = Modifier.padding(16.dp),

            horizontalArrangement =
                Arrangement.spacedBy(12.dp),

            verticalAlignment = Alignment.Top,
        ) {

            Surface(
                modifier = Modifier.size(44.dp),

                shape = CircleShape,

                color = MaterialTheme.colorScheme.secondary,
            ) {

                Box(
                    contentAlignment = Alignment.Center,
                ) {

                    Icon(
                        imageVector =
                            if (notification.isSponsoredQuest) {
                                Icons.Outlined.Campaign
                            } else {
                                Icons.Outlined.Notifications
                            },

                        contentDescription = null,

                        tint =
                            MaterialTheme.colorScheme.onSecondary,

                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),

                verticalArrangement =
                    Arrangement.spacedBy(6.dp),
            ) {

                Text(
                    text = notificationTitle(notification.type),

                    style = MaterialTheme.typography.titleSmall,

                    fontWeight = FontWeight.SemiBold,

                    color = MaterialTheme.colorScheme.primary,
                )

                notification.content
                    ?.takeIf { it.isNotBlank() }
                    ?.let { content ->

                        Text(
                            text = content,

                            style =
                                MaterialTheme.typography.bodyMedium,

                            color =
                                MaterialTheme.colorScheme.onSurface,
                        )
                    }

                Row(
                    modifier = Modifier.fillMaxWidth(),

                    verticalAlignment =
                        Alignment.CenterVertically,
                ) {

                    Text(
                        text = relativeTime,

                        style =
                            MaterialTheme.typography.bodySmall,

                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant,

                        modifier = Modifier.weight(1f),
                    )

                    if (notification.isUnread) {

                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    color =
                                        MaterialTheme.colorScheme.primary,

                                    shape = CircleShape,
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationOfflineNotice(
    state: NotificationsUiState,
    onRefresh: () -> Unit,
) {

    Surface(
        modifier = Modifier.fillMaxWidth(),

        shape = RoundedCornerShape(12.dp),

        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {

        Column(
            modifier = Modifier.padding(14.dp),

            verticalArrangement =
                Arrangement.spacedBy(6.dp),
        ) {

            if (state.isOffline || state.isSaved) {

                Text(
                    text = if (state.isSaved) {
                        "Showing saved notifications. " +
                                "Data may be outdated."
                    } else {
                        "No internet connection."
                    },

                    style = MaterialTheme.typography.bodySmall,
                )
            }

            if (state.pendingReadCount > 0) {

                Text(
                    text = "${state.pendingReadCount} read updates " +
                            "pending synchronization.",

                    style = MaterialTheme.typography.bodySmall,
                )
            }

            TextButton(onClick = onRefresh) {
                Text("Retry")
            }
        }
    }
}

@Composable
private fun EmptyNotifications(
    isOffline: Boolean,
    onRefresh: () -> Unit,
) {

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),

        horizontalAlignment =
            Alignment.CenterHorizontally,

        verticalArrangement =
            Arrangement.spacedBy(12.dp),
    ) {

        Icon(
            imageVector = Icons.Outlined.NotificationsNone,

            contentDescription = null,

            modifier = Modifier.size(56.dp),

            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
            text = if (isOffline) {
                "No saved notifications"
            } else {
                "You're all caught up!"
            },

            style = MaterialTheme.typography.titleMedium,

            fontWeight = FontWeight.SemiBold,
        )

        Text(
            text = if (isOffline) {
                "Connect to the internet to check for notifications."
            } else {
                "New notifications will appear here."
            },

            style = MaterialTheme.typography.bodyMedium,

            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedButton(onClick = onRefresh) {
            Text("Refresh")
        }
    }
}

private fun notificationTitle(
    type: String,
): String = when (type) {

    "sponsored_quest_opportunity" ->
        "Sponsored Quest Opportunity"

    "friend_completed_quest",
    "friend_quest_completed" ->
        "Friend Completed a Quest"

    "achievement_unlocked" ->
        "Achievement Unlocked"

    "friend_request" ->
        "Friend Request"

    else -> type
        .split("_")
        .filter { it.isNotBlank() }
        .joinToString(" ") { word ->
            word.replaceFirstChar {
                it.uppercase()
            }
        }
        .ifBlank { "Notification" }
}

private fun formatNotificationTime(
    createdAt: String,
): String {

    val instant = runCatching {
        OffsetDateTime.parse(createdAt).toInstant()
    }.getOrElse {

        runCatching {
            Instant.parse(createdAt)
        }.getOrElse {
            return createdAt
        }
    }

    val duration = Duration.between(
        instant,
        Instant.now(),
    )

    val minutes = duration.toMinutes()
    val hours = duration.toHours()
    val days = duration.toDays()

    return when {

        minutes < 1 ->
            "Just now"

        minutes < 60 ->
            "$minutes min ago"

        hours == 1L ->
            "1 hour ago"

        hours < 24 ->
            "$hours hours ago"

        days == 1L ->
            "Yesterday"

        days < 7 ->
            "$days days ago"

        days < 30 ->
            "${days / 7}w ago"

        days < 365 ->
            "${days / 30}mo ago"

        else ->
            "${days / 365}y ago"
    }
}

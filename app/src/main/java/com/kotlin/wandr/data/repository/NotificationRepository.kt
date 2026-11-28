
package com.kotlin.wandr.data.repository

import com.kotlin.wandr.core.error.safeCall
import com.kotlin.wandr.core.network.ConnectivityObserver
import com.kotlin.wandr.data.local.NotificationCache
import com.kotlin.wandr.data.local.NotificationCacheEntry
import com.kotlin.wandr.data.remote.datasource.NotificationRemoteDataSource
import com.kotlin.wandr.domain.model.AppNotification
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import com.kotlin.wandr.data.local.Bq13Preferences
import android.util.Log
import kotlin.time.TimeSource

enum class NotificationDataSource {
    NETWORK,
    MEMORY_CACHE,
    LOCAL_STORAGE,
}

data class NotificationSnapshot(
    val userId: String? = null,
    val notifications: List<AppNotification> = emptyList(),
    val source: NotificationDataSource? = null,
    val pendingReadCount: Int = 0,
) {
    val unreadCount: Int
        get() = notifications.count { it.isUnread }

    val hasUnread: Boolean
        get() = unreadCount > 0

    val isSaved: Boolean
        get() = source == NotificationDataSource.LOCAL_STORAGE
}

interface NotificationRepository {

    val snapshot: StateFlow<NotificationSnapshot>

    suspend fun fetchNotifications(
        forceRefresh: Boolean = true,
    ): Result<NotificationSnapshot>

    suspend fun markAsRead(
        notificationId: String,
    ): Result<Unit>

    suspend fun markAllAsRead(): Result<Unit>

    suspend fun clearCache(
        userId: String,
    )

    suspend fun isSponsoredNotificationsEnabled(): Result<Boolean>

    suspend fun setSponsoredNotificationsEnabled(
        enabled: Boolean,
    ): Result<Unit>
}

@Singleton
class NotificationRepositoryImpl @Inject constructor(
    private val remote: NotificationRemoteDataSource,
    private val cache: NotificationCache,
    private val connectivity: ConnectivityObserver,
    private val clock: Clock,
    private val bq13Preferences: Bq13Preferences,
) : NotificationRepository {

    private val mutex = Mutex()

    private val _snapshot =
        MutableStateFlow(NotificationSnapshot())

    override val snapshot: StateFlow<NotificationSnapshot> =
        _snapshot.asStateFlow()

    override suspend fun fetchNotifications(
        forceRefresh: Boolean,
    ): Result<NotificationSnapshot> = safeCall {

        mutex.withLock {

            val userId = remote.currentUserId()

            resetIfUserChanged(userId)

            if (!forceRefresh && connectivity.isOnline()) {

                cache.readMemory(userId)?.let { entry ->

                    if (entry.pendingReadIds.isEmpty()) {

                        return@withLock publish(
                            entry,
                            NotificationDataSource.MEMORY_CACHE,
                        )
                    }
                }
            }

            val local = cache.readLocal(userId)

            if (!connectivity.isOnline()) {

                return@withLock publish(
                    local ?: throw IllegalStateException(
                        "No saved notifications available."
                    ),
                    NotificationDataSource.LOCAL_STORAGE,
                )
            }

            var fallback = local

            try {

                if (local != null) {

                    fallback = synchronizePendingReads(local)
                }

                evaluateBq13Notification(userId)

                val notifications =
                    remote.fetchNotifications(userId)
                        .map { it.toDomain() }

                check(remote.currentUserId() == userId) {
                    "User session changed."
                }

                val pendingIds =
                    fallback?.pendingReadIds.orEmpty()

                val entry = NotificationCacheEntry(
                    userId = userId,
                    notifications = applyPendingReads(
                        notifications,
                        pendingIds,
                    ),
                    pendingReadIds = pendingIds,
                    savedAt = clock.millis(),
                )

                cache.write(entry)

                publish(
                    entry,
                    NotificationDataSource.NETWORK,
                )

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {

                check(remote.currentUserId() == userId) {
                    "User session changed."
                }

                publish(
                    fallback ?: throw e,
                    NotificationDataSource.LOCAL_STORAGE,
                )
            }
        }
    }

    override suspend fun markAsRead(
        notificationId: String,
    ): Result<Unit> = safeCall {

        mutex.withLock {

            val userId = remote.currentUserId()

            resetIfUserChanged(userId)

            val entry = cache.readLocal(userId)
                ?: throw IllegalStateException(
                    "No notifications available."
                )

            val target = entry.notifications
                .firstOrNull { it.id == notificationId }

            if (target != null && target.isUnread) {

                updateReadStatus(
                    entry = entry,
                    notificationIds = setOf(notificationId),
                )
            }


        }
    }

    override suspend fun markAllAsRead():
            Result<Unit> = safeCall {

        mutex.withLock {

            val userId = remote.currentUserId()

            resetIfUserChanged(userId)

            val entry = cache.readLocal(userId)
                ?: throw IllegalStateException(
                    "No notifications available."
                )

            val unreadIds = entry.notifications
                .filter { it.isUnread }
                .map { it.id }
                .toSet()

            if (unreadIds.isNotEmpty()) {

                updateReadStatus(
                    entry = entry,
                    notificationIds = unreadIds,
                )
            }


        }
    }

    private suspend fun updateReadStatus(
        entry: NotificationCacheEntry,
        notificationIds: Set<String>,
    ) {

        val pendingIds =
            entry.pendingReadIds + notificationIds

        val updated = entry.copy(
            notifications = applyPendingReads(
                entry.notifications,
                pendingIds,
            ),
            pendingReadIds = pendingIds,
        )

        // Persist changes before publishing them.
        cache.write(updated)

        publish(
            updated,
            _snapshot.value.source
                ?: NotificationDataSource.LOCAL_STORAGE,
        )

        if (connectivity.isOnline()) {

            val synchronized =
                synchronizePendingReads(updated)

            publish(
                synchronized,
                _snapshot.value.source
                    ?: NotificationDataSource.LOCAL_STORAGE,
            )
        }
    }



    private suspend fun synchronizePendingReads(
        entry: NotificationCacheEntry,
    ): NotificationCacheEntry {

        if (entry.pendingReadIds.isEmpty()) {
            return entry
        }

        val start = TimeSource.Monotonic.markNow()

        val initialPendingCount =
            entry.pendingReadIds.size

        var requestCount = 0
        var successfulUpdates = 0

        var current = entry

        check(remote.currentUserId() == entry.userId) {
            "User session changed."
        }

        try {

            requestCount++

            remote.markAsReadBatch(
                userId = entry.userId,
                notificationIds = entry.pendingReadIds,
            )

            check(remote.currentUserId() == entry.userId) {
                "User session changed."
            }

            val synchronized = entry.copy(
                pendingReadIds = emptySet(),
            )

            cache.write(synchronized)

            current = synchronized

            successfulUpdates = initialPendingCount

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            // Preserve pending updates for a future retry.
        }

        Log.d(
            "BQ13_PERFORMANCE",
            "strategy=AFTER " +
                    "pending=$initialPendingCount " +
                    "requests=$requestCount " +
                    "successful=$successfulUpdates " +
                    "remaining=${current.pendingReadIds.size} " +
                    "duration_ms=${start.elapsedNow().inWholeMilliseconds}"
        )

        return current
    }



    override suspend fun isSponsoredNotificationsEnabled():
            Result<Boolean> = safeCall {

        mutex.withLock {

            val userId = remote.currentUserId()

            bq13Preferences.isEnabled(userId)
        }
    }

    override suspend fun setSponsoredNotificationsEnabled(
        enabled: Boolean,
    ): Result<Unit> = safeCall {

        mutex.withLock {

            val userId = remote.currentUserId()

            bq13Preferences.setEnabled(
                userId = userId,
                enabled = enabled,
            )
        }
    }

    private suspend fun evaluateBq13Notification(
        userId: String,
    ) {

        if (!connectivity.isOnline()) {
            return
        }

        if (!bq13Preferences.canCreateNotification(userId)) {
            return
        }

        check(remote.currentUserId() == userId) {
            "User session changed."
        }

        try {

            val created =
                remote.createBq13Notification(userId)

            if (created) {

                bq13Preferences.recordNotificationCreated(
                    userId
                )
            }

        } catch (e: CancellationException) {
            throw e

        } catch (e: Exception) {

            // BQ13 generation must not prevent
            // existing notifications from loading.
        }
    }

    private fun applyPendingReads(
        notifications: List<AppNotification>,
        pendingIds: Set<String>,
    ): List<AppNotification> =
        notifications.map { notification ->

            if (notification.id in pendingIds) {

                notification.copy(
                    readStatus = true,
                )

            } else {
                notification
            }
        }

    private fun resetIfUserChanged(
        userId: String,
    ) {

        if (_snapshot.value.userId != userId) {

            _snapshot.value = NotificationSnapshot(
                userId = userId,
            )
        }
    }

    private fun publish(
        entry: NotificationCacheEntry,
        source: NotificationDataSource,
    ): NotificationSnapshot {

        check(remote.currentUserId() == entry.userId) {
            "User session changed."
        }

        val result = NotificationSnapshot(
            userId = entry.userId,
            notifications = entry.notifications,
            source = source,
            pendingReadCount = entry.pendingReadIds.size,
        )

        _snapshot.value = result

        return result
    }

    override suspend fun clearCache(
        userId: String,
    ) {

        mutex.withLock {

            cache.clear(userId)

            if (_snapshot.value.userId == userId) {

                _snapshot.value =
                    NotificationSnapshot()
            }
        }
    }
}


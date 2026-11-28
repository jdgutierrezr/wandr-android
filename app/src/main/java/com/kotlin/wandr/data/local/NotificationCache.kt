
package com.kotlin.wandr.data.local

import android.content.Context
import android.util.AtomicFile
import com.kotlin.wandr.domain.model.AppNotification
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton
import android.util.Log
import kotlin.time.TimeSource

@Serializable
data class NotificationCacheEntry(
    val userId: String,
    val notifications: List<AppNotification>,
    val pendingReadIds: Set<String> = emptySet(),
    val savedAt: Long,
) {
    val unreadCount: Int
        get() = notifications.count { it.isUnread }
}

interface NotificationCache {

    suspend fun readMemory(
        userId: String,
    ): NotificationCacheEntry?

    suspend fun readLocal(
        userId: String,
    ): NotificationCacheEntry?

    suspend fun write(
        entry: NotificationCacheEntry,
    )

    suspend fun clear(
        userId: String,
    )
}

@Singleton
class FileNotificationCache @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock,
) : NotificationCache {

    private val json = Json {
        ignoreUnknownKeys = true
    }

    private val mutex = Mutex()

    private val memoryCache =
        mutableMapOf<String, NotificationCacheEntry>()

    override suspend fun readMemory(
        userId: String,
    ): NotificationCacheEntry? = mutex.withLock {

        val entry = memoryCache[userId]
            ?: return@withLock null

        val age = clock.millis() - entry.savedAt

        if (age in 0 until CACHE_TTL) {
            entry
        } else {
            null
        }
    }



    override suspend fun readLocal(
        userId: String,
    ): NotificationCacheEntry? {

        val start = TimeSource.Monotonic.markNow()

        // 1. Try the latest locally persisted entry in memory.
        val cached = mutex.withLock {
            memoryCache[userId]
        }

        if (cached != null && cached.userId == userId) {

            Log.d(
                "BQ13_CACHE_PERFORMANCE",
                "strategy=AFTER " +
                        "source=MEMORY " +
                        "notifications=${cached.notifications.size} " +
                        "disk_reads=0 " +
                        "deserializations=0 " +
                        "duration_us=${start.elapsedNow().inWholeMicroseconds}"
            )

            return cached
        }

        // 2. Read persistent storage only on a memory cache miss.
        return withContext(Dispatchers.IO) {

            mutex.withLock {

                // Recheck after acquiring the lock.
                val existing = memoryCache[userId]

                if (existing != null && existing.userId == userId) {

                    Log.d(
                        "BQ13_CACHE_PERFORMANCE",
                        "strategy=AFTER " +
                                "source=MEMORY " +
                                "notifications=${existing.notifications.size} " +
                                "disk_reads=0 " +
                                "deserializations=0 " +
                                "duration_us=${start.elapsedNow().inWholeMicroseconds}"
                    )

                    return@withLock existing
                }

                try {

                    val file = cacheFile(userId)

                    if (!file.exists()) {
                        return@withLock null
                    }

                    val entry = json.decodeFromString(
                        NotificationCacheEntry.serializer(),
                        AtomicFile(file).readFully()
                            .decodeToString(),
                    )

                    if (entry.userId != userId) {
                        return@withLock null
                    }

                    memoryCache[userId] = entry

                    Log.d(
                        "BQ13_CACHE_PERFORMANCE",
                        "strategy=AFTER " +
                                "source=DISK " +
                                "notifications=${entry.notifications.size} " +
                                "disk_reads=1 " +
                                "deserializations=1 " +
                                "duration_us=${start.elapsedNow().inWholeMicroseconds}"
                    )

                    entry

                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
            }
        }
    }



    override suspend fun write(
        entry: NotificationCacheEntry,
    ) = withContext(Dispatchers.IO) {

        mutex.withLock {

            val file = AtomicFile(
                cacheFile(entry.userId)
            )

            val bytes = json.encodeToString(
                NotificationCacheEntry.serializer(),
                entry,
            ).encodeToByteArray()

            val stream = file.startWrite()

            try {
                stream.write(bytes)

                file.finishWrite(stream)

                memoryCache[entry.userId] = entry

            } catch (e: Exception) {

                file.failWrite(stream)

                throw e
            }

            Unit
        }
    }

    override suspend fun clear(
        userId: String,
    ) = withContext(Dispatchers.IO) {

        mutex.withLock {

            memoryCache.remove(userId)

            AtomicFile(
                cacheFile(userId)
            ).delete()

            Unit
        }
    }

    private fun cacheFile(
        userId: String,
    ): File = File(
        context.filesDir,
        "notifications_$userId.json",
    )

    private companion object {

        val CACHE_TTL =
            Duration.ofMinutes(1).toMillis()
    }
}

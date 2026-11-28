package com.kotlin.wandr.data.local

import android.content.Context
import com.kotlin.wandr.domain.model.ActiveUser
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class SponsoredQuestCacheEntry(
    val user: ActiveUser,
    val savedAt: Long,
)

interface SponsoredQuestCache {

    suspend fun readMemory(
        userId: String,
    ): ActiveUser?

    suspend fun readLocal(
        userId: String,
    ): ActiveUser?

    suspend fun write(
        user: ActiveUser,
    )

    suspend fun clear(
        userId: String,
    )
}

@Singleton
class FileSponsoredQuestCache @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock,
) : SponsoredQuestCache {

    private val json = Json {
        ignoreUnknownKeys = true
    }

    private val mutex = Mutex()

    private val memoryCache =
        mutableMapOf<String, SponsoredQuestCacheEntry>()

    override suspend fun readMemory(
        userId: String,
    ): ActiveUser? = mutex.withLock {

        val entry = memoryCache[userId]
            ?: return@withLock null

        val age = clock.millis() - entry.savedAt

        if (age in 0 until CACHE_TTL) {
            entry.user
        } else {
            memoryCache.remove(userId)
            null
        }
    }

    override suspend fun readLocal(
        userId: String,
    ): ActiveUser? = withContext(Dispatchers.IO) {

        mutex.withLock {

            try {
                val file = cacheFile(userId)

                if (!file.exists()) {
                    return@withLock null
                }

                val entry = json.decodeFromString(
                    SponsoredQuestCacheEntry.serializer(),
                    file.readText(),
                )

                entry.user.takeIf {
                    it.userId == userId
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
    }

    override suspend fun write(
        user: ActiveUser,
    ) = withContext(Dispatchers.IO) {

        mutex.withLock {

            val entry = SponsoredQuestCacheEntry(
                user = user,
                savedAt = clock.millis(),
            )

            memoryCache[user.userId] = entry

            try {
                val file = cacheFile(user.userId)

                val temporary = File(
                    file.parentFile,
                    "${file.name}.tmp",
                )

                temporary.writeText(
                    json.encodeToString(
                        SponsoredQuestCacheEntry.serializer(),
                        entry,
                    )
                )

                if (!temporary.renameTo(file)) {
                    temporary.delete()
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Memory cache remains available.
            }

            Unit
        }
    }

    override suspend fun clear(
        userId: String,
    ) = withContext(Dispatchers.IO) {

        mutex.withLock {
            memoryCache.remove(userId)
            cacheFile(userId).delete()
            Unit
        }
    }

    private fun cacheFile(
        userId: String,
    ): File = File(
        context.filesDir,
        "sponsored_quests_$userId.json",
    )

    private companion object {

        val CACHE_TTL =
            Duration.ofMinutes(5).toMillis()
    }
}

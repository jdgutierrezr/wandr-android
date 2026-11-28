package com.kotlin.wandr.data.repository

import com.kotlin.wandr.core.error.safeCall
import com.kotlin.wandr.core.image.PhotoJournalImages
import com.kotlin.wandr.data.local.PhotoJournalCache
import com.kotlin.wandr.data.mapper.toCachedJournal
import com.kotlin.wandr.data.mapper.toJournal
import com.kotlin.wandr.data.remote.datasource.PhotoJournalRemoteDataSource
import com.kotlin.wandr.domain.model.JournalPhoto
import com.kotlin.wandr.domain.model.PhotoJournal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** [url] is null when the photo is not on the phone and there is no internet. */
data class PhotoLink(val url: String?, val onDisk: Boolean)

interface PhotoJournalRepository {
    /** The last journal saved on the phone (memory, then file). */
    suspend fun saved(): PhotoJournal?

    /** Under 5 minutes old: no need to ask Supabase again. */
    fun isFresh(journal: PhotoJournal): Boolean

    suspend fun refresh(): Result<PhotoJournal>

    suspend fun links(photos: List<JournalPhoto>, online: Boolean): Map<String, PhotoLink>

    suspend fun clear()
}

@Singleton
class PhotoJournalRepositoryImpl @Inject constructor(
    private val remote: PhotoJournalRemoteDataSource,
    private val cache: PhotoJournalCache,
    private val images: PhotoJournalImages,
    private val clock: Clock,
) : PhotoJournalRepository {

    override suspend fun saved(): PhotoJournal? {
        val userId = runCatching { remote.userId() }.getOrNull() ?: return null
        val cached = cache.read(userId) ?: return null
        return withContext(Dispatchers.Default) { cached.toJournal() }
    }

    override fun isFresh(journal: PhotoJournal): Boolean =
        clock.millis() - journal.savedAtMillis in 0 until FRESH_MS

    override suspend fun refresh(): Result<PhotoJournal> = safeCall {
        val rows = remote.completedQuests()
        // counting and ranking go through every quest, so not on the main thread
        val cached = withContext(Dispatchers.Default) { rows.toCachedJournal(remote.userId(), clock.millis()) }
        cache.write(cached)
        withContext(Dispatchers.Default) { cached.toJournal() }
    }

    override suspend fun links(photos: List<JournalPhoto>, online: Boolean): Map<String, PhotoLink> = coroutineScope {
        // older rows (seed data) keep a full URL instead of a storage path
        val (direct, stored) = photos.partition { it.path.startsWith("http") }
        val onDisk = stored.map { photo -> async { photo.path to images.isOnDisk(photo.path) } }
            .awaitAll()
            .toMap()
        // sign only what is missing, in one request
        val missing = onDisk.filterValues { !it }.keys.toList()
        val signed = if (online && missing.isNotEmpty()) {
            safeCall { remote.signedUrls(missing) }.getOrDefault(emptyMap())
        } else {
            emptyMap()
        }
        direct.associate { it.path to PhotoLink(url = it.path, onDisk = false) } +
            stored.associate { photo ->
                val cached = onDisk[photo.path] == true
                photo.path to PhotoLink(
                    url = if (cached) CACHED_URL + photo.path else signed[photo.path],
                    onDisk = cached,
                )
            }
    }

    override suspend fun clear() {
        cache.clear()
        images.clear()
    }

    private companion object {
        const val FRESH_MS = 5L * 60 * 1000

        // already in the disk cache: Coil reads it by the path, this address is never called
        const val CACHED_URL = "https://photo-journal.local/"
    }
}

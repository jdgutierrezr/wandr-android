package com.kotlin.wandr.core.image

import android.content.Context
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import okio.Path.Companion.toOkioPath
import javax.inject.Inject
import javax.inject.Singleton

/** Image loader only for the photo journal: its own memory and disk cache. */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class PhotoJournalImages @Inject constructor(
    @ApplicationContext context: Context,
) {
    val loader: ImageLoader = ImageLoader.Builder(context)
        .memoryCache {
            MemoryCache.Builder()
                .maxSizeBytes(MEMORY_BYTES)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(context.cacheDir.resolve("photo_journal_images").toOkioPath())
                .maxSizeBytes(DISK_BYTES)
                .build()
        }
        // at most 4 downloads at the same time
        .fetcherCoroutineContext(Dispatchers.IO.limitedParallelism(MAX_DOWNLOADS))
        .build()

    suspend fun isOnDisk(path: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { loader.diskCache?.openSnapshot(path)?.use { true } ?: false }.getOrDefault(false)
    }

    suspend fun clear() {
        loader.memoryCache?.clear()
        withContext(Dispatchers.IO) { loader.diskCache?.clear() }
    }

    companion object {
        const val THUMBNAIL_PX = 360
        const val FULL_PX = 1600
        private const val MEMORY_BYTES = 40L * 1024 * 1024
        private const val DISK_BYTES = 50L * 1024 * 1024
        private const val MAX_DOWNLOADS = 4
    }
}

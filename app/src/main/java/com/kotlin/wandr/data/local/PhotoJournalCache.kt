package com.kotlin.wandr.data.local

import android.app.ActivityManager
import android.content.Context
import com.kotlin.wandr.domain.model.JournalPhoto
import com.kotlin.wandr.domain.model.JournalQuest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class CachedPhotoJournal(
    val userId: String,
    val savedAtMillis: Long,
    val quests: List<JournalQuest>,
    val photos: List<JournalPhoto>,
)

interface PhotoJournalCache {
    suspend fun read(userId: String): CachedPhotoJournal?
    suspend fun write(journal: CachedPhotoJournal)
    suspend fun clear()
}

@Singleton
class FilePhotoJournalCache @Inject constructor(
    @ApplicationContext private val context: Context,
) : PhotoJournalCache {

    // private folder, one file per user. Android encrypts it until the phone is unlocked
    private val folder = File(context.filesDir, "photo_journal")
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile private var inMemory: CachedPhotoJournal? = null

    override suspend fun read(userId: String): CachedPhotoJournal? {
        inMemory?.takeIf { it.userId == userId }?.let { return it }
        val fromDisk = withContext(Dispatchers.IO) {
            runCatching {
                val file = fileFor(userId)
                if (file.exists()) json.decodeFromString(CachedPhotoJournal.serializer(), file.readText()) else null
            }.getOrNull()
        }
        fromDisk?.let { keepInMemory(it) }
        return fromDisk
    }

    override suspend fun write(journal: CachedPhotoJournal) {
        keepInMemory(journal)
        withContext(Dispatchers.IO) {
            runCatching {
                folder.mkdirs()
                val text = json.encodeToString(CachedPhotoJournal.serializer(), journal)
                if (folder.usableSpace < text.length + MIN_FREE_BYTES) return@runCatching
                val temporary = File(folder, "${journal.userId}.json.tmp")
                temporary.writeText(text)
                temporary.renameTo(fileFor(journal.userId))
            }
        }
    }

    override suspend fun clear() {
        inMemory = null
        withContext(Dispatchers.IO) { folder.deleteRecursively() }
    }

    private fun fileFor(userId: String) = File(folder, "$userId.json")

    private fun keepInMemory(journal: CachedPhotoJournal) {
        val activityManager = context.getSystemService(ActivityManager::class.java)
        val memory = ActivityManager.MemoryInfo().also { activityManager?.getMemoryInfo(it) }
        inMemory = if (memory.lowMemory) null else journal
    }

    private companion object {
        const val MIN_FREE_BYTES = 5L * 1024 * 1024
    }
}

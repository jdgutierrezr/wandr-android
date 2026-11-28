package com.kotlin.wandr.data.local

import android.content.Context
import com.kotlin.wandr.domain.model.StepResponseTime
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class SavedStepTimes(
    val savedAtMillis: Long,
    val steps: List<StepResponseTime>,
)

interface StepResponseCache {
    suspend fun read(): SavedStepTimes?

    suspend fun write(saved: SavedStepTimes)
}

@Singleton
class FileStepResponseCache @Inject constructor(
    @ApplicationContext private val context: Context,
) : StepResponseCache {

    private val file = File(context.filesDir, FILE_NAME)
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun read(): SavedStepTimes? = withContext(Dispatchers.IO) {
        runCatching {
            if (file.exists()) json.decodeFromString(SavedStepTimes.serializer(), file.readText()) else null
        }.getOrNull()
    }

    override suspend fun write(saved: SavedStepTimes) {
        withContext(Dispatchers.IO) {
            runCatching {
                val text = json.encodeToString(SavedStepTimes.serializer(), saved)
                if (context.filesDir.usableSpace < text.length + MIN_FREE_BYTES) return@runCatching
                val temporary = File(context.filesDir, "$FILE_NAME.tmp")
                temporary.writeText(text)
                temporary.renameTo(file)
            }
        }
    }

    private companion object {
        const val FILE_NAME = "bq2_step_response.json"
        const val MIN_FREE_BYTES = 5L * 1024 * 1024
    }
}

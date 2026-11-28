package com.kotlin.wandr.data.local

import android.content.Context
import com.kotlin.wandr.domain.model.MyStats
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

interface MyStatsCache {
    suspend fun read(): MyStats?

    suspend fun write(stats: MyStats)

    suspend fun clear()
}

@Singleton
class FileMyStatsCache @Inject constructor(
    @ApplicationContext private val context: Context,
) : MyStatsCache {

    private val file = File(context.filesDir, FILE_NAME)
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun read(): MyStats? = withContext(Dispatchers.IO) {
        runCatching {
            if (file.exists()) json.decodeFromString(MyStats.serializer(), file.readText()) else null
        }.getOrNull()
    }

    override suspend fun write(stats: MyStats) {
        withContext(Dispatchers.IO) {
            runCatching {
                val temporary = File(context.filesDir, "$FILE_NAME.tmp")
                temporary.writeText(json.encodeToString(MyStats.serializer(), stats))
                temporary.renameTo(file)
            }
        }
    }

    override suspend fun clear() {
        withContext(Dispatchers.IO) { file.delete() }
    }

    private companion object {
        const val FILE_NAME = "my_stats.json"
    }
}

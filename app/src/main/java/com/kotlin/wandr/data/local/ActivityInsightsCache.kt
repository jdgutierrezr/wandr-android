package com.kotlin.wandr.data.local

import android.content.Context
import com.kotlin.wandr.domain.model.ActivityInsights
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Local storage: the last BQ9 report, so it can be read without internet. */
interface ActivityInsightsCache {
    suspend fun read(): ActivityInsights?

    suspend fun write(report: ActivityInsights)
}

@Singleton
class FileActivityInsightsCache @Inject constructor(
    @ApplicationContext private val context: Context,
) : ActivityInsightsCache {

    private val file = File(context.filesDir, FILE_NAME)
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun read(): ActivityInsights? = withContext(Dispatchers.IO) {
        runCatching {
            if (file.exists()) json.decodeFromString(ActivityInsights.serializer(), file.readText()) else null
        }.getOrNull()
    }

    override suspend fun write(report: ActivityInsights) {
        withContext(Dispatchers.IO) {
            runCatching {
                // Write to a temporary file first so a crash never leaves half a report
                val temporary = File(context.filesDir, "$FILE_NAME.tmp")
                temporary.writeText(json.encodeToString(ActivityInsights.serializer(), report))
                temporary.renameTo(file)
            }
        }
    }

    private companion object {
        const val FILE_NAME = "bq9_activity_insights.json"
    }
}

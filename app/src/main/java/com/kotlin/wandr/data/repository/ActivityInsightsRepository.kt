package com.kotlin.wandr.data.repository

import com.kotlin.wandr.core.error.safeCall
import com.kotlin.wandr.data.local.ActivityInsightsCache
import com.kotlin.wandr.data.remote.datasource.ActivityInsightsRemoteDataSource
import com.kotlin.wandr.domain.calculateActivityInsights
import com.kotlin.wandr.domain.model.ActivityInsights
import com.kotlin.wandr.domain.model.UserActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** [isSaved] is true when the report is the copy kept on the phone. */
data class ActivityInsightsResult(val report: ActivityInsights, val isSaved: Boolean)

interface ActivityInsightsRepository {
    /** BQ9. If the download fails, the last saved report is returned. */
    suspend fun activityInsights(): Result<ActivityInsightsResult>
}

@Singleton
class ActivityInsightsRepositoryImpl @Inject constructor(
    private val remote: ActivityInsightsRemoteDataSource,
    private val cache: ActivityInsightsCache,
    private val clock: Clock,
) : ActivityInsightsRepository {

    override suspend fun activityInsights(): Result<ActivityInsightsResult> {
        val fresh = safeCall { downloadAndCalculate() }
        fresh.getOrNull()?.let { report ->
            cache.write(report)
            return Result.success(ActivityInsightsResult(report, isSaved = false))
        }

        val saved = cache.read()
        return if (saved != null) {
            Result.success(ActivityInsightsResult(saved, isSaved = true))
        } else {
            Result.failure(fresh.exceptionOrNull()!!)
        }
    }

    /** Multi-threading: the three requests run at the same time, the calculation off the main thread. */
    private suspend fun downloadAndCalculate(): ActivityInsights = coroutineScope {
        val profiles = async { remote.profiles() }
        val lastOpens = async { remote.lastOpens() }
        val history = async { remote.questHistory() }

        val profileRows = profiles.await()
        val openRows = lastOpens.await()
        val historyRows = history.await()

        withContext(Dispatchers.Default) {
            val openByUser = openRows.associate { it.userId to it.lastOpenedEpoch }
            val historyByUser = historyRows.associateBy { it.userId }
            val users = profileRows.map { profile ->
                val quests = historyByUser[profile.userId]
                UserActivity(
                    lastOpened = openByUser[profile.userId]?.let { Instant.ofEpochSecond(it.toLong()) },
                    ageRange = profile.ageRange,
                    occupation = profile.occupation,
                    notificationsEnabled = profile.notificationsEnabled ?: true,
                    notificationChannel = profile.notificationChannel,
                    completedQuests = quests?.completedCount ?: 0,
                    abandonedQuests = quests?.abandonedCount ?: 0,
                    topCategory = quests?.topCategory,
                )
            }
            calculateActivityInsights(users, clock.instant())
        }
    }
}

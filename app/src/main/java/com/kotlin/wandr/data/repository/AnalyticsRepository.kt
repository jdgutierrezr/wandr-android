package com.kotlin.wandr.data.repository

import com.kotlin.wandr.core.error.safeCall
import com.kotlin.wandr.data.local.CachedDropoff
import com.kotlin.wandr.data.local.DropoffCache
import com.kotlin.wandr.data.mapper.toDomain
import com.kotlin.wandr.data.mapper.toReport
import com.kotlin.wandr.data.remote.datasource.AnalyticsRemoteDataSource
import com.kotlin.wandr.domain.model.QuestDropoffReport
import com.kotlin.wandr.domain.model.RecommendationLoadTime
import com.kotlin.wandr.domain.model.StepResponseTime
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import com.kotlin.wandr.data.local.CachedLowUseCategories
import com.kotlin.wandr.data.local.LowUseCategoriesCache
import com.kotlin.wandr.domain.model.LowUseCategoriesReport

interface AnalyticsRepository {

    suspend fun questDropoff(): Result<QuestDropoffReport>

    suspend fun refreshQuestDropoff(): Result<QuestDropoffReport>

    suspend fun recommendationLoadTime(): Result<RecommendationLoadTime>

    suspend fun stepResponseTimes(): Result<List<StepResponseTime>>

    suspend fun lowUseCategories(): Result<LowUseCategoriesReport>

    suspend fun refreshLowUseCategories(): Result<LowUseCategoriesReport>
}

@Singleton
class AnalyticsRepositoryImpl @Inject constructor(
    private val remote: AnalyticsRemoteDataSource,
    private val cache: DropoffCache,
    private val lowUseCache: LowUseCategoriesCache,
    private val clock: Clock,
) : AnalyticsRepository {

    override suspend fun questDropoff() = dropoff(forceRefresh = false)

    override suspend fun refreshQuestDropoff() = dropoff(forceRefresh = true)

    // cache
    private suspend fun dropoff(forceRefresh: Boolean): Result<QuestDropoffReport> {
        val saved = cache.read()
        val now = clock.millis()

        // Reciente
        if (!forceRefresh && saved != null && now - saved.savedAtMillis in 0 until MAX_AGE_MS) {
            return Result.success(saved.toReport(isStale = false))
        }

        // Vieja
        val downloaded = safeCall { remote.questDropoff() }
        downloaded.getOrNull()?.let { rows ->
            val fresh = CachedDropoff(savedAtMillis = now, rows = rows)
            cache.write(fresh)
            return Result.success(fresh.toReport(isStale = false))
        }

        // Offline
        return if (saved != null) {
            Result.success(saved.toReport(isStale = true))
        } else {
            Result.failure(downloaded.exceptionOrNull()!!)
        }
    }

    override suspend fun lowUseCategories() =
        lowUseCategories(forceRefresh = false)

    override suspend fun refreshLowUseCategories() =
        lowUseCategories(forceRefresh = true)

    private suspend fun lowUseCategories(
        forceRefresh: Boolean,
    ): Result<LowUseCategoriesReport> {
        val saved = lowUseCache.read()
        val now = clock.millis()

        if (!forceRefresh && saved != null &&
            now - saved.savedAtMillis in 0 until MAX_AGE_MS
        ) {
            return Result.success(saved.toReport(isStale = false))
        }

        val downloaded = safeCall { remote.lowUseCategories() }

        downloaded.getOrNull()?.let { rows ->
            val fresh = CachedLowUseCategories(
                savedAtMillis = now,
                rows = rows,
            )
            lowUseCache.write(fresh)
            return Result.success(fresh.toReport(isStale = false))
        }

        return if (saved != null) {
            Result.success(saved.toReport(isStale = true))
        } else {
            Result.failure(downloaded.exceptionOrNull()!!)
        }
    }

    override suspend fun recommendationLoadTime() = safeCall {
        remote.recommendationLoadTime().toDomain()
    }

    override suspend fun stepResponseTimes() = safeCall {
        remote.stepResponseTimes().map { it.toDomain() }.sortedByDescending { it.avgMs }
    }

    companion object {
        /** A saved BQ8 report is reused for 30 minutes before downloading it again. */
        const val MAX_AGE_MS = 30L * 60 * 1000
    }
}

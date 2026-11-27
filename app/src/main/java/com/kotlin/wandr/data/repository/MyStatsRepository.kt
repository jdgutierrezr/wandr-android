package com.kotlin.wandr.data.repository

import com.kotlin.wandr.core.error.safeCall
import com.kotlin.wandr.data.local.MyStatsCache
import com.kotlin.wandr.data.mapper.toInstant
import com.kotlin.wandr.data.remote.datasource.MyStatsRemoteDataSource
import com.kotlin.wandr.domain.calculateMyStats
import com.kotlin.wandr.domain.model.GeoPoint
import com.kotlin.wandr.domain.model.MyStats
import com.kotlin.wandr.domain.model.StatsCompletion
import com.kotlin.wandr.domain.model.StatsPlace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/** [isSaved] is true when the stats are the copy kept on the phone. */
data class MyStatsResult(val stats: MyStats, val isSaved: Boolean)

interface MyStatsRepository {
    /**
     * Downloads the data and calculates the stats on the phone. If that fails (usually offline),
     * the last saved stats are returned. It only fails when there is nothing saved.
     */
    suspend fun myStats(): Result<MyStatsResult>
}

@Singleton
class MyStatsRepositoryImpl @Inject constructor(
    private val remote: MyStatsRemoteDataSource,
    private val cache: MyStatsCache,
    private val clock: Clock,
) : MyStatsRepository {

    override suspend fun myStats(): Result<MyStatsResult> {
        val fresh = safeCall { downloadAndCalculate() }
        fresh.getOrNull()?.let { stats ->
            cache.write(stats)
            return Result.success(MyStatsResult(stats, isSaved = false))
        }

        val saved = cache.read()
        return if (saved != null) {
            Result.success(MyStatsResult(saved, isSaved = true))
        } else {
            Result.failure(fresh.exceptionOrNull()!!)
        }
    }

    /** Multi-threading: the three queries run at the same time, the calculation off the main thread. */
    private suspend fun downloadAndCalculate(): MyStats = coroutineScope {
        val completions = async { remote.finishedCompletions() }
        val quests = async { remote.quests() }
        val places = async { remote.places() }

        val completionRows = completions.await()
        val questRows = quests.await()
        val placeRows = places.await()

        withContext(Dispatchers.Default) {
            calculateMyStats(
                completions = completionRows.map {
                    StatsCompletion(it.questId, it.status == "completed", it.completedAt?.toInstant())
                },
                questPlaces = questRows.associate { it.id to it.placeId },
                places = placeRows.map {
                    StatsPlace(it.id, it.category, GeoPoint(it.latitude, it.longitude))
                },
                now = clock.instant(),
            )
        }
    }
}

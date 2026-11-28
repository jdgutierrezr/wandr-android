package com.kotlin.wandr.data

import com.kotlin.wandr.core.error.AppError
import com.kotlin.wandr.core.error.AppException
import com.kotlin.wandr.data.local.MyStatsCache
import com.kotlin.wandr.data.remote.datasource.MyStatsRemoteDataSource
import com.kotlin.wandr.data.remote.dto.StatsCompletionDto
import com.kotlin.wandr.data.remote.dto.StatsPlaceDto
import com.kotlin.wandr.data.remote.dto.StatsQuestDto
import com.kotlin.wandr.data.repository.MyStatsRepositoryImpl
import com.kotlin.wandr.domain.model.MyStats
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class MyStatsRepositoryTest {

    /** Keeps the copy in a variable instead of a file. */
    private class FakeMyStatsCache(var saved: MyStats? = null) : MyStatsCache {
        override suspend fun read() = saved
        override suspend fun write(stats: MyStats) { saved = stats }
        override suspend fun clear() { saved = null }
    }

    private val remote = mockk<MyStatsRemoteDataSource>()
    private val cache = FakeMyStatsCache()
    private val clock = Clock.fixed(Instant.parse("2026-11-27T20:00:00Z"), ZoneOffset.UTC)
    private val repository = MyStatsRepositoryImpl(remote, cache, clock)

    private fun online() {
        coEvery { remote.finishedCompletions() } returns listOf(
            StatsCompletionDto("q1", "completed", "2026-11-20T15:00:00.123456+00:00"),
            StatsCompletionDto("q2", "abandoned"),
        )
        coEvery { remote.quests() } returns listOf(StatsQuestDto("q1", "p1"), StatsQuestDto("q2", "p1"))
        coEvery { remote.places() } returns listOf(StatsPlaceDto("p1", "park", 4.65, -74.09))
    }

    @Test
    fun `with internet it calculates the stats and saves them`() = runTest {
        online()

        val result = repository.myStats().getOrThrow()

        assertFalse(result.isSaved)
        assertEquals(1, result.stats.completed)
        assertEquals(50, result.stats.completionRate)
        assertEquals("park", result.stats.topCategories.single().category)
        assertEquals(result.stats, cache.saved)
    }

    @Test
    fun `offline it returns the saved stats`() = runTest {
        online()
        val saved = repository.myStats().getOrThrow().stats
        coEvery { remote.places() } throws IOException("offline")

        val result = repository.myStats().getOrThrow()

        assertTrue(result.isSaved)
        assertEquals(saved, result.stats)
    }

    @Test
    fun `offline with nothing saved it fails with a network error`() = runTest {
        online()
        coEvery { remote.finishedCompletions() } throws IOException("offline")

        val error = repository.myStats().exceptionOrNull() as AppException

        assertEquals(AppError.Network, error.error)
    }
}

package com.kotlin.wandr.ui

import com.kotlin.wandr.core.error.AppError
import com.kotlin.wandr.core.error.AppException
import com.kotlin.wandr.data.local.SavedStepTimes
import com.kotlin.wandr.data.local.StepResponseCache
import com.kotlin.wandr.data.repository.AnalyticsRepository
import com.kotlin.wandr.domain.model.StepResponseTime
import com.kotlin.wandr.testutil.FakeConnectivity
import com.kotlin.wandr.testutil.MainDispatcherRule
import com.kotlin.wandr.ui.feature.analytics.StepResponseViewModel
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class StepResponseViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private class FakeCache(var saved: SavedStepTimes? = null) : StepResponseCache {
        override suspend fun read() = saved
        override suspend fun write(saved: SavedStepTimes) { this.saved = saved }
    }

    private val repository = mockk<AnalyticsRepository>()
    private val connectivity = FakeConnectivity()
    private val clock = Clock.fixed(Instant.ofEpochMilli(5_000), ZoneOffset.UTC)
    private val slow = StepResponseTime("q1", "Quest q1", "o3", "Take a photo", 3, true, 4, 1800, 3000)
    private val fast = StepResponseTime("q1", "Quest q1", "o1", "Start", 1, false, 6, 400, 700)

    private fun viewModel(cache: StepResponseCache) = StepResponseViewModel(repository, cache, connectivity, clock)

    @Test
    fun `the slowest step comes first and the report is saved`() {
        coEvery { repository.stepResponseTimes() } returns Result.success(listOf(slow, fast))
        val cache = FakeCache()

        val state = viewModel(cache).uiState.value

        assertFalse(state.isLoading)
        assertEquals("o3", state.steps!!.first().objectiveId)
        assertNull(state.savedAtMillis)
        assertEquals(5_000L, cache.saved!!.savedAtMillis)
    }

    @Test
    fun `without connection and no saved report it asks to try again`() {
        coEvery { repository.stepResponseTimes() } returns Result.failure(AppException(AppError.Network))

        val state = viewModel(FakeCache()).uiState.value

        assertTrue(state.loadFailed)
        assertEquals(AppError.Network.message, state.errorMessage)
    }

    @Test
    fun `without connection it shows the saved report with its date`() {
        coEvery { repository.stepResponseTimes() } returns Result.failure(AppException(AppError.Network))
        val cache = FakeCache(SavedStepTimes(1_000, listOf(slow)))

        val state = viewModel(cache).uiState.value

        assertFalse(state.loadFailed)
        assertEquals(listOf(slow), state.steps)
        assertEquals(1_000L, state.savedAtMillis)
    }

    @Test
    fun `when the connection comes back it reloads by itself`() {
        coEvery { repository.stepResponseTimes() } returns Result.failure(AppException(AppError.Network))
        connectivity.status.value = false
        val vm = viewModel(FakeCache(SavedStepTimes(1_000, listOf(slow))))

        coEvery { repository.stepResponseTimes() } returns Result.success(listOf(slow, fast))
        connectivity.status.value = true

        val state = vm.uiState.value
        assertEquals(2, state.steps!!.size)
        assertNull(state.savedAtMillis)
    }
}

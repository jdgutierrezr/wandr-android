package com.kotlin.wandr.ui

import com.kotlin.wandr.core.error.AppError
import com.kotlin.wandr.core.error.AppException
import com.kotlin.wandr.data.repository.JournalPhotoLoadRepository
import com.kotlin.wandr.domain.model.JournalPhotoLoadReport
import com.kotlin.wandr.domain.model.JournalPhotoSource
import com.kotlin.wandr.testutil.MainDispatcherRule
import com.kotlin.wandr.ui.feature.analytics.JournalPhotoLoadViewModel
import io.mockk.coEvery
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class JournalPhotoLoadViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val repository = mockk<JournalPhotoLoadRepository>()
    private val report = JournalPhotoLoadReport(
        sources = listOf(JournalPhotoSource("disk", "thumbnail", 8, 13, 20, 100.0)),
        days = emptyList(),
    )

    @Test
    fun `the report loads when the screen opens`() {
        coEvery { repository.report() } returns Result.success(report)

        val state = JournalPhotoLoadViewModel(repository).uiState.value

        assertFalse(state.isLoading)
        assertEquals(report, state.report)
    }

    @Test
    fun `without connection it asks to try again`() {
        coEvery { repository.report() } returns Result.failure(AppException(AppError.Network))

        val state = JournalPhotoLoadViewModel(repository).uiState.value

        assertTrue(state.loadFailed)
        assertEquals(AppError.Network.message, state.errorMessage)
    }

    @Test
    fun `a failed refresh keeps the last report`() {
        coEvery { repository.report() } returns Result.success(report)
        val viewModel = JournalPhotoLoadViewModel(repository)

        coEvery { repository.report() } returns Result.failure(AppException(AppError.Network))
        viewModel.load()

        val state = viewModel.uiState.value
        assertFalse(state.loadFailed)
        assertEquals(report, state.report)
    }
}

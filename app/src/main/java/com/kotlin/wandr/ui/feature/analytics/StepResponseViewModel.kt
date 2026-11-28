package com.kotlin.wandr.ui.feature.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kotlin.wandr.core.error.appError
import com.kotlin.wandr.core.network.ConnectivityObserver
import com.kotlin.wandr.data.local.SavedStepTimes
import com.kotlin.wandr.data.local.StepResponseCache
import com.kotlin.wandr.data.repository.AnalyticsRepository
import com.kotlin.wandr.domain.model.StepResponseTime
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

data class StepResponseUiState(
    val isLoading: Boolean = true,
    val steps: List<StepResponseTime>? = null,
    /** Not null when the screen shows the saved report instead of a fresh one. */
    val savedAtMillis: Long? = null,
    val loadFailed: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class StepResponseViewModel @Inject constructor(
    private val analyticsRepository: AnalyticsRepository,
    private val cache: StepResponseCache,
    private val connectivity: ConnectivityObserver,
    private val clock: Clock,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StepResponseUiState())
    val uiState: StateFlow<StepResponseUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
        viewModelScope.launch {
            connectivity.status.drop(1).filter { it }.collect { load() }
        }
    }

    fun load() {
        loadJob?.cancel()
        _uiState.update { it.copy(isLoading = true, loadFailed = false) }
        loadJob = viewModelScope.launch {
            if (_uiState.value.steps == null) {
                cache.read()?.let { saved ->
                    _uiState.update { it.copy(steps = saved.steps, savedAtMillis = saved.savedAtMillis) }
                }
            }
            analyticsRepository.stepResponseTimes()
                .onSuccess { steps ->
                    _uiState.update { it.copy(isLoading = false, steps = steps, savedAtMillis = null) }
                    cache.write(SavedStepTimes(clock.millis(), steps))
                }
                .onFailure { error ->
                    val savedAt = _uiState.value.savedAtMillis ?: cache.read()?.savedAtMillis
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            savedAtMillis = if (it.steps != null) savedAt else null,
                            loadFailed = it.steps == null,
                            errorMessage = error.appError.message,
                        )
                    }
                }
        }
    }

    fun onErrorShown() = _uiState.update { it.copy(errorMessage = null) }
}

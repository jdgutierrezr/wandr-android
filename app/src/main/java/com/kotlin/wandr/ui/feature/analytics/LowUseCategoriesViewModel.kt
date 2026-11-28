package com.kotlin.wandr.ui.feature.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kotlin.wandr.core.error.appError
import com.kotlin.wandr.data.repository.AnalyticsRepository
import com.kotlin.wandr.domain.model.LowUseCategoriesReport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.kotlin.wandr.core.network.ConnectivityObserver

data class LowUseCategoriesUiState(
    val isLoading: Boolean = true,
    val report: LowUseCategoriesReport? = null,
    val loadFailed: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class LowUseCategoriesViewModel @Inject constructor(
    private val analyticsRepository: AnalyticsRepository,
    private val connectivityObserver: ConnectivityObserver,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LowUseCategoriesUiState())
    val uiState: StateFlow<LowUseCategoriesUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        observeConnectivity()
        load()
    }

    fun load() = fetch(forceRefresh = false)

    fun refresh() = fetch(forceRefresh = true)

    private fun fetch(forceRefresh: Boolean) {
        loadJob?.cancel()
        _uiState.update { it.copy(isLoading = true, loadFailed = false) }

        loadJob = viewModelScope.launch {
            val result = if (forceRefresh) {
                analyticsRepository.refreshLowUseCategories()
            } else {
                analyticsRepository.lowUseCategories()
            }

            result
                .onSuccess { report ->
                    _uiState.update {
                        it.copy(isLoading = false, report = report)
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            loadFailed = it.report == null,
                            errorMessage = error.appError.message,
                        )
                    }
                }
        }
    }

    fun onErrorShown() = _uiState.update {
        it.copy(errorMessage = null)
    }

    private fun observeConnectivity() {
        viewModelScope.launch {

            var wasOnline = connectivityObserver.isOnline()

            connectivityObserver.status.collect { isOnline ->

                if (isOnline && !wasOnline) {
                    refresh()
                }

                wasOnline = isOnline
            }
        }
    }
}

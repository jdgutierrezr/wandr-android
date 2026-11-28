package com.kotlin.wandr.ui.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kotlin.wandr.core.error.appError
import com.kotlin.wandr.core.network.ConnectivityObserver
import com.kotlin.wandr.data.repository.MyStatsRepository
import com.kotlin.wandr.domain.model.MyStats
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MyStatsUiState(
    val isLoading: Boolean = true,
    val stats: MyStats? = null,
    /** True when [stats] is the copy saved on the phone. */
    val isShowingSaved: Boolean = false,
    /** Set only when there is nothing to show. */
    val errorMessage: String? = null,
)

@HiltViewModel
class MyStatsViewModel @Inject constructor(
    private val repository: MyStatsRepository,
    connectivity: ConnectivityObserver,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MyStatsUiState())
    val uiState: StateFlow<MyStatsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
        // Eventual connectivity: calculate again by itself when the connection returns
        connectivity.status.drop(1).filter { it }.onEach { load() }.launchIn(viewModelScope)
    }

    fun load() {
        loadJob?.cancel()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        loadJob = viewModelScope.launch {
            repository.myStats()
                .onSuccess { result ->
                    _uiState.update {
                        it.copy(isLoading = false, stats = result.stats, isShowingSaved = result.isSaved)
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        val message = if (it.stats == null) error.appError.message else null
                        it.copy(isLoading = false, errorMessage = message)
                    }
                }
        }
    }
}

package com.kotlin.wandr.ui.feature.sponsoredquest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kotlin.wandr.core.network.ConnectivityObserver
import com.kotlin.wandr.data.repository.SponsoredQuestDataSource
import com.kotlin.wandr.data.repository.SponsoredQuestRepository
import com.kotlin.wandr.domain.model.ActiveUser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SponsoredQuestUiState(
    val user: ActiveUser? = null,
    val isLoading: Boolean = true,
    val isOffline: Boolean = false,
    val isSaved: Boolean = false,
    val source: SponsoredQuestDataSource? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class SponsoredQuestViewModel @Inject constructor(
    private val repository: SponsoredQuestRepository,
    private val connectivity: ConnectivityObserver,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SponsoredQuestUiState(
            isOffline = !connectivity.isOnline(),
        )
    )

    val uiState: StateFlow<SponsoredQuestUiState> =
        _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        observeConnectivity()
        loadActivity()
    }

    private fun observeConnectivity() {
        viewModelScope.launch {

            var wasOnline = connectivity.isOnline()

            connectivity.status.collect { isOnline ->

                _uiState.update {
                    it.copy(isOffline = !isOnline)
                }

                if (isOnline && !wasOnline) {
                    loadActivity(forceRefresh = true)
                }

                wasOnline = isOnline
            }
        }
    }

    fun refresh() {
        loadActivity(forceRefresh = true)
    }

    private fun loadActivity(
        forceRefresh: Boolean = false,
    ) {
        loadJob?.cancel()

        loadJob = viewModelScope.launch {

            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                )
            }

            repository.fetchCurrentUserActivity(
                forceRefresh = forceRefresh,
            ).fold(

                onSuccess = { result ->

                    _uiState.update {
                        it.copy(
                            user = result.user,
                            isLoading = false,
                            isSaved = result.isSaved,
                            source = result.source,
                            errorMessage = null,
                        )
                    }
                },

                onFailure = { error ->

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isSaved = it.user != null,
                            errorMessage = error.message
                                ?: "Could not load sponsored quests.",
                        )
                    }
                }
            )
        }
    }
}

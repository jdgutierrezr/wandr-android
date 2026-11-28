
package com.kotlin.wandr.ui.feature.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kotlin.wandr.core.network.ConnectivityObserver
import com.kotlin.wandr.data.repository.NotificationRepository
import com.kotlin.wandr.domain.model.AppNotification
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NotificationsUiState(
    val notifications: List<AppNotification> = emptyList(),
    val isLoading: Boolean = true,
    val isOffline: Boolean = false,
    val isSaved: Boolean = false,
    val pendingReadCount: Int = 0,
    val errorMessage: String? = null,
) {
    val unreadCount: Int
        get() = notifications.count { it.isUnread }

    val hasUnread: Boolean
        get() = unreadCount > 0
}

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val repository: NotificationRepository,
    private val connectivity: ConnectivityObserver,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        NotificationsUiState(
            isOffline = !connectivity.isOnline(),
        )
    )

    val uiState: StateFlow<NotificationsUiState> =
        _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        observeNotifications()
        observeConnectivity()
        refresh()
    }

    private fun observeNotifications() {

        viewModelScope.launch {

            repository.snapshot.collect { snapshot ->

                _uiState.update {
                    it.copy(
                        notifications = snapshot.notifications,
                        isSaved = snapshot.isSaved,
                        pendingReadCount =
                            snapshot.pendingReadCount,
                    )
                }
            }
        }
    }

    private fun observeConnectivity() {

        viewModelScope.launch {

            var wasOnline = connectivity.isOnline()

            connectivity.status.collect { isOnline ->

                _uiState.update {
                    it.copy(
                        isOffline = !isOnline,
                    )
                }

                if (isOnline && !wasOnline) {
                    refresh()
                }

                wasOnline = isOnline
            }
        }
    }

    fun refresh() {

        loadJob?.cancel()

        loadJob = viewModelScope.launch {

            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null,
                )
            }

            repository.fetchNotifications(
                forceRefresh = true,
            ).fold(

                onSuccess = { snapshot ->

                    _uiState.update {
                        it.copy(
                            notifications =
                                snapshot.notifications,
                            isLoading = false,
                            isSaved = snapshot.isSaved,
                            pendingReadCount =
                                snapshot.pendingReadCount,
                            errorMessage = null,
                        )
                    }
                },

                onFailure = { error ->

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message
                                ?: "Could not load notifications.",
                        )
                    }
                }
            )
        }
    }

    fun markAsRead(notificationId: String) {

        viewModelScope.launch {

            repository.markAsRead(notificationId)
                .onFailure { error ->

                    _uiState.update {
                        it.copy(
                            errorMessage = error.message
                                ?: "Could not mark notification as read.",
                        )
                    }
                }
        }
    }

    fun markAllAsRead() {

        viewModelScope.launch {

            repository.markAllAsRead()
                .onFailure { error ->

                    _uiState.update {
                        it.copy(
                            errorMessage = error.message
                                ?: "Could not mark notifications as read.",
                        )
                    }
                }
        }
    }

    fun dismissError() {

        _uiState.update {
            it.copy(errorMessage = null)
        }
    }
}


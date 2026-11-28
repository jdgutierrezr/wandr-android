package com.kotlin.wandr.ui.feature.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kotlin.wandr.core.image.PhotoJournalImages
import com.kotlin.wandr.core.network.ConnectivityObserver
import com.kotlin.wandr.core.telemetry.TelemetryEvents
import com.kotlin.wandr.data.repository.PhotoJournalRepository
import com.kotlin.wandr.data.repository.PhotoLink
import com.kotlin.wandr.data.repository.TelemetryRepository
import com.kotlin.wandr.domain.model.JournalPhoto
import com.kotlin.wandr.domain.model.PhotoJournal
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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

data class PhotoJournalUiState(
    val isLoading: Boolean = true,
    val journal: PhotoJournal? = null,
    val links: Map<String, PhotoLink> = emptyMap(),
    val isOffline: Boolean = false,
    val isSlow: Boolean = false,
    /** Nothing saved on the phone and the download failed. */
    val loadFailed: Boolean = false,
    val errorMessage: String? = null,
    val selectedCategory: String? = null,
    val openPhoto: JournalPhoto? = null,
) {
    val visiblePhotos: List<JournalPhoto>
        get() = journal?.photos.orEmpty().filter { selectedCategory == null || it.category == selectedCategory }
}

@HiltViewModel
class PhotoJournalViewModel @Inject constructor(
    private val repository: PhotoJournalRepository,
    private val connectivity: ConnectivityObserver,
    private val telemetry: TelemetryRepository,
    val images: PhotoJournalImages,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PhotoJournalUiState())
    val uiState: StateFlow<PhotoJournalUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(force = false)
        connectivity.status.drop(1).filter { it }.onEach { load(force = true) }.launchIn(viewModelScope)
    }

    fun refresh() = load(force = true)

    // order: memory, then the file on the phone, then the network
    private fun load(force: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val saved = _uiState.value.journal ?: repository.saved()
            if (saved != null) _uiState.update { it.copy(journal = saved, isLoading = false) }

            if (!connectivity.isOnline()) {
                _uiState.update { it.copy(isLoading = false, isOffline = true, loadFailed = saved == null) }
                updateLinks(online = false)
                return@launch
            }
            _uiState.update { it.copy(isOffline = false) }

            if (!force && saved != null && repository.isFresh(saved)) {
                updateLinks(online = true)
                return@launch
            }

            _uiState.update { it.copy(isLoading = true, isSlow = false) }
            val slowNotice = launch {
                delay(SLOW_AFTER_MS)
                _uiState.update { it.copy(isSlow = true) }
            }
            val result = repository.refresh()
            slowNotice.cancel()

            result
                .onSuccess { journal ->
                    _uiState.update { it.copy(journal = journal, isLoading = false, isSlow = false, loadFailed = false) }
                }
                .onFailure {
                    // keep what is already on screen
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            isSlow = false,
                            isOffline = !connectivity.isOnline(),
                            loadFailed = state.journal == null,
                            errorMessage = if (state.journal != null) "We couldn't update your journal. Showing the saved one" else null,
                        )
                    }
                }
            updateLinks(online = connectivity.isOnline())
        }
    }

    private suspend fun updateLinks(online: Boolean) {
        val photos = _uiState.value.journal?.photos ?: return
        // a photo that can't be linked shows an icon, it never closes the screen
        val links = runCatching { repository.links(photos, online) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrDefault(photos.associate { it.path to PhotoLink(url = null, onDisk = false) })
        _uiState.update { it.copy(links = links) }
    }

    fun selectCategory(category: String?) = _uiState.update { it.copy(selectedCategory = category) }

    fun openPhoto(photo: JournalPhoto) = _uiState.update { it.copy(openPhoto = photo) }

    fun closePhoto() = _uiState.update { it.copy(openPhoto = null) }

    fun onErrorShown() = _uiState.update { it.copy(errorMessage = null) }

    /** BQ: how long each photo takes and where it came from (memory, disk or network). */
    fun onPhotoLoaded(durationMs: Long, source: String, success: Boolean, size: String) {
        telemetry.record(
            name = TelemetryEvents.JOURNAL_PHOTO_LOAD,
            durationMs = durationMs,
            success = success,
            metadata = mapOf("source" to source, "size" to size),
        )
    }

    private companion object {
        const val SLOW_AFTER_MS = 5_000L
    }
}

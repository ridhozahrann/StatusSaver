package com.statussaver.app.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.statussaver.app.data.SaveResult
import com.statussaver.app.data.StatusItem
import com.statussaver.app.data.StatusRepository
import com.statussaver.app.data.WhatsAppSource
import com.statussaver.app.utils.StorageHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StatusTab(val label: String) {
    PHOTOS("Foto"),
    VIDEOS("Video")
}

data class StatusUiState(
    val selectedSource: WhatsAppSource = WhatsAppSource.WHATSAPP,
    val selectedTab: StatusTab = StatusTab.PHOTOS,
    val hasPermission: Boolean = false,
    val hasAnyPermission: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val photos: List<StatusItem> = emptyList(),
    val videos: List<StatusItem> = emptyList(),
    val savingUris: Set<Uri> = emptySet(),
    val videoDurations: Map<Uri, Long> = emptyMap(),
    val errorMessage: String? = null
)

sealed class UiEvent {
    data class ShowSavedSnackbar(
        val message: String,
        val savedUri: Uri?,
        val isVideo: Boolean
    ) : UiEvent()

    data class ShowErrorSnackbar(val message: String) : UiEvent()
}

class StatusViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = StatusRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(StatusUiState())
    val uiState: StateFlow<StatusUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var loadJob: Job? = null
    private var durationJob: Job? = null

    init {
        val context = getApplication<Application>().applicationContext
        val initialSource = when {
            StorageHelper.hasPersistedReadPermission(context, WhatsAppSource.WHATSAPP) ->
                WhatsAppSource.WHATSAPP
            StorageHelper.hasPersistedReadPermission(context, WhatsAppSource.WHATSAPP_BUSINESS) ->
                WhatsAppSource.WHATSAPP_BUSINESS
            else -> WhatsAppSource.WHATSAPP
        }
        val hasPerm = StorageHelper.hasPersistedReadPermission(context, initialSource)
        val hasAny = StorageHelper.hasAnyPersistedPermission(context)
        _uiState.update {
            it.copy(
                selectedSource = initialSource,
                hasPermission = hasPerm,
                hasAnyPermission = hasAny
            )
        }
        if (hasPerm) {
            refresh(isPullToRefresh = false)
        }
    }

    fun selectSource(source: WhatsAppSource) {
        if (_uiState.value.selectedSource == source) return
        val context = getApplication<Application>().applicationContext
        val hasPerm = StorageHelper.hasPersistedReadPermission(context, source)
        _uiState.update {
            it.copy(
                selectedSource = source,
                hasPermission = hasPerm,
                photos = if (hasPerm) it.photos else emptyList(),
                videos = if (hasPerm) it.videos else emptyList(),
                errorMessage = null
            )
        }
        if (hasPerm) {
            refresh(isPullToRefresh = false)
        }
    }

    fun selectTab(tab: StatusTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun onTreeUriGranted(source: WhatsAppSource, uri: Uri) {
        val context = getApplication<Application>().applicationContext
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
            StorageHelper.saveTreeUri(context, source, uri)
            val hasPerm = StorageHelper.hasPersistedReadPermission(context, source)
            _uiState.update {
                it.copy(
                    selectedSource = source,
                    hasPermission = hasPerm,
                    hasAnyPermission = StorageHelper.hasAnyPersistedPermission(context),
                    errorMessage = null
                )
            }
            if (hasPerm) {
                refresh(isPullToRefresh = false)
            } else {
                viewModelScope.launch {
                    _events.emit(UiEvent.ShowErrorSnackbar("Folder tidak dapat dibaca. Pilih folder .Statuses."))
                }
            }
        } catch (e: SecurityException) {
            viewModelScope.launch {
                _events.emit(
                    UiEvent.ShowErrorSnackbar(
                        e.localizedMessage ?: "Gagal mendapatkan izin persisten folder."
                    )
                )
            }
        }
    }

    fun refresh(isPullToRefresh: Boolean = false) {
        val source = _uiState.value.selectedSource
        val context = getApplication<Application>().applicationContext
        val hasPerm = StorageHelper.hasPersistedReadPermission(context, source)
        if (!hasPerm) {
            _uiState.update {
                it.copy(
                    hasPermission = false,
                    hasAnyPermission = StorageHelper.hasAnyPersistedPermission(context),
                    isLoading = false,
                    isRefreshing = false,
                    photos = emptyList(),
                    videos = emptyList()
                )
            }
            return
        }

        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    hasPermission = true,
                    hasAnyPermission = true,
                    isLoading = !isPullToRefresh && it.photos.isEmpty() && it.videos.isEmpty(),
                    isRefreshing = isPullToRefresh,
                    errorMessage = null
                )
            }

            try {
                val items = repository.loadStatuses(source)
                val photos = items.filter { !it.isVideo }
                val videos = items.filter { it.isVideo }
                val knownDurations = videos.mapNotNull { item ->
                    item.durationMs?.let { item.uri to it }
                }.toMap()

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
                        photos = photos,
                        videos = videos,
                        videoDurations = state.videoDurations + knownDurations
                    )
                }
                prefetchVideoDurations(videos)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = e.localizedMessage ?: "Gagal memuat status."
                    )
                }
            }
        }
    }

    private fun prefetchVideoDurations(videos: List<StatusItem>) {
        durationJob?.cancel()
        val missing = videos.filter { !_uiState.value.videoDurations.containsKey(it.uri) }
        if (missing.isEmpty()) return

        durationJob = viewModelScope.launch {
            // Load durations in small chunks to avoid saturating MediaMetadataRetriever
            missing.chunked(4).forEach { chunk ->
                val resolved = chunk.map { item ->
                    async {
                        val duration = repository.getVideoDuration(item.uri)
                        if (duration != null && duration > 0L) item.uri to duration else null
                    }
                }.awaitAll().filterNotNull().toMap()

                if (resolved.isNotEmpty()) {
                    _uiState.update { state ->
                        state.copy(videoDurations = state.videoDurations + resolved)
                    }
                }
            }
        }
    }

    fun saveItem(item: StatusItem) {
        if (item.uri in _uiState.value.savingUris) return
        viewModelScope.launch {
            _uiState.update { it.copy(savingUris = it.savingUris + item.uri) }
            when (val result = repository.saveStatus(item)) {
                is SaveResult.Saved -> {
                    markItemSaved(item.uri)
                    val message = if (result.alreadyExisted) {
                        "Sudah tersimpan di Galeri"
                    } else {
                        "Tersimpan ke Galeri/StatusSaver"
                    }
                    _events.emit(UiEvent.ShowSavedSnackbar(message, result.uri, item.isVideo))
                }
                is SaveResult.Error -> {
                    _events.emit(UiEvent.ShowErrorSnackbar(result.message))
                }
            }
            _uiState.update { it.copy(savingUris = it.savingUris - item.uri) }
        }
    }

    private fun markItemSaved(uri: Uri) {
        _uiState.update { state ->
            state.copy(
                photos = state.photos.map { if (it.uri == uri) it.copy(isSaved = true) else it },
                videos = state.videos.map { if (it.uri == uri) it.copy(isSaved = true) else it }
            )
        }
    }
}

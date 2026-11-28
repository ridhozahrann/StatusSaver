package com.statussaver.app.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.DocumentsContract
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.statussaver.app.R
import com.statussaver.app.data.SaveResult
import com.statussaver.app.data.StatusItem
import com.statussaver.app.data.StatusRepository
import com.statussaver.app.data.WhatsAppSource
import com.statussaver.app.utils.StorageHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StatusTab(@StringRes val labelRes: Int) {
    PHOTOS(R.string.tab_photos),
    VIDEOS(R.string.tab_videos),
    SAVED(R.string.tab_saved)
}

@Immutable
data class StatusUiState(
    val selectedSource: WhatsAppSource = WhatsAppSource.WHATSAPP,
    val selectedTab: StatusTab = StatusTab.PHOTOS,
    val hasPermission: Boolean = false,
    val hasAnyPermission: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isBatchProcessing: Boolean = false,
    val photos: List<StatusItem> = emptyList(),
    val videos: List<StatusItem> = emptyList(),
    val savedItems: List<StatusItem> = emptyList(),
    val savingUris: Set<Uri> = emptySet(),
    val selectedUris: Set<Uri> = emptySet(),
    val videoDurations: Map<Uri, Long> = emptyMap(),
    @StringRes val errorMessageRes: Int? = null
)

sealed class UiEvent {
    data class ShowSavedSnackbar(
        @StringRes val messageRes: Int,
        val formatArg: Int? = null,
        val savedUri: Uri?,
        val isVideo: Boolean
    ) : UiEvent()

    data class ShowMessageSnackbar(
        @StringRes val messageRes: Int,
        val formatArg: Any? = null
    ) : UiEvent()
}

class StatusViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = StatusRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(StatusUiState())
    val uiState: StateFlow<StatusUiState> = _uiState.asStateFlow()

    // Buffered flow prevents suspend deadlock during rapid Quick Save taps (B1)
    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val sourceCache = mutableMapOf<WhatsAppSource, Pair<List<StatusItem>, List<StatusItem>>>()
    private val inFlightDurations = mutableSetOf<Uri>()

    private var loadJob: Job? = null
    private var lastRefreshElapsedMs: Long = 0L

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
        refresh(isPullToRefresh = false)
    }

    fun selectSource(source: WhatsAppSource) {
        if (_uiState.value.selectedSource == source) return
        val context = getApplication<Application>().applicationContext
        val hasPerm = StorageHelper.hasPersistedReadPermission(context, source)
        val cached = if (hasPerm) sourceCache[source] else null

        _uiState.update {
            it.copy(
                selectedSource = source,
                hasPermission = hasPerm,
                selectedUris = emptySet(),
                photos = cached?.first ?: emptyList(),
                videos = cached?.second ?: emptyList(),
                isLoading = hasPerm && cached == null,
                errorMessageRes = null
            )
        }
        if (hasPerm) {
            refresh(isPullToRefresh = false)
        }
    }

    fun selectTab(tab: StatusTab) {
        if (_uiState.value.selectedTab == tab) return
        _uiState.update {
            it.copy(
                selectedTab = tab,
                selectedUris = emptySet()
            )
        }
    }

    fun onAppResumed() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRefreshElapsedMs >= RESUME_REFRESH_DEBOUNCE_MS) {
            refresh(isPullToRefresh = false, silent = true)
        }
    }

    fun onTreeUriGranted(source: WhatsAppSource, uri: Uri) {
        val context = getApplication<Application>().applicationContext
        val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()

        if (!StorageHelper.isValidStatusTreeDocumentId(docId, source)) {
            _events.tryEmit(
                UiEvent.ShowMessageSnackbar(
                    messageRes = R.string.msg_invalid_folder,
                    formatArg = context.getString(source.labelRes)
                )
            )
            return
        }

        try {
            val previousUri = StorageHelper.getSavedTreeUri(context, source)
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
            StorageHelper.saveTreeUri(context, source, uri)
            if (previousUri != null && previousUri != uri) {
                StorageHelper.releasePersistedReadPermissionIfUnused(context, previousUri, source)
            }

            val hasPerm = StorageHelper.hasPersistedReadPermission(context, source)
            _uiState.update {
                it.copy(
                    selectedSource = source,
                    hasPermission = hasPerm,
                    hasAnyPermission = StorageHelper.hasAnyPersistedPermission(context),
                    selectedUris = emptySet(),
                    errorMessageRes = null
                )
            }
            if (hasPerm) {
                refresh(isPullToRefresh = false)
            } else {
                _events.tryEmit(UiEvent.ShowMessageSnackbar(R.string.msg_unreadable_folder))
            }
        } catch (_: SecurityException) {
            _events.tryEmit(UiEvent.ShowMessageSnackbar(R.string.msg_persist_error))
        }
    }

    fun refresh(isPullToRefresh: Boolean = false, silent: Boolean = false) {
        val source = _uiState.value.selectedSource
        val context = getApplication<Application>().applicationContext
        val hasPerm = StorageHelper.hasPersistedReadPermission(context, source)
        val hasAny = StorageHelper.hasAnyPersistedPermission(context)

        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            lastRefreshElapsedMs = SystemClock.elapsedRealtime()
            _uiState.update {
                it.copy(
                    hasPermission = hasPerm,
                    hasAnyPermission = hasAny,
                    isLoading = !silent && !isPullToRefresh && hasPerm &&
                        it.photos.isEmpty() && it.videos.isEmpty(),
                    isRefreshing = isPullToRefresh,
                    photos = if (hasPerm) it.photos else emptyList(),
                    videos = if (hasPerm) it.videos else emptyList(),
                    errorMessageRes = null
                )
            }

            try {
                val saved = repository.loadSavedStatuses()
                if (!hasPerm) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            savedItems = saved
                        )
                    }
                    return@launch
                }

                val items = repository.loadStatuses(source)
                val photos = items.filter { !it.isVideo }
                val videos = items.filter { it.isVideo }
                sourceCache[source] = photos to videos

                val knownDurations = videos.mapNotNull { item ->
                    item.durationMs?.let { item.uri to it }
                }.toMap()

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
                        photos = photos,
                        videos = videos,
                        savedItems = saved,
                        videoDurations = state.videoDurations + knownDurations
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessageRes = R.string.msg_load_error
                    )
                }
            }
        }
    }

    fun requestVideoDuration(uri: Uri) {
        val state = _uiState.value
        if (state.videoDurations.containsKey(uri) || !inFlightDurations.add(uri)) return

        viewModelScope.launch {
            try {
                val duration = repository.getVideoDuration(uri)
                if (duration != null && duration > 0L) {
                    _uiState.update { current ->
                        current.copy(videoDurations = current.videoDurations + (uri to duration))
                    }
                }
            } finally {
                inFlightDurations.remove(uri)
            }
        }
    }

    fun saveItem(item: StatusItem) {
        if (item.uri in _uiState.value.savingUris) return
        viewModelScope.launch {
            _uiState.update { it.copy(savingUris = it.savingUris + item.uri) }
            val result = try {
                repository.saveStatus(item)
            } finally {
                _uiState.update { it.copy(savingUris = it.savingUris - item.uri) }
            }

            when (result) {
                is SaveResult.Saved -> {
                    markNamesSaved(setOf(item.name))
                    if (!result.alreadyExisted) {
                        reloadSavedListOnly()
                    }
                    val messageRes = if (result.alreadyExisted) {
                        R.string.msg_already_saved
                    } else {
                        R.string.msg_saved_gallery
                    }
                    _events.tryEmit(
                        UiEvent.ShowSavedSnackbar(
                            messageRes = messageRes,
                            savedUri = result.uri,
                            isVideo = item.isVideo
                        )
                    )
                }
                SaveResult.Error -> {
                    _events.tryEmit(UiEvent.ShowMessageSnackbar(R.string.msg_save_error))
                }
            }
        }
    }

    fun toggleSelection(uri: Uri) {
        _uiState.update { state ->
            state.copy(selectedUris = StatusStateLogic.toggleSelection(state.selectedUris, uri))
        }
    }

    fun selectAllInCurrentTab() {
        _uiState.update { state ->
            val currentItems = currentTabItems(state)
            val allKeys = currentItems.map { it.uri }
            state.copy(selectedUris = StatusStateLogic.selectAllOrClear(state.selectedUris, allKeys))
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedUris = emptySet()) }
    }

    fun saveSelectedItems() {
        val state = _uiState.value
        if (state.isBatchProcessing || state.selectedUris.isEmpty()) return
        val targets = currentTabItems(state).filter { it.uri in state.selectedUris }
        if (targets.isEmpty()) return

        viewModelScope.launch {
            val targetUris = targets.map { it.uri }.toSet()
            _uiState.update {
                it.copy(
                    isBatchProcessing = true,
                    savingUris = it.savingUris + targetUris
                )
            }

            var newlySaved = 0
            var alreadyExisted = 0
            var failed = 0
            var lastSavedUri: Uri? = null
            var lastIsVideo = false
            val savedNames = mutableSetOf<String>()

            try {
                for (item in targets) {
                    when (val result = repository.saveStatus(item)) {
                        is SaveResult.Saved -> {
                            savedNames.add(item.name)
                            if (result.alreadyExisted) {
                                alreadyExisted++
                            } else {
                                newlySaved++
                            }
                            lastSavedUri = result.uri ?: lastSavedUri
                            lastIsVideo = item.isVideo
                        }
                        SaveResult.Error -> failed++
                    }
                }
            } finally {
                _uiState.update {
                    it.copy(
                        isBatchProcessing = false,
                        savingUris = it.savingUris - targetUris,
                        selectedUris = emptySet()
                    )
                }
            }

            if (savedNames.isNotEmpty()) {
                markNamesSaved(savedNames)
                reloadSavedListOnly()
            }

            when {
                newlySaved > 0 -> {
                    _events.tryEmit(
                        UiEvent.ShowSavedSnackbar(
                            messageRes = R.string.msg_batch_saved,
                            formatArg = newlySaved,
                            savedUri = lastSavedUri,
                            isVideo = lastIsVideo
                        )
                    )
                }
                alreadyExisted > 0 && failed == 0 -> {
                    _events.tryEmit(UiEvent.ShowMessageSnackbar(R.string.msg_batch_already_saved))
                }
                else -> {
                    _events.tryEmit(UiEvent.ShowMessageSnackbar(R.string.msg_save_error))
                }
            }
        }
    }

    fun deleteSelectedSavedItems() {
        val state = _uiState.value
        if (state.isBatchProcessing || state.selectedUris.isEmpty()) return
        val targets = state.savedItems.filter { it.uri in state.selectedUris }
        deleteSavedItems(targets)
    }

    fun deleteSavedItems(targets: List<StatusItem>) {
        if (targets.isEmpty() || _uiState.value.isBatchProcessing) return

        viewModelScope.launch {
            _uiState.update { it.copy(isBatchProcessing = true) }
            val deletedCount = try {
                repository.deleteSavedStatuses(targets)
            } finally {
                _uiState.update {
                    it.copy(
                        isBatchProcessing = false,
                        selectedUris = emptySet()
                    )
                }
            }

            if (deletedCount > 0) {
                val context = getApplication<Application>().applicationContext
                val savedNames = StorageHelper.getSavedFileNames(context)
                val updatedSaved = repository.loadSavedStatuses()

                _uiState.update { state ->
                    val updatedPhotos = state.photos.map { it.copy(isSaved = it.name in savedNames) }
                    val updatedVideos = state.videos.map { it.copy(isSaved = it.name in savedNames) }
                    sourceCache[state.selectedSource] = updatedPhotos to updatedVideos
                    state.copy(
                        photos = updatedPhotos,
                        videos = updatedVideos,
                        savedItems = updatedSaved
                    )
                }
                _events.tryEmit(
                    UiEvent.ShowMessageSnackbar(
                        messageRes = R.string.msg_deleted_items,
                        formatArg = deletedCount
                    )
                )
            } else {
                _events.tryEmit(UiEvent.ShowMessageSnackbar(R.string.msg_delete_error))
            }
        }
    }

    private fun currentTabItems(state: StatusUiState): List<StatusItem> {
        return when (state.selectedTab) {
            StatusTab.PHOTOS -> state.photos
            StatusTab.VIDEOS -> state.videos
            StatusTab.SAVED -> state.savedItems
        }
    }

    private fun markNamesSaved(names: Set<String>) {
        _uiState.update { state ->
            val updatedPhotos = state.photos.map {
                if (it.name in names) it.copy(isSaved = true) else it
            }
            val updatedVideos = state.videos.map {
                if (it.name in names) it.copy(isSaved = true) else it
            }
            sourceCache[state.selectedSource] = updatedPhotos to updatedVideos
            state.copy(photos = updatedPhotos, videos = updatedVideos)
        }
    }

    private suspend fun reloadSavedListOnly() {
        val updatedSaved = repository.loadSavedStatuses()
        _uiState.update { it.copy(savedItems = updatedSaved) }
    }

    private companion object {
        const val RESUME_REFRESH_DEBOUNCE_MS = 1_500L
    }
}

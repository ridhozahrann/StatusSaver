package com.statussaver.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.statussaver.app.data.StatusItem
import com.statussaver.app.data.WhatsAppSource
import com.statussaver.app.ui.PreviewCollection
import com.statussaver.app.ui.PreviewScreen
import com.statussaver.app.ui.StatusGridScreen
import com.statussaver.app.ui.StatusViewModel
import com.statussaver.app.ui.UiEvent
import com.statussaver.app.ui.theme.StatusSaverTheme
import com.statussaver.app.utils.StorageHelper

private class OpenStatusTreeContract : ActivityResultContracts.OpenDocumentTree() {
    override fun createIntent(context: Context, input: Uri?): Intent {
        return super.createIntent(context, input).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && input != null) {
                putExtra(DocumentsContract.EXTRA_INITIAL_URI, input)
            }
        }
    }
}

private data class PreviewSession(
    val collection: PreviewCollection,
    val initialIndex: Int
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            StatusSaverTheme {
                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current
                val statusViewModel: StatusViewModel = viewModel()
                val uiState by statusViewModel.uiState.collectAsStateWithLifecycle()

                val gridSnackbarHostState = remember { SnackbarHostState() }
                val previewSnackbarHostState = remember { SnackbarHostState() }

                // Survives process death while SAF document picker is open (B7)
                var pendingSourceName by rememberSaveable {
                    mutableStateOf(uiState.selectedSource.name)
                }
                var pendingItemToSave by remember { mutableStateOf<StatusItem?>(null) }
                var pendingBatchSave by remember { mutableStateOf(false) }
                var previewSession by remember { mutableStateOf<PreviewSession?>(null) }

                val treeLauncher = rememberLauncherForActivityResult(
                    contract = OpenStatusTreeContract()
                ) { uri ->
                    if (uri != null) {
                        val targetSource = runCatching {
                            WhatsAppSource.valueOf(pendingSourceName)
                        }.getOrDefault(WhatsAppSource.WHATSAPP)
                        statusViewModel.onTreeUriGranted(targetSource, uri)
                    }
                }

                val writePermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    val pending = pendingItemToSave
                    val shouldBatch = pendingBatchSave
                    pendingItemToSave = null
                    pendingBatchSave = false
                    if (granted) {
                        when {
                            pending != null -> statusViewModel.saveItem(pending)
                            shouldBatch -> statusViewModel.saveSelectedItems()
                        }
                    }
                }

                val requestFolderAccess: (WhatsAppSource) -> Unit = { source ->
                    pendingSourceName = source.name
                    treeLauncher.launch(StorageHelper.buildInitialStatusesUri(source))
                }

                val saveStatusWithPermissionCheck: (StatusItem) -> Unit = { item ->
                    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.WRITE_EXTERNAL_STORAGE
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        pendingItemToSave = item
                        pendingBatchSave = false
                        writePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        statusViewModel.saveItem(item)
                    }
                }

                val saveSelectedWithPermissionCheck: () -> Unit = {
                    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.WRITE_EXTERNAL_STORAGE
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        pendingItemToSave = null
                        pendingBatchSave = true
                        writePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        statusViewModel.saveSelectedItems()
                    }
                }

                // Auto-refresh statuses & saved flags when returning from WhatsApp or Gallery (B6, B9)
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            statusViewModel.onAppResumed()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                LaunchedEffect(Unit) {
                    statusViewModel.events.collect { event ->
                        val activeHost = if (previewSession != null) {
                            previewSnackbarHostState
                        } else {
                            gridSnackbarHostState
                        }
                        activeHost.currentSnackbarData?.dismiss()

                        when (event) {
                            is UiEvent.ShowSavedSnackbar -> {
                                val message = if (event.formatArg != null) {
                                    context.getString(event.messageRes, event.formatArg)
                                } else {
                                    context.getString(event.messageRes)
                                }
                                val actionLabel = if (event.savedUri != null || Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    context.getString(R.string.action_open_gallery)
                                } else {
                                    null
                                }
                                val result = activeHost.showSnackbar(
                                    message = message,
                                    actionLabel = actionLabel,
                                    duration = SnackbarDuration.Short
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    StorageHelper.openInGallery(
                                        context = context,
                                        savedUri = event.savedUri,
                                        isVideo = event.isVideo
                                    )
                                }
                            }

                            is UiEvent.ShowMessageSnackbar -> {
                                val message = if (event.formatArg != null) {
                                    context.getString(event.messageRes, event.formatArg)
                                } else {
                                    context.getString(event.messageRes)
                                }
                                activeHost.showSnackbar(
                                    message = message,
                                    duration = SnackbarDuration.Short
                                )
                            }
                        }
                    }
                }

                val currentPreview = previewSession
                if (currentPreview != null) {
                    val previewItems = when (currentPreview.collection) {
                        PreviewCollection.PHOTOS -> uiState.photos
                        PreviewCollection.VIDEOS -> uiState.videos
                        PreviewCollection.SAVED -> uiState.filteredSavedItems
                    }
                    PreviewScreen(
                        items = previewItems,
                        initialIndex = currentPreview.initialIndex,
                        savingUris = uiState.savingUris,
                        defaultMuted = uiState.muteVideoByDefault,
                        videoDurations = uiState.videoDurations,
                        snackbarHostState = previewSnackbarHostState,
                        onRequestVideoDuration = statusViewModel::requestVideoDuration,
                        onSave = saveStatusWithPermissionCheck,
                        onDelete = { item -> statusViewModel.deleteSavedItems(listOf(item)) },
                        onShare = { item ->
                            StorageHelper.shareStatus(
                                context = context,
                                item = item,
                                chooserTitle = context.getString(R.string.msg_share_chooser)
                            )
                        },
                        onBack = { previewSession = null }
                    )
                } else {
                    StatusGridScreen(
                        uiState = uiState,
                        snackbarHostState = gridSnackbarHostState,
                        onSelectDestination = statusViewModel::selectDestination,
                        onSelectSource = statusViewModel::selectSource,
                        onSelectTab = statusViewModel::selectTab,
                        onSelectSavedFilter = statusViewModel::selectSavedFilter,
                        onSelectSavedSort = statusViewModel::selectSavedSort,
                        onSelectGridColumns = statusViewModel::setGridColumns,
                        onSetMuteVideoByDefault = statusViewModel::setMuteVideoByDefault,
                        onRequestPermission = requestFolderAccess,
                        onRefresh = { isPull -> statusViewModel.refresh(isPullToRefresh = isPull) },
                        onQuickSave = saveStatusWithPermissionCheck,
                        onToggleSelect = statusViewModel::toggleSelection,
                        onSelectAll = statusViewModel::selectAllInCurrentTab,
                        onClearSelection = statusViewModel::clearSelection,
                        onSaveSelected = saveSelectedWithPermissionCheck,
                        onDeleteSelected = statusViewModel::deleteSelectedSavedItems,
                        onRequestVideoDuration = statusViewModel::requestVideoDuration,
                        onLaunchDirectChat = { countryCode, rawPhone, normalizedPhone, message, targetSource ->
                            val opened = StorageHelper.openDirectWhatsAppChat(
                                context = context,
                                normalizedPhone = normalizedPhone,
                                message = message,
                                targetSource = targetSource
                            )
                            if (opened) {
                                statusViewModel.recordDirectChat(
                                    countryCode = countryCode,
                                    rawPhone = rawPhone,
                                    normalizedPhone = normalizedPhone
                                )
                            } else {
                                statusViewModel.showMessage(R.string.msg_whatsapp_not_found)
                            }
                        },
                        onRemoveDirectChatHistory = statusViewModel::removeDirectChatHistory,
                        onClearDirectChatHistory = statusViewModel::clearDirectChatHistory,
                        onShowMessage = { messageRes -> statusViewModel.showMessage(messageRes) },
                        onOpenPreview = { collection, index ->
                            previewSession = PreviewSession(
                                collection = collection,
                                initialIndex = index
                            )
                        }
                    )
                }
            }
        }
    }
}

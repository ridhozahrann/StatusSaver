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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.statussaver.app.data.StatusItem
import com.statussaver.app.data.WhatsAppSource
import com.statussaver.app.ui.PermissionScreen
import com.statussaver.app.ui.PreviewScreen
import com.statussaver.app.ui.StatusGridScreen
import com.statussaver.app.ui.StatusTab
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
    val tab: StatusTab,
    val initialIndex: Int
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            StatusSaverTheme {
                val context = LocalContext.current
                val statusViewModel: StatusViewModel = viewModel()
                val uiState by statusViewModel.uiState.collectAsStateWithLifecycle()

                val gridSnackbarHostState = remember { SnackbarHostState() }
                val previewSnackbarHostState = remember { SnackbarHostState() }

                var pendingSourceForSaf by remember { mutableStateOf(uiState.selectedSource) }
                var pendingItemToSave by remember { mutableStateOf<StatusItem?>(null) }
                var previewSession by remember { mutableStateOf<PreviewSession?>(null) }

                val treeLauncher = rememberLauncherForActivityResult(
                    contract = OpenStatusTreeContract()
                ) { uri ->
                    if (uri != null) {
                        statusViewModel.onTreeUriGranted(pendingSourceForSaf, uri)
                    }
                }

                val writePermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    val pending = pendingItemToSave
                    pendingItemToSave = null
                    if (granted && pending != null) {
                        statusViewModel.saveItem(pending)
                    }
                }

                val requestFolderAccess: (WhatsAppSource) -> Unit = { source ->
                    pendingSourceForSaf = source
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
                        writePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        statusViewModel.saveItem(item)
                    }
                }

                LaunchedEffect(Unit) {
                    statusViewModel.events.collect { event ->
                        val activeHost = if (previewSession != null) {
                            previewSnackbarHostState
                        } else {
                            gridSnackbarHostState
                        }
                        when (event) {
                            is UiEvent.ShowSavedSnackbar -> {
                                val result = activeHost.showSnackbar(
                                    message = event.message,
                                    actionLabel = "Buka Galeri",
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
                            is UiEvent.ShowErrorSnackbar -> {
                                activeHost.showSnackbar(
                                    message = event.message,
                                    duration = SnackbarDuration.Short
                                )
                            }
                        }
                    }
                }

                val currentPreview = previewSession
                when {
                    currentPreview != null -> {
                        val previewItems = when (currentPreview.tab) {
                            StatusTab.PHOTOS -> uiState.photos
                            StatusTab.VIDEOS -> uiState.videos
                        }
                        PreviewScreen(
                            items = previewItems,
                            initialIndex = currentPreview.initialIndex,
                            savingUris = uiState.savingUris,
                            snackbarHostState = previewSnackbarHostState,
                            onSave = saveStatusWithPermissionCheck,
                            onShare = { item -> StorageHelper.shareStatus(context, item) },
                            onBack = { previewSession = null }
                        )
                    }

                    !uiState.hasAnyPermission -> {
                        PermissionScreen(
                            selectedSource = uiState.selectedSource,
                            onSelectSource = statusViewModel::selectSource,
                            onRequestPermission = requestFolderAccess,
                            snackbarHostState = gridSnackbarHostState
                        )
                    }

                    else -> {
                        StatusGridScreen(
                            uiState = uiState,
                            snackbarHostState = gridSnackbarHostState,
                            onSelectSource = statusViewModel::selectSource,
                            onSelectTab = statusViewModel::selectTab,
                            onRequestPermission = requestFolderAccess,
                            onRefresh = statusViewModel::refresh,
                            onQuickSave = saveStatusWithPermissionCheck,
                            onOpenPreview = { index ->
                                previewSession = PreviewSession(
                                    tab = uiState.selectedTab,
                                    initialIndex = index
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.backup.BackupSnapshotInfo
import com.example.data.local.ContenuAvecMeta
import com.example.ui.components.PinToWorshipDialog
import com.example.ui.screens.BackupManagementDialog
import com.example.ui.screens.BackupRestorePreviewDialog
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NewsDetailScreen
import com.example.ui.screens.NewsListScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.screens.WorshipScreen
import com.example.ui.theme.ThemeSlot
import com.example.ui.theme.YimbilaTheme

enum class AppTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val themeSlot: ThemeSlot,
) {
    HOME("home", R.string.nav_home, Icons.Rounded.MusicNote, Icons.Outlined.MusicNote, ThemeSlot.HOME),
    CATEGORIES("categories", R.string.nav_categories, Icons.Rounded.Category, Icons.Outlined.Category, ThemeSlot.CATEGORIES),
    WORSHIP("worship", R.string.nav_worship, Icons.Rounded.QueueMusic, Icons.Outlined.QueueMusic, ThemeSlot.WORSHIP),
    LIBRARY("library", R.string.nav_library, Icons.Rounded.LibraryBooks, Icons.Outlined.LibraryBooks, ThemeSlot.LIBRARY),
}

@Composable
fun YimbilaApp(
    viewModel: MainViewModel,
    isDarkTheme: Boolean,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var activeReaderId by rememberSaveable { mutableStateOf<String?>(null) }
    var activeQueueListeId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showNewsList by rememberSaveable { mutableStateOf(false) }
    var activeAnnonceId by rememberSaveable { mutableStateOf<String?>(null) }
    var pinTarget by remember { mutableStateOf<ContenuAvecMeta?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val homeListState = rememberLazyListState()
    val categoriesListState = rememberLazyListState()
    val worshipListState = rememberLazyListState()
    val libraryListState = rememberLazyListState()
    val backupState by viewModel.backupState.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val openTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            viewModel.onBackupFolderSelected(uri)
        }
    }

    val importDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importBackupFromUri(uri)
        }
    }

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            viewModel.completeStandaloneExport(uri)
        } else {
            viewModel.cancelStandaloneExport()
        }
    }

    LaunchedEffect(backupState.pendingStandaloneExportFileName) {
        val fileName = backupState.pendingStandaloneExportFileName
        if (fileName != null) {
            createDocLauncher.launch(fileName)
        }
    }

    val shareSnapshot: (BackupSnapshotInfo) -> Unit = { snapshot ->
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, Uri.parse(snapshot.documentUriString))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Partager la sauvegarde JSON")
        runCatching { context.startActivity(chooser) }
    }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val openHymn: (ContenuAvecMeta) -> Unit = { contenu ->
        activeQueueListeId = null
        activeReaderId = contenu.id
        viewModel.markContenuOpened(contenu.id, contenu.livreId)
    }

    val openWorshipQueue: (Long, String) -> Unit = { listeId, startContenuId ->
        activeQueueListeId = listeId
        activeReaderId = startContenuId
        viewModel.markContenuOpened(startContenuId)
    }

    val cachedReaderContenu = remember(activeReaderId, state.allGlobalContenus, state.allContenus, state.favorites) {
        activeReaderId?.let { id ->
            state.allGlobalContenus.firstOrNull { it.id == id }
                ?: state.allContenus.firstOrNull { it.id == id }
                ?: state.favorites.firstOrNull { it.id == id }
        }
    }
    val fallbackReaderId = if (activeReaderId != null && cachedReaderContenu == null) activeReaderId else null
    val directContenuFlow = remember(fallbackReaderId) {
        fallbackReaderId?.let { viewModel.observeContenuById(it) }
    }
    val directContenu = directContenuFlow?.collectAsStateWithLifecycle(initialValue = null)?.value

    val readerContenu = cachedReaderContenu ?: directContenu

    val activeAnnonce = activeAnnonceId?.let { id ->
        state.allAnnonces.firstOrNull { it.id == id }
    }

    val activeSlot = if (readerContenu != null) ThemeSlot.READER else currentTab.themeSlot
    val activePreset = state.preferences.themeFor(activeSlot)

    YimbilaTheme(
        darkTheme = isDarkTheme,
        themePreset = activePreset,
        readingFont = state.preferences.readingFont,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (activeAnnonceId != null) {
                NewsDetailScreen(
                    annonce = activeAnnonce,
                    onBack = { activeAnnonceId = null },
                    onMarkRead = viewModel::markAnnonceAsRead,
                )
            } else if (showNewsList) {
                NewsListScreen(
                    annonces = state.allAnnonces,
                    onBack = { showNewsList = false },
                    onOpenAnnonce = { annonce -> activeAnnonceId = annonce.id },
                )
            } else if (readerContenu != null) {
                val queueIds: List<String> = activeQueueListeId?.let { lid ->
                    state.listeItemsMap[lid]?.map { it.contenuId }
                } ?: state.allGlobalContenus
                    .filter { it.livreId == readerContenu.livreId }
                    .map { it.id }

                val currentIdx = queueIds.indexOf(readerContenu.id)
                val prevId = if (currentIdx > 0) queueIds[currentIdx - 1] else null
                val nextId = if (currentIdx >= 0 && currentIdx < queueIds.lastIndex) queueIds[currentIdx + 1] else null
                val progressLabel = if (activeQueueListeId != null && currentIdx >= 0) {
                    stringResource(R.string.reader_worship_progress, currentIdx + 1, queueIds.size)
                } else {
                    null
                }

                ReaderScreen(
                    contenu = readerContenu,
                    preferences = state.preferences,
                    isDarkTheme = isDarkTheme,
                    queuePositionLabel = progressLabel,
                    hasPrev = prevId != null,
                    hasNext = nextId != null,
                    snackbarHostState = snackbarHostState,
                    onBack = { activeReaderId = null },
                    onPrev = {
                        prevId?.let {
                            activeReaderId = it
                            viewModel.markContenuOpened(it, readerContenu.livreId)
                        }
                    },
                    onNext = {
                        nextId?.let {
                            activeReaderId = it
                            viewModel.markContenuOpened(it, readerContenu.livreId)
                        }
                    },
                    onToggleFavorite = { viewModel.toggleFavorite(readerContenu) },
                    onPinToWorship = { pinTarget = readerContenu },
                    onToggleWakeLock = { viewModel.setKeepScreenOn(!state.preferences.keepScreenOn) },
                    onToggleDarkMode = { viewModel.toggleDarkModeQuick(isDarkTheme) },
                    onAdjustFontSize = { delta -> viewModel.adjustFontSize(delta) },
                    onSetFontSizeSp = { size -> viewModel.setFontSizeSp(size) },
                    onSetReadingFont = { font -> viewModel.setReadingFont(font) },
                    onSetReaderTheme = { preset -> viewModel.setTabTheme(ThemeSlot.READER, preset) },
                    onSetThemeMode = { mode -> viewModel.setThemeMode(mode) },
                    onSetKeepScreenOn = { enabled -> viewModel.setKeepScreenOn(enabled) },
                    onFeedback = { msg -> viewModel.showFeedback(msg) },
                )
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 840.dp

                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useNavRail) {
                                NavigationBar(
                                    windowInsets = WindowInsets.navigationBars,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                ) {
                                    AppTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        val labelRes = if (tab == AppTab.CATEGORIES && state.activeLivre?.type == "reglement") {
                                            R.string.nav_summary
                                        } else {
                                            tab.labelRes
                                        }
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(labelRes),
                                                )
                                            },
                                            label = { Text(stringResource(labelRes)) },
                                            modifier = Modifier.testTag("nav_${tab.route}"),
                                        )
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            if (useNavRail) {
                                NavigationRail(
                                    modifier = Modifier.fillMaxHeight(),
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                ) {
                                    AppTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        val labelRes = if (tab == AppTab.CATEGORIES && state.activeLivre?.type == "reglement") {
                                            R.string.nav_summary
                                        } else {
                                            tab.labelRes
                                        }
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(labelRes),
                                                )
                                            },
                                            label = { Text(stringResource(labelRes)) },
                                            modifier = Modifier.testTag("rail_${tab.route}"),
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                when (currentTab) {
                                    AppTab.HOME -> HomeScreen(
                                        state = state,
                                        onSearchQueryChange = viewModel::updateSearchQuery,
                                        onSetSortOrder = viewModel::setSearchSortOrder,
                                        onOpenHymn = openHymn,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onPinToWorship = { pinTarget = it },
                                        onOpenLibrary = { currentTab = AppTab.LIBRARY },
                                        onOpenNewsList = { showNewsList = true },
                                        onOpenNewsDetail = { annonceId -> activeAnnonceId = annonceId },
                                        onSelectAllHymnals = { viewModel.setHomeAllHymnals(true) },
                                        onSelectHymnal = viewModel::selectHomeHymnal,
                                        listState = homeListState,
                                    )

                                    AppTab.CATEGORIES -> CategoriesScreen(
                                        state = state,
                                        onOpenHymn = openHymn,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onPinToWorship = { pinTarget = it },
                                        listState = categoriesListState,
                                    )

                                    AppTab.WORSHIP -> WorshipScreen(
                                        state = state,
                                        onOpenHymn = openHymn,
                                        onOpenWorshipQueue = openWorshipQueue,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onPinToWorship = { pinTarget = it },
                                        onCreateListe = { nom, date -> viewModel.createListeCulte(nom, date) },
                                        onDeleteListe = viewModel::deleteListeCulte,
                                        onRemoveItem = viewModel::removeItemFromListe,
                                        onMoveItem = viewModel::moveListeItem,
                                        onAddHymnToListe = viewModel::pinContenuToListe,
                                        listState = worshipListState,
                                    )

                                    AppTab.LIBRARY -> LibraryScreen(
                                        state = state,
                                        isDarkTheme = isDarkTheme,
                                        onSelectLivre = viewModel::setActiveLivre,
                                        onResumeDocument = { livre ->
                                            viewModel.setActiveLivre(livre.id)
                                            val lastId = state.preferences.lastReadByLivre[livre.id]
                                            val target = lastId?.let { id ->
                                                state.allGlobalContenus.firstOrNull { it.id == id }
                                            } ?: state.allGlobalContenus.firstOrNull { it.livreId == livre.id }
                                            if (target != null) {
                                                openHymn(target)
                                            }
                                        },
                                        onOpenSummary = { livreId ->
                                            viewModel.setActiveLivre(livreId)
                                            currentTab = AppTab.CATEGORIES
                                        },
                                        onLoadDraftForEdit = viewModel::loadCustomDocumentDraft,
                                        onSaveCustomDocument = { draft, exportAfterSave ->
                                            viewModel.saveCustomDocument(draft, exportAfterSave)
                                        },
                                        onDeleteCustomDocument = viewModel::deleteCustomDocument,
                                        onSetThemeMode = viewModel::setThemeMode,
                                        onSetTabTheme = viewModel::setTabTheme,
                                        onSetAllTabThemes = viewModel::setAllTabThemes,
                                        onSetReadingFont = viewModel::setReadingFont,
                                        onSetFontSizeSp = viewModel::setFontSizeSp,
                                        onSetKeepScreenOn = viewModel::setKeepScreenOn,
                                        backupState = backupState,
                                        onChooseBackupFolder = { openTreeLauncher.launch(null) },
                                        onBackupNow = viewModel::performBackupNow,
                                        onToggleAutoBackup = viewModel::setAutoBackupEnabled,
                                        onImportBackup = {
                                            importDocLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                        },
                                        onOpenBackupManagement = viewModel::openBackupManagement,
                                        onExportDocument = viewModel::exportSingleDocument,
                                        syncState = syncState,
                                        onSyncNow = viewModel::syncNow,
                                        onToggleWifiOnly = viewModel::setSyncWifiOnly,
                                        listState = libraryListState,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        pinTarget?.let { target ->
            PinToWorshipDialog(
                contenu = target,
                listes = state.listesCulte,
                onDismiss = { pinTarget = null },
                onPinExisting = { listeId, note ->
                    viewModel.pinContenuToListe(listeId, target, note)
                    pinTarget = null
                },
                onCreateAndPin = { nom, date, note ->
                    viewModel.createListeAndPin(nom, date, target, note)
                    pinTarget = null
                },
            )
        }

        if (backupState.showManagementDialog) {
            BackupManagementDialog(
                backupState = backupState,
                onDismiss = viewModel::closeBackupManagement,
                onChooseFolder = { openTreeLauncher.launch(null) },
                onDisconnectFolder = viewModel::disconnectBackupFolder,
                onBackupNow = viewModel::performBackupNow,
                onExportAllCustomDocs = viewModel::exportAllCustomDocuments,
                onImportBackup = {
                    importDocLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                onRestoreSnapshot = viewModel::requestRestoreSnapshot,
                onShareSnapshot = shareSnapshot,
                onDeleteSnapshot = viewModel::deleteBackupSnapshot,
            )
        }

        val restorePreview = backupState.restorePreview
        if (restorePreview != null) {
            BackupRestorePreviewDialog(
                preview = restorePreview,
                isBusy = backupState.isBusy,
                onDismiss = viewModel::dismissBackupRestorePreview,
                onConfirm = viewModel::confirmBackupRestore,
            )
        }

        val validationError = backupState.validationErrorFr
        if (validationError != null) {
            AlertDialog(
                onDismissRequest = viewModel::dismissBackupValidationError,
                title = { Text(stringResource(R.string.backup_error_title)) },
                text = { Text(validationError) },
                confirmButton = {
                    Button(
                        onClick = viewModel::dismissBackupValidationError,
                        modifier = Modifier.testTag("backup_error_ok_button"),
                    ) {
                        Text(stringResource(R.string.backup_error_ok))
                    }
                },
            )
        }
    }
}

package com.example.data.backup

import android.content.Context
import android.net.Uri
import com.example.data.HymnalRepository
import com.example.data.local.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val AUTO_BACKUP_DEBOUNCE_MS = 2000L

/**
 * Orchestrateur principal du système de stockage et de sauvegarde hors-ligne :
 * - Sauvegarde automatique avec temporisation (debounce) sérialisée par Mutex
 * - Sauvegarde manuelle et export d'ouvrages individuels (dossier SAF ou CreateDocument)
 * - Validation stricte, aperçu comparatif et restauration (fusionner ou remplacer avec snapshot de sécurité)
 */
class OfflineBackupManager(
    @Suppress("UNUSED_PARAMETER") private val context: Context,
    private val repository: HymnalRepository,
    private val preferencesRepository: PreferencesRepository,
    private val storage: SafBackupStorage,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val backupMutex = Mutex()
    private var debounceJob: Job? = null

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    suspend fun refreshState() {
        val config = preferencesRepository.getBackupConfig()
        val modifiedIds = preferencesRepository.getModifiedBundledIds()
        val counts = repository.computeCurrentCounts(modifiedIds)
        val customDocs = repository.getCustomLivresSummary()

        val folderUri = config.folderUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
        val accessible = if (folderUri != null) {
            storage.verifyFolderAccessible(folderUri)
        } else {
            false
        }

        val resolvedStatus = when {
            folderUri == null -> BackupStatus.NO_FOLDER
            !accessible -> BackupStatus.FOLDER_UNAVAILABLE
            config.lastBackupStatus == BackupStatus.NO_FOLDER ||
                config.lastBackupStatus == BackupStatus.FOLDER_UNAVAILABLE -> BackupStatus.IDLE
            else -> config.lastBackupStatus
        }

        val snapshots = if (folderUri != null && accessible) {
            storage.listSnapshots(folderUri)
        } else {
            emptyList()
        }

        _uiState.update {
            it.copy(
                folderUriString = config.folderUriString,
                folderDisplayName = config.folderDisplayName,
                autoBackupEnabled = config.autoBackupEnabled,
                status = resolvedStatus,
                lastBackupTimestampMs = config.lastBackupTimestampMs,
                lastBackupSummary = config.lastBackupSummary,
                snapshots = snapshots,
                customDocs = customDocs,
                currentCounts = counts,
                historyLog = config.historyLog,
            )
        }
    }

    fun onFolderSelected(treeUri: Uri) {
        scope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val permissionGranted = storage.takePersistablePermission(treeUri)
            if (!permissionGranted) {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        status = BackupStatus.ERROR,
                        lastBackupSummary = "Autorisation d'accès au dossier refusée.",
                    )
                }
                _messages.tryEmit("Impossible d'obtenir l'accès persistant à ce dossier.")
                return@launch
            }
            val displayName = storage.resolveDisplayName(treeUri)
            preferencesRepository.setBackupFolder(treeUri.toString(), displayName)
            preferencesRepository.appendBackupLog(
                BackupLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    action = "Dossier connecté",
                    success = true,
                    detail = "Dossier sélectionné : $displayName",
                )
            )
            refreshState()
            _uiState.update { it.copy(isBusy = false) }
            // Déclenche une première sauvegarde initiale dans le nouveau dossier
            performBackupInternal(source = "initial", showSuccessToast = true)
        }
    }

    fun disconnectFolder() {
        scope.launch {
            debounceJob?.cancel()
            preferencesRepository.setBackupFolder(null, null)
            preferencesRepository.appendBackupLog(
                BackupLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    action = "Dossier déconnecté",
                    success = true,
                    detail = "Les sauvegardes automatiques sont suspendues.",
                )
            )
            refreshState()
            _messages.tryEmit("Dossier de sauvegarde déconnecté.")
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        scope.launch {
            preferencesRepository.setAutoBackupEnabled(enabled)
            if (!enabled) {
                debounceJob?.cancel()
            }
            _uiState.update { it.copy(autoBackupEnabled = enabled) }
            _messages.tryEmit(
                if (enabled) "Sauvegarde automatique activée."
                else "Sauvegarde automatique désactivée."
            )
        }
    }

    fun scheduleAutoBackup(reason: String = "auto") {
        scope.launch {
            val config = preferencesRepository.getBackupConfig()
            if (!config.autoBackupEnabled || config.folderUriString.isNullOrBlank()) return@launch
            debounceJob?.cancel()
            debounceJob = scope.launch {
                delay(AUTO_BACKUP_DEBOUNCE_MS)
                performBackupInternal(source = reason, showSuccessToast = false)
            }
        }
    }

    fun performBackupNow() {
        scope.launch {
            debounceJob?.cancel()
            performBackupInternal(source = "manual", showSuccessToast = true)
        }
    }

    fun openManagementDialog() {
        scope.launch {
            _uiState.update { it.copy(showManagementDialog = true) }
            refreshState()
        }
    }

    fun closeManagementDialog() {
        _uiState.update { it.copy(showManagementDialog = false) }
    }

    fun exportSingleDocument(livreId: String) {
        scope.launch {
            val pkg = repository.exportSingleDocumentPackage(livreId)
            if (pkg == null) {
                _messages.tryEmit("Ouvrage introuvable pour l'export.")
                return@launch
            }
            val livre = pkg.customLivres.firstOrNull()
            val fileName = BackupDataCodec.buildDocumentExportFileName(
                type = livre?.type ?: "article",
                title = livre?.titre ?: "ouvrage",
            )
            val config = preferencesRepository.getBackupConfig()
            val folderUri = config.folderUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }

            if (folderUri != null && storage.verifyFolderAccessible(folderUri)) {
                _uiState.update { it.copy(isBusy = true) }
                val json = BackupDataCodec.encodePackage(pkg, pretty = true)
                when (val exportResult = storage.writeExportedDocument(folderUri, fileName, json)) {
                    is SafExportResult.Success -> {
                        preferencesRepository.appendBackupLog(
                            BackupLogEntry(
                                timestampMs = System.currentTimeMillis(),
                                action = "Export ouvrage",
                                success = true,
                                detail = exportResult.fileName,
                            )
                        )
                        _messages.tryEmit("Exporté dans Yimbila/ouvrages/${exportResult.fileName}")
                    }
                    is SafExportResult.Error -> {
                        preferencesRepository.appendBackupLog(
                            BackupLogEntry(
                                timestampMs = System.currentTimeMillis(),
                                action = "Export ouvrage",
                                success = false,
                                detail = exportResult.messageFr,
                            )
                        )
                        _messages.tryEmit(exportResult.messageFr)
                    }
                }
                refreshState()
                _uiState.update { it.copy(isBusy = false) }
            } else {
                // Bascule vers CreateDocument lorsque aucun dossier externe n'est connecté
                _uiState.update {
                    it.copy(
                        pendingStandaloneExportLivreId = livreId,
                        pendingStandaloneExportFileName = fileName,
                    )
                }
            }
        }
    }

    fun completeStandaloneExport(destinationUri: Uri) {
        scope.launch {
            val livreId = _uiState.value.pendingStandaloneExportLivreId
            val fileName = _uiState.value.pendingStandaloneExportFileName ?: "ouvrage.json"
            _uiState.update {
                it.copy(
                    pendingStandaloneExportLivreId = null,
                    pendingStandaloneExportFileName = null,
                    isBusy = true,
                )
            }
            if (livreId == null) {
                _uiState.update { it.copy(isBusy = false) }
                return@launch
            }
            val pkg = repository.exportSingleDocumentPackage(livreId)
            if (pkg == null) {
                _uiState.update { it.copy(isBusy = false) }
                _messages.tryEmit("Ouvrage introuvable pour l'export.")
                return@launch
            }
            val json = BackupDataCodec.encodePackage(pkg, pretty = true)
            val ok = storage.writeTextToUri(destinationUri, json)
            preferencesRepository.appendBackupLog(
                BackupLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    action = "Export fichier",
                    success = ok,
                    detail = if (ok) fileName else "Échec de l'écriture vers le fichier choisi.",
                )
            )
            refreshState()
            _uiState.update { it.copy(isBusy = false) }
            _messages.tryEmit(
                if (ok) "Ouvrage exporté : $fileName"
                else "Impossible d'écrire le fichier sélectionné."
            )
        }
    }

    fun cancelStandaloneExport() {
        _uiState.update {
            it.copy(
                pendingStandaloneExportLivreId = null,
                pendingStandaloneExportFileName = null,
            )
        }
    }

    fun exportAllCustomDocuments() {
        scope.launch {
            val config = preferencesRepository.getBackupConfig()
            val folderUri = config.folderUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
            if (folderUri == null || !storage.verifyFolderAccessible(folderUri)) {
                _messages.tryEmit("Connectez d'abord un dossier de sauvegarde pour exporter tous vos ouvrages.")
                return@launch
            }
            _uiState.update { it.copy(isBusy = true) }
            val summaries = repository.getCustomLivresSummary()
            if (summaries.isEmpty()) {
                _uiState.update { it.copy(isBusy = false) }
                _messages.tryEmit("Aucun ouvrage personnalisé à exporter.")
                return@launch
            }
            var okCount = 0
            for (summary in summaries) {
                val pkg = repository.exportSingleDocumentPackage(summary.livreId) ?: continue
                val fileName = BackupDataCodec.buildDocumentExportFileName(summary.type, summary.titre)
                val json = BackupDataCodec.encodePackage(pkg, pretty = true)
                val res = storage.writeExportedDocument(folderUri, fileName, json)
                if (res is SafExportResult.Success) okCount++
            }
            preferencesRepository.appendBackupLog(
                BackupLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    action = "Export groupé",
                    success = okCount > 0,
                    detail = "$okCount / ${summaries.size} ouvrage(s) exporté(s)",
                )
            )
            refreshState()
            _uiState.update { it.copy(isBusy = false) }
            _messages.tryEmit("$okCount ouvrage(s) exporté(s) dans Yimbila/ouvrages.")
        }
    }

    fun importBackupFromUri(uri: Uri) {
        scope.launch {
            _uiState.update { it.copy(isBusy = true, validationErrorFr = null) }
            val readResult = storage.readTextWithSizeCheck(uri)
            when (readResult) {
                is SafReadResult.Error -> {
                    _uiState.update { it.copy(isBusy = false, validationErrorFr = readResult.messageFr) }
                }
                is SafReadResult.Success -> {
                    when (val validation = BackupDataCodec.validateAndDecode(readResult.content, readResult.sizeBytes)) {
                        is BackupValidationResult.Invalid -> {
                            _uiState.update { it.copy(isBusy = false, validationErrorFr = validation.messageFr) }
                        }
                        is BackupValidationResult.Valid -> {
                            val modifiedIds = preferencesRepository.getModifiedBundledIds()
                            val currentCounts = repository.computeCurrentCounts(modifiedIds)
                            val preview = BackupPreviewComparison(
                                sourceUriString = uri.toString(),
                                sourceFileName = readResult.fileName,
                                backupPackage = validation.backupPackage,
                                currentCounts = currentCounts,
                                incomingCounts = validation.backupPackage.counts,
                                hasPreferences = validation.backupPackage.preferences != null,
                            )
                            _uiState.update {
                                it.copy(
                                    isBusy = false,
                                    restorePreview = preview,
                                    validationErrorFr = null,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun requestRestoreSnapshot(snapshot: BackupSnapshotInfo) {
        val uri = runCatching { Uri.parse(snapshot.documentUriString) }.getOrNull() ?: return
        importBackupFromUri(uri)
    }

    fun confirmRestore(mode: RestoreMode) {
        scope.launch {
            val preview = _uiState.value.restorePreview ?: return@launch
            _uiState.update { it.copy(isBusy = true, restorePreview = null) }

            backupMutex.withLock {
                debounceJob?.cancel()
                val modifiedIds = preferencesRepository.getModifiedBundledIds()
                var safetyCreated = false
                var safetyFileName: String? = null

                // Avant tout remplacement, créer une sauvegarde de sécurité si un dossier est connecté
                if (mode == RestoreMode.REPLACE && !preview.backupPackage.isSingleDocument) {
                    val config = preferencesRepository.getBackupConfig()
                    val folderUri = config.folderUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
                    if (folderUri != null && storage.verifyFolderAccessible(folderUri)) {
                        val prePrefs = preferencesRepository.toBackupPreferencesDto()
                        val prePkg = repository.buildBackupPackage(
                            source = "pre_restore",
                            modifiedBundledIds = modifiedIds,
                            preferences = prePrefs,
                        )
                        val fileName = BackupDataCodec.formatSnapshotFileName(isPreRestore = true)
                        val preJson = BackupDataCodec.encodePackage(prePkg, pretty = false)
                        val writeRes = storage.writePreRestoreSnapshot(folderUri, preJson, fileName)
                        if (writeRes is SafWriteResult.Success) {
                            safetyCreated = true
                            safetyFileName = fileName
                        }
                    }
                }

                runCatching {
                    val (restoreSuccess, newModifiedIds) = repository.restoreBackup(
                        pkg = preview.backupPackage,
                        mode = mode,
                        currentModifiedBundledIds = modifiedIds,
                        safetyBackupCreated = safetyCreated,
                        safetyBackupName = safetyFileName,
                    )
                    preferencesRepository.setModifiedBundledIds(newModifiedIds)
                    if (!preview.backupPackage.isSingleDocument && preview.backupPackage.preferences != null) {
                        preferencesRepository.applyRestoredPreferences(preview.backupPackage.preferences)
                    }
                    val label = when {
                        preview.backupPackage.isSingleDocument -> "Ouvrage importé"
                        mode == RestoreMode.REPLACE -> "Restauration (remplacement)"
                        else -> "Restauration (fusion)"
                    }
                    val detail = buildString {
                        append("${restoreSuccess.appliedDocuments} ouvrage(s), ")
                        append("${restoreSuccess.appliedEntries} entrée(s), ")
                        append("${restoreSuccess.appliedFavorites} favori(s), ")
                        append("${restoreSuccess.appliedLists} liste(s)")
                        if (safetyCreated && safetyFileName != null) {
                            append(" • Sécurité : $safetyFileName")
                        }
                    }
                    preferencesRepository.appendBackupLog(
                        BackupLogEntry(
                            timestampMs = System.currentTimeMillis(),
                            action = label,
                            success = true,
                            detail = detail,
                        )
                    )
                    refreshState()
                    _uiState.update { it.copy(isBusy = false) }
                    _messages.tryEmit(
                        if (safetyCreated) {
                            "$label terminée (sauvegarde de sécurité créée)."
                        } else {
                            "$label terminée : ${restoreSuccess.appliedDocuments} ouvrage(s), ${restoreSuccess.appliedFavorites} favori(s)."
                        }
                    )
                }.onFailure { err ->
                    val msg = "Erreur lors de la restauration : ${err.localizedMessage ?: "inconnue"}"
                    preferencesRepository.appendBackupLog(
                        BackupLogEntry(
                            timestampMs = System.currentTimeMillis(),
                            action = "Restauration échouée",
                            success = false,
                            detail = msg,
                        )
                    )
                    refreshState()
                    _uiState.update { it.copy(isBusy = false, validationErrorFr = msg) }
                }
            }
        }
    }

    fun dismissRestorePreview() {
        _uiState.update { it.copy(restorePreview = null) }
    }

    fun dismissValidationError() {
        _uiState.update { it.copy(validationErrorFr = null) }
    }

    fun deleteSnapshot(snapshot: BackupSnapshotInfo) {
        scope.launch {
            val uri = runCatching { Uri.parse(snapshot.documentUriString) }.getOrNull() ?: return@launch
            _uiState.update { it.copy(isBusy = true) }
            val deleted = storage.deleteDocumentUri(uri)
            if (deleted) {
                preferencesRepository.appendBackupLog(
                    BackupLogEntry(
                        timestampMs = System.currentTimeMillis(),
                        action = "Suppression snapshot",
                        success = true,
                        detail = snapshot.fileName,
                    )
                )
                _messages.tryEmit("Sauvegarde supprimée : ${snapshot.fileName}")
            } else {
                _messages.tryEmit("Impossible de supprimer « ${snapshot.fileName} ».")
            }
            refreshState()
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    private suspend fun performBackupInternal(source: String, showSuccessToast: Boolean) {
        backupMutex.withLock {
            val config = preferencesRepository.getBackupConfig()
            val folderUriStr = config.folderUriString
            if (folderUriStr.isNullOrBlank()) {
                _uiState.update { it.copy(status = BackupStatus.NO_FOLDER, isBusy = false) }
                return
            }
            val folderUri = runCatching { Uri.parse(folderUriStr) }.getOrNull()
            if (folderUri == null) {
                _uiState.update { it.copy(status = BackupStatus.FOLDER_UNAVAILABLE, isBusy = false) }
                return
            }

            _uiState.update { it.copy(status = BackupStatus.BACKING_UP, isBusy = true) }

            runCatching {
                val modifiedIds = preferencesRepository.getModifiedBundledIds()
                val prefsDto = preferencesRepository.toBackupPreferencesDto()
                val pkg = repository.buildBackupPackage(
                    source = source,
                    modifiedBundledIds = modifiedIds,
                    preferences = prefsDto,
                )
                val now = System.currentTimeMillis()
                val snapshotName = BackupDataCodec.formatSnapshotFileName(timestampMs = now, isPreRestore = false)
                val activeJson = BackupDataCodec.encodePackage(pkg, pretty = false)
                val displayName = config.folderDisplayName ?: "Dossier externe"

                val writeRes = storage.writeActiveBackupAndIndex(
                    treeUri = folderUri,
                    activeJson = activeJson,
                    snapshotFileName = snapshotName,
                    indexBuilder = { historyCount, exportedDocsCount ->
                        BackupIndexInfo(
                            format = BACKUP_FORMAT_FULL,
                            schemaVersion = BACKUP_SCHEMA_VERSION,
                            updatedAt = now,
                            folderName = displayName,
                            activeBackupFile = BACKUP_ACTIVE_FILE_NAME,
                            counts = pkg.counts,
                            historyCount = historyCount,
                            exportedDocumentsCount = exportedDocsCount,
                        )
                    },
                )

                when (writeRes) {
                    is SafWriteResult.Success -> {
                        val summary = "${pkg.counts.customDocumentsCount} ouvrage(s) • " +
                            "${pkg.counts.favoritesCount} favori(s) • " +
                            "${pkg.counts.worshipListsCount} liste(s)"
                        preferencesRepository.updateBackupResult(now, BackupStatus.SUCCESS, summary)
                        preferencesRepository.appendBackupLog(
                            BackupLogEntry(
                                timestampMs = now,
                                action = if (source == "manual") "Sauvegarde manuelle" else "Sauvegarde auto",
                                success = true,
                                detail = summary,
                            )
                        )
                        if (showSuccessToast) {
                            _messages.tryEmit("Sauvegarde réussie ($summary).")
                        }
                    }
                    is SafWriteResult.Error -> {
                        val status = if (writeRes.folderUnavailable) {
                            BackupStatus.FOLDER_UNAVAILABLE
                        } else {
                            BackupStatus.ERROR
                        }
                        preferencesRepository.updateBackupResult(0L, status, writeRes.messageFr)
                        preferencesRepository.appendBackupLog(
                            BackupLogEntry(
                                timestampMs = now,
                                action = "Échec sauvegarde",
                                success = false,
                                detail = writeRes.messageFr,
                            )
                        )
                        _messages.tryEmit(writeRes.messageFr)
                    }
                }
            }.onFailure { err ->
                val msg = "Erreur de sauvegarde : ${err.localizedMessage ?: "inconnue"}"
                preferencesRepository.updateBackupResult(0L, BackupStatus.ERROR, msg)
                preferencesRepository.appendBackupLog(
                    BackupLogEntry(
                        timestampMs = System.currentTimeMillis(),
                        action = "Erreur sauvegarde",
                        success = false,
                        detail = msg,
                    )
                )
                _messages.tryEmit(msg)
            }

            refreshState()
            _uiState.update { it.copy(isBusy = false) }
        }
    }
}

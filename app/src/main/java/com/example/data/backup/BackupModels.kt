package com.example.data.backup

const val BACKUP_FORMAT_FULL = "yimbila_backup"
const val BACKUP_FORMAT_DOCUMENT = "yimbila_document"
const val BACKUP_SCHEMA_VERSION = 1
const val BACKUP_MAX_FILE_BYTES = 25 * 1024 * 1024L
const val BACKUP_MAX_HISTORY_SNAPSHOTS = 10
const val BACKUP_MAX_PRE_RESTORE_SNAPSHOTS = 2
const val BACKUP_MAX_LOG_ENTRIES = 15

const val BACKUP_ROOT_FOLDER_NAME = "Yimbila"
const val BACKUP_HISTORY_FOLDER_NAME = "historique"
const val BACKUP_DOCUMENTS_FOLDER_NAME = "ouvrages"
const val BACKUP_INDEX_FILE_NAME = "index.json"
const val BACKUP_ACTIVE_FILE_NAME = "sauvegarde_active.json"

enum class RestoreMode {
    MERGE,
    REPLACE
}

enum class BackupStatus {
    NO_FOLDER,
    IDLE,
    BACKING_UP,
    SUCCESS,
    ERROR,
    FOLDER_UNAVAILABLE
}

data class BackupLivreDto(
    val id: String,
    val titre: String,
    val sousTitre: String,
    val type: String,
    val langue: String,
    val editeur: String,
    val nombreTotalAttendu: Int,
    val estActif: Boolean = true,
    val tags: String = "",
    val preambule: String = "",
    val mentionFinale: String = "",
    val editionDate: String = ""
)

data class BackupCategorieDto(
    val id: String,
    val livreId: String,
    val numeroRomain: String,
    val ordre: Int,
    val titre: String
)

data class BackupContenuDto(
    val id: String,
    val livreId: String,
    val categorieId: String,
    val numero: Int,
    val titre: String,
    val auteur: String? = null,
    val pages: String = "",
    val texte: String = "",
    val tags: String = "",
    val estFavori: Boolean = false,
    val estNoteIncomplete: Boolean = false,
    val texteNormalise: String = "",
    val kind: String = "cantique",
    val label: String = "",
    val hierarchie: String = "",
    val chapitre: String = "",
    val section: String = "",
    val noteOrigine: String? = null,
    val annotationsJson: String? = null
)

data class BackupListeCulteDto(
    val id: Long,
    val nom: String,
    val dateLabel: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class BackupListeCulteItemDto(
    val listeId: Long,
    val contenuId: String,
    val ordre: Int,
    val note: String = ""
)

data class BackupPreferencesDto(
    val themeMode: String = "SYSTEM",
    val readingFont: String = "LORA",
    val tabThemesEncoded: String = "",
    val fontSizeSp: Float = 19f,
    val keepScreenOn: Boolean = true,
    val activeLivreId: String = "yimbila_eec",
    val recentContenuIds: List<String> = emptyList(),
    val lastReadByLivre: Map<String, String> = emptyMap()
)

data class BackupCounts(
    val customDocumentsCount: Int = 0,
    val entriesCount: Int = 0,
    val bundledOverridesCount: Int = 0,
    val favoritesCount: Int = 0,
    val worshipListsCount: Int = 0,
    val worshipListItemsCount: Int = 0
)

data class BackupPackage(
    val format: String = BACKUP_FORMAT_FULL,
    val schemaVersion: Int = BACKUP_SCHEMA_VERSION,
    val appVersion: String = "1.0",
    val exportedAt: Long = System.currentTimeMillis(),
    val source: String = "manual",
    val customLivres: List<BackupLivreDto> = emptyList(),
    val customCategories: List<BackupCategorieDto> = emptyList(),
    val customContenus: List<BackupContenuDto> = emptyList(),
    val bundledOverrides: List<BackupContenuDto> = emptyList(),
    val favoriteIds: List<String> = emptyList(),
    val worshipLists: List<BackupListeCulteDto> = emptyList(),
    val worshipListItems: List<BackupListeCulteItemDto> = emptyList(),
    val preferences: BackupPreferencesDto? = null
) {
    val isSingleDocument: Boolean
        get() = format == BACKUP_FORMAT_DOCUMENT

    val counts: BackupCounts
        get() = BackupCounts(
            customDocumentsCount = customLivres.size,
            entriesCount = customContenus.size,
            bundledOverridesCount = bundledOverrides.size,
            favoritesCount = favoriteIds.size,
            worshipListsCount = worshipLists.size,
            worshipListItemsCount = worshipListItems.size
        )
}

data class BackupIndexInfo(
    val format: String = BACKUP_FORMAT_FULL,
    val schemaVersion: Int = BACKUP_SCHEMA_VERSION,
    val updatedAt: Long,
    val folderName: String,
    val activeBackupFile: String = BACKUP_ACTIVE_FILE_NAME,
    val counts: BackupCounts,
    val historyCount: Int,
    val exportedDocumentsCount: Int
)

data class BackupSnapshotInfo(
    val documentUriString: String,
    val fileName: String,
    val lastModifiedMs: Long,
    val sizeBytes: Long,
    val isPreRestore: Boolean = false,
    val isActive: Boolean = false
)

data class BackupLogEntry(
    val timestampMs: Long,
    val action: String,
    val success: Boolean,
    val detail: String
)

data class BackupCustomDocSummary(
    val livreId: String,
    val titre: String,
    val type: String,
    val entriesCount: Int
)

data class BackupPreferencesConfig(
    val folderUriString: String? = null,
    val folderDisplayName: String? = null,
    val autoBackupEnabled: Boolean = true,
    val lastBackupTimestampMs: Long = 0L,
    val lastBackupStatus: BackupStatus = BackupStatus.NO_FOLDER,
    val lastBackupSummary: String = "",
    val historyLog: List<BackupLogEntry> = emptyList()
)

data class BackupPreviewComparison(
    val sourceUriString: String,
    val sourceFileName: String,
    val backupPackage: BackupPackage,
    val currentCounts: BackupCounts,
    val incomingCounts: BackupCounts,
    val hasPreferences: Boolean
)

sealed interface BackupValidationResult {
    data class Valid(val backupPackage: BackupPackage) : BackupValidationResult
    data class Invalid(val messageFr: String) : BackupValidationResult
}

sealed interface BackupRestoreResult {
    data class Success(
        val mode: RestoreMode,
        val isSingleDocument: Boolean,
        val appliedDocuments: Int,
        val appliedEntries: Int,
        val appliedOverrides: Int,
        val appliedFavorites: Int,
        val appliedLists: Int,
        val safetyBackupCreated: Boolean,
        val safetyBackupName: String? = null
    ) : BackupRestoreResult

    data class Error(val messageFr: String) : BackupRestoreResult
}

data class BackupUiState(
    val folderUriString: String? = null,
    val folderDisplayName: String? = null,
    val autoBackupEnabled: Boolean = true,
    val status: BackupStatus = BackupStatus.NO_FOLDER,
    val lastBackupTimestampMs: Long = 0L,
    val lastBackupSummary: String = "",
    val isBusy: Boolean = false,
    val snapshots: List<BackupSnapshotInfo> = emptyList(),
    val customDocs: List<BackupCustomDocSummary> = emptyList(),
    val currentCounts: BackupCounts = BackupCounts(),
    val historyLog: List<BackupLogEntry> = emptyList(),
    val showManagementDialog: Boolean = false,
    val restorePreview: BackupPreviewComparison? = null,
    val validationErrorFr: String? = null,
    val pendingStandaloneExportLivreId: String? = null,
    val pendingStandaloneExportFileName: String? = null
) {
    val hasFolder: Boolean
        get() = !folderUriString.isNullOrBlank()
}

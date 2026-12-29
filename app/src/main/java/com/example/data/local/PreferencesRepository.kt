package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.backup.BACKUP_MAX_LOG_ENTRIES
import com.example.data.backup.BackupDataCodec
import com.example.data.backup.BackupLogEntry
import com.example.data.backup.BackupPreferencesConfig
import com.example.data.backup.BackupPreferencesDto
import com.example.data.backup.BackupStatus
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.ReadingFont
import com.example.ui.theme.ThemeSlot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.yimbilaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "yimbila_preferences"
)

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

data class ReaderPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val readingFont: ReadingFont = ReadingFont.LORA,
    val tabThemes: Map<ThemeSlot, AppThemePreset> = ThemeSlot.entries.associateWith { AppThemePreset.SANCTUAIRE },
    val fontSizeSp: Float = 19f,
    val keepScreenOn: Boolean = true,
    val activeLivreId: String = "yimbila_eec",
    val recentContenuIds: List<String> = emptyList(),
    val lastReadByLivre: Map<String, String> = emptyMap(),
) {
    val useSerifFont: Boolean get() = readingFont.isSerif

    fun themeFor(slot: ThemeSlot): AppThemePreset = tabThemes[slot] ?: AppThemePreset.SANCTUAIRE
}

class PreferencesRepository(private val context: Context) {
    private val themeCachePrefs = context.applicationContext.getSharedPreferences(
        "yimbila_theme_cache",
        Context.MODE_PRIVATE,
    )

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_SERIF = booleanPreferencesKey("use_serif")
        val READING_FONT = stringPreferencesKey("reading_font")
        val TAB_THEMES = stringPreferencesKey("tab_themes")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val ACTIVE_LIVRE_ID = stringPreferencesKey("active_livre_id")
        val RECENT_IDS = stringPreferencesKey("recent_contenu_ids")
        val LAST_READ_MAP = stringPreferencesKey("last_read_by_livre")
        val BACKUP_FOLDER_URI = stringPreferencesKey("backup_folder_uri")
        val BACKUP_FOLDER_NAME = stringPreferencesKey("backup_folder_name")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val LAST_BACKUP_TIMESTAMP = longPreferencesKey("last_backup_timestamp")
        val LAST_BACKUP_STATUS = stringPreferencesKey("last_backup_status")
        val LAST_BACKUP_SUMMARY = stringPreferencesKey("last_backup_summary")
        val BACKUP_HISTORY_LOG = stringPreferencesKey("backup_history_log")
        val MODIFIED_BUNDLED_IDS = stringPreferencesKey("modified_bundled_ids")
        val SYNC_WIFI_ONLY = booleanPreferencesKey("sync_wifi_only")
    }

    fun readCachedPreferencesSync(): ReaderPreferences {
        val themeStr = themeCachePrefs.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
        val themeMode = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.SYSTEM)
        val readingFont = ReadingFont.fromStored(
            themeCachePrefs.getString("reading_font", null),
            true,
        )
        val tabThemes = parseTabThemes(themeCachePrefs.getString("tab_themes", "").orEmpty())
        val fontSize = themeCachePrefs.getFloat("font_size_sp", 19f).coerceIn(14f, 32f)
        val keepOn = themeCachePrefs.getBoolean("keep_screen_on", true)
        val activeLivreId = themeCachePrefs.getString("active_livre_id", "yimbila_eec") ?: "yimbila_eec"
        return ReaderPreferences(
            themeMode = themeMode,
            readingFont = readingFont,
            tabThemes = tabThemes,
            fontSizeSp = fontSize,
            keepScreenOn = keepOn,
            activeLivreId = activeLivreId,
        )
    }

    private fun writeThemeCacheSync(
        themeMode: ThemeMode? = null,
        readingFont: ReadingFont? = null,
        tabThemesEncoded: String? = null,
        fontSizeSp: Float? = null,
        keepScreenOn: Boolean? = null,
        activeLivreId: String? = null,
    ) {
        val editor = themeCachePrefs.edit()
        if (themeMode != null) editor.putString("theme_mode", themeMode.name)
        if (readingFont != null) editor.putString("reading_font", readingFont.name)
        if (tabThemesEncoded != null) editor.putString("tab_themes", tabThemesEncoded)
        if (fontSizeSp != null) editor.putFloat("font_size_sp", fontSizeSp.coerceIn(14f, 32f))
        if (keepScreenOn != null) editor.putBoolean("keep_screen_on", keepScreenOn)
        if (!activeLivreId.isNullOrBlank()) editor.putString("active_livre_id", activeLivreId)
        editor.apply()
    }

    val preferences: Flow<ReaderPreferences> = context.yimbilaDataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val themeMode = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.SYSTEM)
        val legacyUseSerif = prefs[Keys.USE_SERIF] ?: true
        val readingFont = ReadingFont.fromStored(prefs[Keys.READING_FONT], legacyUseSerif)
        val tabThemes = parseTabThemes(prefs[Keys.TAB_THEMES].orEmpty())
        val recentRaw = prefs[Keys.RECENT_IDS].orEmpty()
        val lastReadRaw = prefs[Keys.LAST_READ_MAP].orEmpty()
        val lastReadMap = if (lastReadRaw.isBlank()) {
            emptyMap()
        } else {
            lastReadRaw.split(";")
                .mapNotNull { entry ->
                    val parts = entry.split("=", limit = 2)
                    if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                        parts[0] to parts[1]
                    } else null
                }
                .toMap()
        }
        val resolved = ReaderPreferences(
            themeMode = themeMode,
            readingFont = readingFont,
            tabThemes = tabThemes,
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 19f).coerceIn(14f, 32f),
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            activeLivreId = prefs[Keys.ACTIVE_LIVRE_ID] ?: "yimbila_eec",
            recentContenuIds = if (recentRaw.isBlank()) emptyList() else recentRaw.split(","),
            lastReadByLivre = lastReadMap,
        )
        writeThemeCacheSync(
            themeMode = resolved.themeMode,
            readingFont = resolved.readingFont,
            tabThemesEncoded = encodeTabThemes(resolved.tabThemes),
            fontSizeSp = resolved.fontSizeSp,
            keepScreenOn = resolved.keepScreenOn,
            activeLivreId = resolved.activeLivreId,
        )
        resolved
    }

    private fun parseTabThemes(raw: String): Map<ThemeSlot, AppThemePreset> {
        val result = ThemeSlot.entries.associateWith { AppThemePreset.SANCTUAIRE }.toMutableMap()
        if (raw.isBlank()) return result
        raw.split(";").forEach { entry ->
            val parts = entry.split("=", limit = 2)
            if (parts.size == 2) {
                val slot = ThemeSlot.entries.firstOrNull { it.key == parts[0] || it.name == parts[0] }
                if (slot != null) {
                    result[slot] = AppThemePreset.fromStored(parts[1])
                }
            }
        }
        return result
    }

    private fun encodeTabThemes(map: Map<ThemeSlot, AppThemePreset>): String =
        ThemeSlot.entries.joinToString(";") { slot ->
            "${slot.key}=${(map[slot] ?: AppThemePreset.SANCTUAIRE).name}"
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        writeThemeCacheSync(themeMode = mode)
        context.yimbilaDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setReadingFont(font: ReadingFont) {
        writeThemeCacheSync(readingFont = font)
        context.yimbilaDataStore.edit {
            it[Keys.READING_FONT] = font.name
            it[Keys.USE_SERIF] = font.isSerif
        }
    }

    suspend fun setUseSerifFont(useSerif: Boolean) {
        setReadingFont(if (useSerif) ReadingFont.LORA else ReadingFont.PLUS_JAKARTA_SANS)
    }

    suspend fun setTabTheme(slot: ThemeSlot, preset: AppThemePreset) {
        val currentCached = readCachedPreferencesSync().tabThemes.toMutableMap()
        currentCached[slot] = preset
        writeThemeCacheSync(tabThemesEncoded = encodeTabThemes(currentCached))
        context.yimbilaDataStore.edit { prefs ->
            val current = parseTabThemes(prefs[Keys.TAB_THEMES].orEmpty()).toMutableMap()
            current[slot] = preset
            val encoded = encodeTabThemes(current)
            prefs[Keys.TAB_THEMES] = encoded
            writeThemeCacheSync(tabThemesEncoded = encoded)
        }
    }

    suspend fun setAllTabThemes(preset: AppThemePreset) {
        val updated = ThemeSlot.entries.associateWith { preset }
        val encoded = encodeTabThemes(updated)
        writeThemeCacheSync(tabThemesEncoded = encoded)
        context.yimbilaDataStore.edit { prefs ->
            prefs[Keys.TAB_THEMES] = encoded
        }
    }

    suspend fun setFontSizeSp(sizeSp: Float) {
        val clamped = sizeSp.coerceIn(14f, 32f)
        writeThemeCacheSync(fontSizeSp = clamped)
        context.yimbilaDataStore.edit { it[Keys.FONT_SIZE_SP] = clamped }
    }

    suspend fun adjustFontSize(delta: Float) {
        context.yimbilaDataStore.edit { prefs ->
            val current = prefs[Keys.FONT_SIZE_SP] ?: 19f
            val next = (current + delta).coerceIn(14f, 32f)
            prefs[Keys.FONT_SIZE_SP] = next
            writeThemeCacheSync(fontSizeSp = next)
        }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        writeThemeCacheSync(keepScreenOn = enabled)
        context.yimbilaDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setActiveLivreId(livreId: String) {
        writeThemeCacheSync(activeLivreId = livreId)
        context.yimbilaDataStore.edit { it[Keys.ACTIVE_LIVRE_ID] = livreId }
    }

    suspend fun addRecentContenu(contenuId: String, livreId: String? = null) {
        context.yimbilaDataStore.edit { prefs ->
            val existing = prefs[Keys.RECENT_IDS]
                ?.split(",")
                ?.filter { it.isNotBlank() && it != contenuId }
                ?: emptyList()
            prefs[Keys.RECENT_IDS] = (listOf(contenuId) + existing).take(8).joinToString(",")

            if (!livreId.isNullOrBlank()) {
                val map = prefs[Keys.LAST_READ_MAP].orEmpty()
                    .split(";")
                    .mapNotNull { entry ->
                        val parts = entry.split("=", limit = 2)
                        if (parts.size == 2 && parts[0].isNotBlank()) parts[0] to parts[1] else null
                    }
                    .toMap()
                    .toMutableMap()
                map[livreId] = contenuId
                prefs[Keys.LAST_READ_MAP] = map.entries.joinToString(";") { "${it.key}=${it.value}" }
            }
        }
    }

    val backupConfig: Flow<BackupPreferencesConfig> = context.yimbilaDataStore.data.map { prefs ->
        val folderUri = prefs[Keys.BACKUP_FOLDER_URI]?.takeIf { it.isNotBlank() }
        val statusStr = prefs[Keys.LAST_BACKUP_STATUS]
        val status = statusStr
            ?.let { raw -> runCatching { BackupStatus.valueOf(raw) }.getOrNull() }
            ?: if (folderUri == null) BackupStatus.NO_FOLDER else BackupStatus.IDLE
        BackupPreferencesConfig(
            folderUriString = folderUri,
            folderDisplayName = prefs[Keys.BACKUP_FOLDER_NAME]?.takeIf { it.isNotBlank() },
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: true,
            lastBackupTimestampMs = prefs[Keys.LAST_BACKUP_TIMESTAMP] ?: 0L,
            lastBackupStatus = status,
            lastBackupSummary = prefs[Keys.LAST_BACKUP_SUMMARY].orEmpty(),
            historyLog = BackupDataCodec.decodeLogEntries(prefs[Keys.BACKUP_HISTORY_LOG]),
        )
    }

    suspend fun getBackupConfig(): BackupPreferencesConfig = backupConfig.first()

    suspend fun getCurrentPreferences(): ReaderPreferences = preferences.first()

    suspend fun toBackupPreferencesDto(): BackupPreferencesDto {
        val current = getCurrentPreferences()
        return BackupPreferencesDto(
            themeMode = current.themeMode.name,
            readingFont = current.readingFont.name,
            tabThemesEncoded = encodeTabThemes(current.tabThemes),
            fontSizeSp = current.fontSizeSp,
            keepScreenOn = current.keepScreenOn,
            activeLivreId = current.activeLivreId,
            recentContenuIds = current.recentContenuIds,
            lastReadByLivre = current.lastReadByLivre,
        )
    }

    suspend fun setBackupFolder(uri: String?, name: String?) {
        context.yimbilaDataStore.edit { prefs ->
            if (uri.isNullOrBlank()) {
                prefs.remove(Keys.BACKUP_FOLDER_URI)
                prefs.remove(Keys.BACKUP_FOLDER_NAME)
                prefs[Keys.LAST_BACKUP_STATUS] = BackupStatus.NO_FOLDER.name
            } else {
                prefs[Keys.BACKUP_FOLDER_URI] = uri
                prefs[Keys.BACKUP_FOLDER_NAME] = name.orEmpty().ifBlank { "Dossier externe" }
                prefs[Keys.LAST_BACKUP_STATUS] = BackupStatus.IDLE.name
            }
        }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.yimbilaDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_ENABLED] = enabled
        }
    }

    suspend fun updateBackupResult(timestampMs: Long, status: BackupStatus, summary: String) {
        context.yimbilaDataStore.edit { prefs ->
            if (timestampMs > 0L) {
                prefs[Keys.LAST_BACKUP_TIMESTAMP] = timestampMs
            }
            prefs[Keys.LAST_BACKUP_STATUS] = status.name
            prefs[Keys.LAST_BACKUP_SUMMARY] = summary
        }
    }

    suspend fun appendBackupLog(entry: BackupLogEntry) {
        context.yimbilaDataStore.edit { prefs ->
            val current = BackupDataCodec.decodeLogEntries(prefs[Keys.BACKUP_HISTORY_LOG])
            val updated = (listOf(entry) + current).take(BACKUP_MAX_LOG_ENTRIES)
            prefs[Keys.BACKUP_HISTORY_LOG] = BackupDataCodec.encodeLogEntries(updated)
        }
    }

    suspend fun getModifiedBundledIds(): Set<String> {
        val prefs = context.yimbilaDataStore.data.first()
        val raw = prefs[Keys.MODIFIED_BUNDLED_IDS].orEmpty()
        if (raw.isBlank()) return emptySet()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    suspend fun addModifiedBundledId(id: String) {
        if (id.isBlank()) return
        context.yimbilaDataStore.edit { prefs ->
            val existing = prefs[Keys.MODIFIED_BUNDLED_IDS].orEmpty()
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableSet()
            existing.add(id.trim())
            prefs[Keys.MODIFIED_BUNDLED_IDS] = existing.joinToString(",")
        }
    }

    suspend fun setModifiedBundledIds(ids: Set<String>) {
        context.yimbilaDataStore.edit { prefs ->
            val cleaned = ids.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            if (cleaned.isEmpty()) {
                prefs.remove(Keys.MODIFIED_BUNDLED_IDS)
            } else {
                prefs[Keys.MODIFIED_BUNDLED_IDS] = cleaned.joinToString(",")
            }
        }
    }

    suspend fun applyRestoredPreferences(restored: BackupPreferencesDto) {
        context.yimbilaDataStore.edit { prefs ->
            val mode = runCatching { ThemeMode.valueOf(restored.themeMode) }.getOrDefault(ThemeMode.SYSTEM)
            val font = ReadingFont.fromStored(restored.readingFont, true)
            val tabThemes = parseTabThemes(restored.tabThemesEncoded)
            prefs[Keys.THEME_MODE] = mode.name
            prefs[Keys.READING_FONT] = font.name
            prefs[Keys.USE_SERIF] = font.isSerif
            prefs[Keys.TAB_THEMES] = encodeTabThemes(tabThemes)
            prefs[Keys.FONT_SIZE_SP] = restored.fontSizeSp.coerceIn(14f, 32f)
            prefs[Keys.KEEP_SCREEN_ON] = restored.keepScreenOn
            if (restored.activeLivreId.isNotBlank()) {
                prefs[Keys.ACTIVE_LIVRE_ID] = restored.activeLivreId
            }
            val recents = restored.recentContenuIds.filter { it.isNotBlank() }.distinct().take(8)
            if (recents.isEmpty()) {
                prefs.remove(Keys.RECENT_IDS)
            } else {
                prefs[Keys.RECENT_IDS] = recents.joinToString(",")
            }
            val lastRead = restored.lastReadByLivre.filter { it.key.isNotBlank() && it.value.isNotBlank() }
            if (lastRead.isEmpty()) {
                prefs.remove(Keys.LAST_READ_MAP)
            } else {
                prefs[Keys.LAST_READ_MAP] = lastRead.entries.joinToString(";") { "${it.key}=${it.value}" }
            }
            writeThemeCacheSync(
                themeMode = mode,
                readingFont = font,
                tabThemesEncoded = encodeTabThemes(tabThemes),
                fontSizeSp = restored.fontSizeSp,
                keepScreenOn = restored.keepScreenOn,
                activeLivreId = restored.activeLivreId.takeIf { it.isNotBlank() },
            )
        }
    }

    val syncWifiOnly: Flow<Boolean> = context.yimbilaDataStore.data.map { prefs ->
        prefs[Keys.SYNC_WIFI_ONLY] ?: false
    }

    suspend fun getSyncWifiOnly(): Boolean = syncWifiOnly.first()

    suspend fun setSyncWifiOnly(enabled: Boolean) {
        context.yimbilaDataStore.edit { prefs ->
            prefs[Keys.SYNC_WIFI_ONLY] = enabled
        }
    }
}

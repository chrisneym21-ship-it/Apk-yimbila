package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.backup.BackupSnapshotInfo
import com.example.data.backup.BackupUiState
import com.example.data.backup.OfflineBackupManager
import com.example.data.backup.RestoreMode
import com.example.data.HymnalRepository
import com.example.data.local.AnnonceEntity
import com.example.data.local.CategorieAvecNombre
import com.example.data.local.ContenuAvecMeta
import com.example.data.local.ListeCulteAvecNombre
import com.example.data.local.ListeCulteItemDetail
import com.example.data.local.LivreAvecNombre
import com.example.data.local.PreferencesRepository
import com.example.data.local.ReaderPreferences
import com.example.data.local.ThemeMode
import com.example.data.sync.SyncRepository
import com.example.data.sync.SyncResult
import com.example.data.sync.SyncScheduler
import com.example.data.sync.SyncUiState
import com.example.domain.CustomDocumentDraft
import com.example.domain.DocumentSearchGroup
import com.example.domain.HymnSearchEngine
import com.example.domain.HymnSearchResult
import com.example.domain.HymnalSearchIndex
import com.example.domain.SearchDisplayMode
import com.example.domain.SearchFacetSummary
import com.example.domain.SearchSortOrder
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.ReadingFont
import com.example.ui.theme.ThemeSlot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HymnalUiState(
    val isSeeded: Boolean = false,
    val livres: List<LivreAvecNombre> = emptyList(),
    val activeLivre: LivreAvecNombre? = null,
    val categories: List<CategorieAvecNombre> = emptyList(),
    val allContenus: List<ContenuAvecMeta> = emptyList(),
    val allGlobalContenus: List<ContenuAvecMeta> = emptyList(),
    val searchQuery: String = "",
    val selectedLivreIds: Set<String> = emptySet(),
    val searchDisplayMode: SearchDisplayMode = SearchDisplayMode.GROUPED,
    val searchSortOrder: SearchSortOrder = SearchSortOrder.RELEVANCE,
    val searchFacetSummary: SearchFacetSummary = SearchFacetSummary(),
    val searchResults: List<HymnSearchResult> = emptyList(),
    val groupedSearchResults: List<DocumentSearchGroup> = emptyList(),
    val autocompleteTitles: List<ContenuAvecMeta> = emptyList(),
    val didYouMeanSuggestions: List<String> = emptyList(),
    val activeSearchIndex: HymnalSearchIndex = HymnalSearchIndex.EMPTY,
    val globalSearchIndex: HymnalSearchIndex = HymnalSearchIndex.EMPTY,
    val allHymnalsSearchIndex: HymnalSearchIndex = HymnalSearchIndex.EMPTY,
    val homeAllHymnals: Boolean = false,
    val favorites: List<ContenuAvecMeta> = emptyList(),
    val recents: List<ContenuAvecMeta> = emptyList(),
    val listesCulte: List<ListeCulteAvecNombre> = emptyList(),
    val listeItemsMap: Map<Long, List<ListeCulteItemDetail>> = emptyMap(),
    val preferences: ReaderPreferences = ReaderPreferences(),
    val latestAnnonces: List<AnnonceEntity> = emptyList(),
    val allAnnonces: List<AnnonceEntity> = emptyList(),
    val unreadAnnoncesCount: Int = 0,
    val feedbackMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MainViewModel(
    private val appContext: Context,
    private val repository: HymnalRepository,
    private val preferencesRepository: PreferencesRepository,
    private val backupManager: OfflineBackupManager,
    private val syncRepository: SyncRepository,
    private val searchIndexReloadSignal: StateFlow<Int>,
) : ViewModel() {

    private val cachedInitialPrefs = preferencesRepository.readCachedPreferencesSync()
    private val _isSeeded = MutableStateFlow(false)
    private val _isSyncing = MutableStateFlow(false)
    private val _homeAllHymnals = MutableStateFlow(false)
    private val _searchQuery = MutableStateFlow("")
    private val _selectedLivreIds = MutableStateFlow<Set<String>>(emptySet())
    private val _searchDisplayMode = MutableStateFlow(SearchDisplayMode.GROUPED)
    private val _searchSortOrder = MutableStateFlow(SearchSortOrder.RELEVANCE)
    val backupState: StateFlow<BackupUiState> = backupManager.uiState

    val syncState: StateFlow<SyncUiState> = combine(
        _isSyncing,
        syncRepository.observeLastSyncAtMs(),
        preferencesRepository.syncWifiOnly,
        syncRepository.observeLastError(),
        syncRepository.observeLastAppliedCount(),
    ) { syncing, lastMs, wifiOnly, lastError, lastCount ->
        SyncUiState(
            isSyncing = syncing,
            lastSuccessAtMs = lastMs,
            wifiOnly = wifiOnly,
            lastErrorMessage = lastError,
            lastAppliedCount = lastCount,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SyncUiState(),
    )

    private val _feedbackMessage = MutableStateFlow<String?>(null)

    val preferences: StateFlow<ReaderPreferences> = preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = cachedInitialPrefs,
        )

    private val activeLivreIdFlow = preferencesRepository.preferences
        .map { it.activeLivreId }
        .distinctUntilChanged()

    private val livresFlow = repository.observeLivres()
    private val globalContenusFlow = repository.observeAllContenusGlobal()

    private val activeContenusFlow = activeLivreIdFlow.flatMapLatest { livreId ->
        repository.observeContenus(livreId)
    }

    private val activeCategoriesFlow = activeLivreIdFlow.flatMapLatest { livreId ->
        repository.observeCategories(livreId)
    }

    private val globalSearchIndexFlow = combine(
        globalContenusFlow,
        searchIndexReloadSignal,
    ) { contenus, _ -> contenus }
        .map { HymnalSearchIndex.build(it) }
        .flowOn(Dispatchers.Default)

    private val allHymnalsSearchIndexFlow = combine(
        globalContenusFlow,
        searchIndexReloadSignal,
    ) { contenus, _ -> contenus.filter { it.livreType == "cantique" } }
        .map { HymnalSearchIndex.build(it) }
        .flowOn(Dispatchers.Default)

    private val activeSearchIndexFlow = combine(
        activeLivreIdFlow,
        livresFlow,
        globalContenusFlow,
        searchIndexReloadSignal,
    ) { prefId, livres, global, _ ->
        val activeId = livres.firstOrNull { it.id == prefId }?.id ?: livres.firstOrNull()?.id
        if (activeId == null) emptyList() else global.filter { it.livreId == activeId }
    }
        .map { HymnalSearchIndex.build(it) }
        .flowOn(Dispatchers.Default)

    private val debouncedQueryFlow = _searchQuery
        .debounce { raw ->
            val trimmed = raw.trim()
            val isInstant = trimmed.isEmpty() || trimmed.all { it.isDigit() || it == '#' || it == ' ' }
            if (isInstant) 0L else 55L
        }
        .distinctUntilChanged()

    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val searchControlsFlow = combine(
        _searchQuery,
        debouncedQueryFlow,
        _selectedLivreIds,
        _searchDisplayMode,
        _searchSortOrder,
    ) { rawQuery, effectiveQuery, selectedIds, mode, sortOrder ->
        SearchControls(rawQuery, effectiveQuery, selectedIds, mode, sortOrder)
    }

    private val indexTripleFlow = combine(
        activeSearchIndexFlow,
        globalSearchIndexFlow,
        allHymnalsSearchIndexFlow,
    ) { activeIndex, globalIndex, allHymnalsIndex ->
        Triple(activeIndex, globalIndex, allHymnalsIndex)
    }

    private val computedSearchFlow = combine(
        searchControlsFlow,
        _homeAllHymnals,
        indexTripleFlow,
        livresFlow,
    ) { controls, allHymnalsMode, indexes, livres ->
        val activeIndex = indexes.first
        val globalIndex = indexes.second
        val allHymnalsIndex = indexes.third
        val scopeIndex = if (allHymnalsMode) allHymnalsIndex else activeIndex
        val effectiveQuery = controls.effectiveQuery
        val hasActiveQuery = effectiveQuery.isNotBlank()
        val smartOutcome = scopeIndex.search(
            rawQuery = effectiveQuery,
            sortOrder = controls.sortOrder,
        )
        val scopeLivres = if (allHymnalsMode) livres.filter { it.type == "cantique" } else livres
        val facetSummary = HymnSearchEngine.computeFacets(
            unfilteredQueryResults = smartOutcome.results,
            livres = scopeLivres,
        )
        val filteredResults = HymnSearchEngine.filterAndSort(
            unfilteredQueryResults = smartOutcome.results,
            selectedLivreIds = emptySet(),
            sortOrder = controls.sortOrder,
            hasActiveQuery = hasActiveQuery,
        )
        ComputedSearchSlice(
            controls = controls,
            homeAllHymnals = allHymnalsMode,
            facetSummary = facetSummary,
            filteredResults = filteredResults,
            autocompleteTitles = if (hasActiveQuery) smartOutcome.autocompleteTitles else emptyList(),
            didYouMeanSuggestions = if (hasActiveQuery) smartOutcome.didYouMeanSuggestions else emptyList(),
            activeSearchIndex = activeIndex,
            globalSearchIndex = globalIndex,
            allHymnalsSearchIndex = allHymnalsIndex,
        )
    }.flowOn(Dispatchers.Default)

    private val newsSliceFlow = combine(
        repository.observeLatestAnnonces(3),
        repository.observeAllAnnonces(),
        repository.observeUnreadAnnoncesCount(),
    ) { latest, all, unread ->
        NewsSlice(latest, all, unread)
    }

    val uiState: StateFlow<HymnalUiState> = combine(
        _isSeeded,
        livresFlow,
        activeCategoriesFlow,
        activeContenusFlow,
        globalContenusFlow,
    ) { isSeeded, livres, categories, contenus, globalContenus ->
        BaseSlice(isSeeded, livres, categories, contenus, globalContenus)
    }.combine(
        combine(
            computedSearchFlow,
            repository.observeFavorites(),
            repository.observeListesCulte(),
            repository.observeAllListeItemsDetailed(),
        ) { computedSearch, favorites, listes, allItems ->
            SearchAndWorshipSlice(computedSearch, favorites, listes, allItems)
        }
    ) { base, sw ->
        CombinedSlice(base, sw)
    }.combine(
        combine(
            preferencesRepository.preferences,
            _feedbackMessage,
            newsSliceFlow,
        ) { prefs, feedback, news ->
            PrefsSlice(prefs, feedback, news)
        }
    ) { combined, ps ->
        val base = combined.base
        val sw = combined.sw
        val cs = sw.computedSearch
        val controls = cs.controls
        val activeLivre = base.livres.firstOrNull { it.id == ps.prefs.activeLivreId }
            ?: base.livres.firstOrNull()

        val groupedResults = if (!cs.homeAllHymnals && activeLivre != null && cs.filteredResults.isNotEmpty()) {
            listOf(DocumentSearchGroup(livre = activeLivre, results = cs.filteredResults))
        } else {
            emptyList()
        }

        val globalById = base.globalContenus.associateBy { it.id }
        val recents = ps.prefs.recentContenuIds.mapNotNull { globalById[it] }
        val groupedItems = sw.allItems.groupBy { it.listeId }

        HymnalUiState(
            isSeeded = base.isSeeded,
            livres = base.livres,
            activeLivre = activeLivre,
            categories = base.categories,
            allContenus = base.contenus,
            allGlobalContenus = base.globalContenus,
            searchQuery = controls.query,
            selectedLivreIds = if (!cs.homeAllHymnals && activeLivre != null) setOf(activeLivre.id) else emptySet(),
            searchDisplayMode = controls.displayMode,
            searchSortOrder = controls.sortOrder,
            searchFacetSummary = cs.facetSummary,
            searchResults = cs.filteredResults,
            groupedSearchResults = groupedResults,
            autocompleteTitles = cs.autocompleteTitles,
            didYouMeanSuggestions = cs.didYouMeanSuggestions,
            activeSearchIndex = cs.activeSearchIndex,
            globalSearchIndex = cs.globalSearchIndex,
            allHymnalsSearchIndex = cs.allHymnalsSearchIndex,
            homeAllHymnals = cs.homeAllHymnals,
            favorites = sw.favorites,
            recents = recents,
            listesCulte = sw.listes,
            listeItemsMap = groupedItems,
            preferences = ps.prefs,
            latestAnnonces = ps.news.latest,
            allAnnonces = ps.news.all,
            unreadAnnoncesCount = ps.news.unreadCount,
            feedbackMessage = ps.feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = HymnalUiState(preferences = cachedInitialPrefs),
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            _isSeeded.value = true
            backupManager.refreshState()
        }
        viewModelScope.launch {
            backupManager.messages.collect { msg ->
                _feedbackMessage.value = msg
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleLivreFilter(livreId: String) {
        val current = _selectedLivreIds.value
        val next = if (livreId in current) {
            current - livreId
        } else {
            current + livreId
        }
        val allIds = uiState.value.livres.map { it.id }.toSet()
        // If user selected every single book, normalize back to empty set ("Tout")
        _selectedLivreIds.value = if (next.isNotEmpty() && next == allIds) emptySet() else next
    }

    fun toggleTypeFilter(type: String) {
        val typeIds = uiState.value.livres.filter { it.type == type }.map { it.id }.toSet()
        if (typeIds.isEmpty()) return
        val current = _selectedLivreIds.value
        val allSelected = typeIds.all { it in current }
        val next = if (allSelected) {
            current - typeIds
        } else {
            current + typeIds
        }
        val allIds = uiState.value.livres.map { it.id }.toSet()
        _selectedLivreIds.value = if (next.isNotEmpty() && next == allIds) emptySet() else next
    }

    fun clearSearchFilters() {
        _selectedLivreIds.value = emptySet()
    }

    fun setSearchDisplayMode(mode: SearchDisplayMode) {
        _searchDisplayMode.value = mode
    }

    fun setSearchSortOrder(order: SearchSortOrder) {
        _searchSortOrder.value = order
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showFeedback(message: String) {
        _feedbackMessage.value = message
    }

    fun toggleFavorite(contenu: ContenuAvecMeta) {
        viewModelScope.launch {
            repository.toggleFavorite(contenu.id, contenu.estFavori)
            backupManager.scheduleAutoBackup("favorite")
        }
    }

    fun markContenuOpened(contenuId: String, livreId: String? = null) {
        val resolvedLivreId = livreId
            ?: uiState.value.allGlobalContenus.firstOrNull { it.id == contenuId }?.livreId
        viewModelScope.launch {
            preferencesRepository.addRecentContenu(contenuId, resolvedLivreId)
        }
    }

    fun setHomeAllHymnals(enabled: Boolean) {
        _homeAllHymnals.value = enabled
        _selectedLivreIds.value = emptySet()
    }

    fun selectHomeHymnal(livreId: String) {
        _homeAllHymnals.value = false
        viewModelScope.launch {
            preferencesRepository.setActiveLivreId(livreId)
            _selectedLivreIds.value = emptySet()
            backupManager.scheduleAutoBackup("active_livre")
        }
    }

    fun setActiveLivre(livreId: String) {
        _homeAllHymnals.value = false
        viewModelScope.launch {
            preferencesRepository.setActiveLivreId(livreId)
            _searchQuery.value = ""
            _selectedLivreIds.value = emptySet()
            backupManager.scheduleAutoBackup("active_livre")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
            backupManager.scheduleAutoBackup("preferences")
        }
    }

    fun toggleDarkModeQuick(currentlyDark: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK)
            backupManager.scheduleAutoBackup("preferences")
        }
    }

    fun setUseSerifFont(useSerif: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setUseSerifFont(useSerif)
            backupManager.scheduleAutoBackup("preferences")
        }
    }

    fun setReadingFont(font: ReadingFont) {
        viewModelScope.launch {
            preferencesRepository.setReadingFont(font)
            backupManager.scheduleAutoBackup("preferences")
        }
    }

    fun setTabTheme(slot: ThemeSlot, preset: AppThemePreset) {
        viewModelScope.launch {
            preferencesRepository.setTabTheme(slot, preset)
            backupManager.scheduleAutoBackup("preferences")
        }
    }

    fun setAllTabThemes(preset: AppThemePreset) {
        viewModelScope.launch {
            preferencesRepository.setAllTabThemes(preset)
            _feedbackMessage.value = "Thème « ${preset.label} » appliqué à tous les onglets."
            backupManager.scheduleAutoBackup("preferences")
        }
    }

    fun setFontSizeSp(sizeSp: Float) {
        viewModelScope.launch {
            preferencesRepository.setFontSizeSp(sizeSp)
            backupManager.scheduleAutoBackup("preferences")
        }
    }

    fun adjustFontSize(delta: Float) {
        viewModelScope.launch {
            preferencesRepository.adjustFontSize(delta)
            backupManager.scheduleAutoBackup("preferences")
        }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setKeepScreenOn(enabled)
            backupManager.scheduleAutoBackup("preferences")
        }
    }

    fun createListeCulte(nom: String, dateLabel: String, onCreated: ((Long) -> Unit)? = null) {
        if (nom.isBlank()) return
        viewModelScope.launch {
            val id = repository.createListeCulte(nom, dateLabel)
            _feedbackMessage.value = "Liste « $nom » créée."
            backupManager.scheduleAutoBackup("worship_list")
            onCreated?.invoke(id)
        }
    }

    fun deleteListeCulte(listeId: Long, nom: String) {
        viewModelScope.launch {
            repository.deleteListeCulte(listeId)
            _feedbackMessage.value = "Liste « $nom » supprimée."
            backupManager.scheduleAutoBackup("worship_list")
        }
    }

    fun pinContenuToListe(listeId: Long, contenu: ContenuAvecMeta, note: String) {
        viewModelScope.launch {
            repository.pinContenuToListe(listeId, contenu.id, note)
            _feedbackMessage.value = "${contenu.displayLabel} ajouté à la liste de culte."
            backupManager.scheduleAutoBackup("worship_list")
        }
    }

    fun createListeAndPin(nom: String, dateLabel: String, contenu: ContenuAvecMeta, note: String) {
        if (nom.isBlank()) return
        viewModelScope.launch {
            val listeId = repository.createListeCulte(nom, dateLabel)
            repository.pinContenuToListe(listeId, contenu.id, note)
            _feedbackMessage.value = "${contenu.displayLabel} ajouté à « $nom »."
            backupManager.scheduleAutoBackup("worship_list")
        }
    }

    fun removeItemFromListe(itemId: Long) {
        viewModelScope.launch {
            repository.removeItemFromListe(itemId)
            backupManager.scheduleAutoBackup("worship_list")
        }
    }

    fun moveListeItem(items: List<ListeCulteItemDetail>, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            repository.moveItem(items, fromIndex, toIndex)
            backupManager.scheduleAutoBackup("worship_list")
        }
    }

    fun importJsonString(jsonString: String) {
        viewModelScope.launch {
            try {
                val count = repository.importJsonLot(jsonString)
                _feedbackMessage.value = "$count élément(s) importé(s) avec succès."
                backupManager.scheduleAutoBackup("json_import")
            } catch (e: Exception) {
                _feedbackMessage.value = "Erreur d'import JSON : ${e.localizedMessage ?: "format invalide"}"
            }
        }
    }

    fun saveCustomDocument(
        draft: CustomDocumentDraft,
        exportAfterSave: Boolean = false,
        onSaved: ((String) -> Unit)? = null,
    ) {
        if (draft.titre.isBlank()) {
            _feedbackMessage.value = "Veuillez saisir un titre pour l'ouvrage."
            return
        }
        viewModelScope.launch {
            try {
                val livreId = repository.saveCustomDocument(draft)
                preferencesRepository.setActiveLivreId(livreId)
                _searchQuery.value = ""
                _feedbackMessage.value = if (draft.existingLivreId == null) {
                    "« ${draft.titre.trim()} » ajouté à la bibliothèque."
                } else {
                    "« ${draft.titre.trim()} » mis à jour."
                }
                backupManager.scheduleAutoBackup("document_saved")
                if (exportAfterSave) {
                    backupManager.exportSingleDocument(livreId)
                }
                onSaved?.invoke(livreId)
            } catch (e: Exception) {
                _feedbackMessage.value = "Erreur d'enregistrement : ${e.localizedMessage ?: "réessayez"}"
            }
        }
    }

    suspend fun loadCustomDocumentDraft(livreId: String): CustomDocumentDraft? {
        return repository.loadCustomDocumentDraft(livreId)
    }

    fun deleteCustomDocument(livreId: String, titre: String) {
        viewModelScope.launch {
            val deleted = repository.deleteCustomDocument(livreId)
            if (deleted) {
                if (uiState.value.activeLivre?.id == livreId) {
                    val fallback = uiState.value.livres.firstOrNull { it.id != livreId }?.id ?: "yimbila_eec"
                    preferencesRepository.setActiveLivreId(fallback)
                }
                _feedbackMessage.value = "« $titre » supprimé."
                backupManager.scheduleAutoBackup("document_deleted")
            }
        }
    }

    fun findContenuByNumero(numero: Int): ContenuAvecMeta? {
        return uiState.value.allContenus.firstOrNull { it.numero == numero }
    }

    fun onBackupFolderSelected(uri: Uri) = backupManager.onFolderSelected(uri)

    fun disconnectBackupFolder() = backupManager.disconnectFolder()

    fun setAutoBackupEnabled(enabled: Boolean) = backupManager.setAutoBackupEnabled(enabled)

    fun performBackupNow() = backupManager.performBackupNow()

    fun openBackupManagement() = backupManager.openManagementDialog()

    fun closeBackupManagement() = backupManager.closeManagementDialog()

    fun exportSingleDocument(livreId: String) = backupManager.exportSingleDocument(livreId)

    fun completeStandaloneExport(uri: Uri) = backupManager.completeStandaloneExport(uri)

    fun cancelStandaloneExport() = backupManager.cancelStandaloneExport()

    fun exportAllCustomDocuments() = backupManager.exportAllCustomDocuments()

    fun importBackupFromUri(uri: Uri) = backupManager.importBackupFromUri(uri)

    fun requestRestoreSnapshot(snapshot: BackupSnapshotInfo) = backupManager.requestRestoreSnapshot(snapshot)

    fun confirmBackupRestore(mode: RestoreMode) = backupManager.confirmRestore(mode)

    fun dismissBackupRestorePreview() = backupManager.dismissRestorePreview()

    fun dismissBackupValidationError() = backupManager.dismissValidationError()

    fun deleteBackupSnapshot(snapshot: BackupSnapshotInfo) = backupManager.deleteSnapshot(snapshot)

    fun observeContenuById(id: String): Flow<ContenuAvecMeta?> = repository.observeContenuById(id)

    fun markAnnonceAsRead(annonceId: String) {
        viewModelScope.launch {
            repository.markAnnonceAsRead(annonceId)
        }
    }

    fun syncNow() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                when (val res = syncRepository.synchronize()) {
                    is SyncResult.Success -> {
                        _feedbackMessage.value = if (res.appliedChanges > 0) {
                            "Synchronisation terminée (${res.appliedChanges} mise(s) à jour)."
                        } else {
                            "Vos données sont déjà à jour."
                        }
                    }
                    is SyncResult.BadRequest -> {
                        // Message discret affiché dans les Réglages uniquement
                    }
                    is SyncResult.RetryableError -> {
                        // Message discret affiché dans les Réglages uniquement
                    }
                    is SyncResult.FatalError -> {
                        // Message discret affiché dans les Réglages uniquement
                    }
                }
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun setSyncWifiOnly(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSyncWifiOnly(enabled)
            SyncScheduler.schedulePeriodic(appContext, wifiOnly = enabled, updateExisting = true)
        }
    }

    private data class SearchControls(
        val query: String,
        val effectiveQuery: String,
        val selectedLivreIds: Set<String>,
        val displayMode: SearchDisplayMode,
        val sortOrder: SearchSortOrder,
    )

    private data class BaseSlice(
        val isSeeded: Boolean,
        val livres: List<LivreAvecNombre>,
        val categories: List<CategorieAvecNombre>,
        val contenus: List<ContenuAvecMeta>,
        val globalContenus: List<ContenuAvecMeta>,
    )

    private data class ComputedSearchSlice(
        val controls: SearchControls,
        val homeAllHymnals: Boolean,
        val facetSummary: SearchFacetSummary,
        val filteredResults: List<HymnSearchResult>,
        val autocompleteTitles: List<ContenuAvecMeta>,
        val didYouMeanSuggestions: List<String>,
        val activeSearchIndex: HymnalSearchIndex,
        val globalSearchIndex: HymnalSearchIndex,
        val allHymnalsSearchIndex: HymnalSearchIndex,
    )

    private data class SearchAndWorshipSlice(
        val computedSearch: ComputedSearchSlice,
        val favorites: List<ContenuAvecMeta>,
        val listes: List<ListeCulteAvecNombre>,
        val allItems: List<ListeCulteItemDetail>,
    )

    private data class CombinedSlice(
        val base: BaseSlice,
        val sw: SearchAndWorshipSlice,
    )

    private data class NewsSlice(
        val latest: List<AnnonceEntity>,
        val all: List<AnnonceEntity>,
        val unreadCount: Int,
    )

    private data class PrefsSlice(
        val prefs: ReaderPreferences,
        val feedback: String?,
        val news: NewsSlice,
    )

    class Factory(
        private val appContext: Context,
        private val repository: HymnalRepository,
        private val preferencesRepository: PreferencesRepository,
        private val backupManager: OfflineBackupManager,
        private val syncRepository: SyncRepository,
        private val searchIndexReloadSignal: StateFlow<Int>,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                appContext = appContext,
                repository = repository,
                preferencesRepository = preferencesRepository,
                backupManager = backupManager,
                syncRepository = syncRepository,
                searchIndexReloadSignal = searchIndexReloadSignal,
            ) as T
        }
    }
}

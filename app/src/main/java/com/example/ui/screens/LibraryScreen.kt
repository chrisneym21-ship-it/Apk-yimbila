package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.backup.BackupUiState
import com.example.data.local.LivreAvecNombre
import com.example.data.local.ThemeMode
import com.example.data.sync.SyncUiState
import com.example.domain.CustomDocumentDraft
import com.example.domain.DocumentTemplateType
import com.example.ui.HymnalUiState
import com.example.ui.components.DocumentTextSheet
import com.example.ui.components.OfflineBadge
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.ReadingFont
import com.example.ui.theme.ThemeSlot
import kotlinx.coroutines.launch

private enum class LibraryCategoryFilter {
    RECUEILS,
    REGLEMENTS,
    BIBLE_ARTICLES,
}

@Composable
fun LibraryScreen(
    state: HymnalUiState,
    isDarkTheme: Boolean,
    onSelectLivre: (String) -> Unit,
    onResumeDocument: (LivreAvecNombre) -> Unit,
    onOpenSummary: (String) -> Unit,
    onLoadDraftForEdit: suspend (String) -> CustomDocumentDraft?,
    onSaveCustomDocument: (CustomDocumentDraft, Boolean) -> Unit,
    onDeleteCustomDocument: (String, String) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetTabTheme: (ThemeSlot, AppThemePreset) -> Unit,
    onSetAllTabThemes: (AppThemePreset) -> Unit,
    onSetReadingFont: (ReadingFont) -> Unit,
    onSetFontSizeSp: (Float) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    backupState: BackupUiState,
    onChooseBackupFolder: () -> Unit,
    onBackupNow: () -> Unit,
    onToggleAutoBackup: (Boolean) -> Unit,
    onImportBackup: () -> Unit,
    onOpenBackupManagement: () -> Unit,
    onExportDocument: (String) -> Unit,
    syncState: SyncUiState,
    onSyncNow: () -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var activeCreatorDraft by remember { mutableStateOf<CustomDocumentDraft?>(null) }
    var deleteTarget by remember { mutableStateOf<LivreAvecNombre?>(null) }
    var preambleLivre by remember { mutableStateOf<LivreAvecNombre?>(null) }
    var selectedFilter by rememberSaveable { mutableStateOf<LibraryCategoryFilter?>(null) }

    val cantiquesList = remember(state.livres) { state.livres.filter { it.type == "cantique" } }
    val biblesList = remember(state.livres) { state.livres.filter { it.type == "bible" } }
    val reglementsList = remember(state.livres) { state.livres.filter { it.type == "reglement" } }
    val articlesList = remember(state.livres) { state.livres.filter { it.type == "article" } }

    val showCantiques = selectedFilter == null || selectedFilter == LibraryCategoryFilter.RECUEILS
    val showReglements = selectedFilter == null || selectedFilter == LibraryCategoryFilter.REGLEMENTS
    val showBiblesAndArticles = selectedFilter == null || selectedFilter == LibraryCategoryFilter.BIBLE_ARTICLES

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.library_title),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Sélectionnez un ouvrage actif pour la page d'accueil ou créez le vôtre.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Structured Creation Studio card (replaces JSON import)
            item(key = "create_studio_card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Créer un ouvrage",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Choisissez un modèle avec champs et tableau modulaire",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CreateTemplateShortcut(
                                icon = Icons.Outlined.MenuBook,
                                label = "Recueil",
                                onClick = { activeCreatorDraft = CustomDocumentDraft(templateType = DocumentTemplateType.RECUEIL) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("create_recueil_button"),
                            )
                            CreateTemplateShortcut(
                                icon = Icons.Outlined.Gavel,
                                label = "Règlement",
                                onClick = { activeCreatorDraft = CustomDocumentDraft(templateType = DocumentTemplateType.REGLEMENT) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("create_reglement_button"),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CreateTemplateShortcut(
                                icon = Icons.Outlined.AutoStories,
                                label = "Texte biblique",
                                onClick = { activeCreatorDraft = CustomDocumentDraft(templateType = DocumentTemplateType.BIBLE) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("create_bible_button"),
                            )
                            CreateTemplateShortcut(
                                icon = Icons.Outlined.Description,
                                label = "Article",
                                onClick = { activeCreatorDraft = CustomDocumentDraft(templateType = DocumentTemplateType.ARTICLE) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("create_article_button"),
                            )
                        }
                    }
                }
            }

            // Summary counters & clickable category filters (1 column list below)
            item(key = "collections_overview") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CollectionTypeChip(
                            icon = Icons.Outlined.MenuBook,
                            label = "Recueils",
                            count = cantiquesList.size,
                            isSelected = selectedFilter == LibraryCategoryFilter.RECUEILS,
                            onClick = {
                                selectedFilter = if (selectedFilter == LibraryCategoryFilter.RECUEILS) {
                                    null
                                } else {
                                    LibraryCategoryFilter.RECUEILS
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("library_filter_recueils"),
                        )
                        CollectionTypeChip(
                            icon = Icons.Outlined.Gavel,
                            label = "Règlements",
                            count = reglementsList.size,
                            isSelected = selectedFilter == LibraryCategoryFilter.REGLEMENTS,
                            onClick = {
                                selectedFilter = if (selectedFilter == LibraryCategoryFilter.REGLEMENTS) {
                                    null
                                } else {
                                    LibraryCategoryFilter.REGLEMENTS
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("library_filter_reglements"),
                        )
                        CollectionTypeChip(
                            icon = Icons.Outlined.AutoStories,
                            label = "Bible / Art.",
                            count = biblesList.size + articlesList.size,
                            isSelected = selectedFilter == LibraryCategoryFilter.BIBLE_ARTICLES,
                            onClick = {
                                selectedFilter = if (selectedFilter == LibraryCategoryFilter.BIBLE_ARTICLES) {
                                    null
                                } else {
                                    LibraryCategoryFilter.BIBLE_ARTICLES
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("library_filter_bible_articles"),
                        )
                    }
                    if (selectedFilter != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(
                                onClick = { selectedFilter = null },
                                modifier = Modifier.testTag("library_filter_reset"),
                            ) {
                                Text(text = stringResource(R.string.library_filter_show_all))
                            }
                        }
                    }
                }
            }

            if (showCantiques && cantiquesList.isNotEmpty()) {
                item(key = "section_cantiques") {
                    Text(
                        text = stringResource(R.string.doc_section_hymns),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                items(cantiquesList, key = { it.id }) { livre ->
                    FeaturedBookCard(
                        livre = livre,
                        isSelected = livre.id == state.activeLivre?.id,
                        onClick = { onSelectLivre(livre.id) },
                        onEdit = if (livre.isCustom) {
                            {
                                scope.launch {
                                    activeCreatorDraft = onLoadDraftForEdit(livre.id)
                                }
                            }
                        } else null,
                        onExport = if (livre.isCustom) { { onExportDocument(livre.id) } } else null,
                        onDelete = if (livre.isCustom) { { deleteTarget = livre } } else null,
                    )
                }
            }

            if (showBiblesAndArticles && biblesList.isNotEmpty()) {
                item(key = "section_bibles") {
                    Text(
                        text = "Textes bibliques",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                items(biblesList, key = { it.id }) { livre ->
                    CompactDocumentCard(
                        livre = livre,
                        icon = Icons.Outlined.AutoStories,
                        isSelected = livre.id == state.activeLivre?.id,
                        onSelect = { onSelectLivre(livre.id) },
                        onResume = { onResumeDocument(livre) },
                        onEdit = if (livre.isCustom) {
                            { scope.launch { activeCreatorDraft = onLoadDraftForEdit(livre.id) } }
                        } else null,
                        onExport = if (livre.isCustom) { { onExportDocument(livre.id) } } else null,
                        onDelete = if (livre.isCustom) { { deleteTarget = livre } } else null,
                    )
                }
            }

            if (showReglements && reglementsList.isNotEmpty()) {
                item(key = "section_reglements") {
                    Text(
                        text = stringResource(R.string.doc_section_regulations),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                items(reglementsList, key = { it.id }) { livre ->
                    val lastReadId = state.preferences.lastReadByLivre[livre.id]
                    val lastReadArticle = lastReadId?.let { id ->
                        state.allGlobalContenus.firstOrNull { it.id == id }
                    }
                    ReglementBookCard(
                        livre = livre,
                        isSelected = livre.id == state.activeLivre?.id,
                        lastReadLabel = lastReadArticle?.displayLabel,
                        onSelect = { onSelectLivre(livre.id) },
                        onResume = { onResumeDocument(livre) },
                        onOpenSummary = { onOpenSummary(livre.id) },
                        onReadPreamble = { preambleLivre = livre },
                        onEdit = if (livre.isCustom) {
                            { scope.launch { activeCreatorDraft = onLoadDraftForEdit(livre.id) } }
                        } else null,
                        onExport = if (livre.isCustom) { { onExportDocument(livre.id) } } else null,
                        onDelete = if (livre.isCustom) { { deleteTarget = livre } } else null,
                    )
                }
            }

            if (showBiblesAndArticles && articlesList.isNotEmpty()) {
                item(key = "section_articles") {
                    Text(
                        text = "Articles & notes",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                items(articlesList, key = { it.id }) { livre ->
                    CompactDocumentCard(
                        livre = livre,
                        icon = Icons.Outlined.Description,
                        isSelected = livre.id == state.activeLivre?.id,
                        onSelect = { onSelectLivre(livre.id) },
                        onResume = { onResumeDocument(livre) },
                        onEdit = if (livre.isCustom) {
                            { scope.launch { activeCreatorDraft = onLoadDraftForEdit(livre.id) } }
                        } else null,
                        onExport = if (livre.isCustom) { { onExportDocument(livre.id) } } else null,
                        onDelete = if (livre.isCustom) { { deleteTarget = livre } } else null,
                    )
                }
            }

            val selectedCategoryEmpty = when (selectedFilter) {
                LibraryCategoryFilter.RECUEILS -> cantiquesList.isEmpty()
                LibraryCategoryFilter.REGLEMENTS -> reglementsList.isEmpty()
                LibraryCategoryFilter.BIBLE_ARTICLES -> biblesList.isEmpty() && articlesList.isEmpty()
                null -> false
            }
            if (selectedCategoryEmpty) {
                item(key = "filtered_category_empty") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Aucun document dans cette catégorie",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Créez un nouvel ouvrage ci-dessus ou affichez toute la bibliothèque.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Synchronisation en ligne avec le back-office
            item(key = "sync_settings_card") {
                SyncSettingsSection(
                    syncState = syncState,
                    onSyncNow = onSyncNow,
                    onToggleWifiOnly = onToggleWifiOnly,
                )
            }

            // Per-tab themes (6 presets) & 8 offline fonts settings
            item(key = "backup_settings_card") {
                BackupSettingsSection(
                    backupState = backupState,
                    onChooseFolder = onChooseBackupFolder,
                    onBackupNow = onBackupNow,
                    onToggleAutoBackup = onToggleAutoBackup,
                    onImportBackup = onImportBackup,
                    onOpenManagement = onOpenBackupManagement,
                )
            }

            item(key = "settings_card") {
                AppearanceSettingsSection(
                    preferences = state.preferences,
                    isDarkTheme = isDarkTheme,
                    onSetThemeMode = onSetThemeMode,
                    onSetTabTheme = onSetTabTheme,
                    onSetAllTabThemes = onSetAllTabThemes,
                    onSetReadingFont = onSetReadingFont,
                    onSetFontSizeSp = onSetFontSizeSp,
                    onSetKeepScreenOn = onSetKeepScreenOn,
                )
            }
        }
    }

    activeCreatorDraft?.let { draft ->
        DocumentCreatorDialog(
            initialDraft = draft,
            onDismiss = { activeCreatorDraft = null },
            onSave = { savedDraft, exportAfterSave ->
                activeCreatorDraft = null
                onSaveCustomDocument(savedDraft, exportAfterSave)
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Supprimer cet ouvrage ?") },
            text = { Text("« ${target.titre} » et son contenu seront retirés de la bibliothèque locale.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCustomDocument(target.id, target.titre)
                        deleteTarget = null
                    }
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    preambleLivre?.let { doc ->
        DocumentTextSheet(
            title = stringResource(R.string.doc_preamble_title),
            subtitle = doc.titre,
            bodyText = doc.preambule,
            mentionFinale = doc.mentionFinale.ifBlank { null },
            onDismiss = { preambleLivre = null },
        )
    }
}

@Composable
private fun CreateTemplateShortcut(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CompactDocumentCard(
    livre: LivreAvecNombre,
    icon: ImageVector,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onResume: () -> Unit,
    onEdit: (() -> Unit)?,
    onExport: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onSelect),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 0.5.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = livre.titre,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Ouvrage actif",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Text(
                        text = "${livre.nombreContenus} ${livre.unitLabel} • ${livre.langue}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onExport != null) {
                    IconButton(
                        onClick = onExport,
                        modifier = Modifier.testTag("export_doc_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileUpload,
                            contentDescription = stringResource(R.string.backup_export_doc_cd),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (onEdit != null) {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Modifier", modifier = Modifier.size(18.dp))
                    }
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Supprimer", modifier = Modifier.size(18.dp))
                    }
                }
            }
            OutlinedButton(
                onClick = onResume,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Ouvrir")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReglementBookCard(
    livre: LivreAvecNombre,
    isSelected: Boolean,
    lastReadLabel: String?,
    onSelect: () -> Unit,
    onResume: () -> Unit,
    onOpenSummary: () -> Unit,
    onReadPreamble: () -> Unit,
    onEdit: (() -> Unit)?,
    onExport: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val tags = remember(livre.tags) { livre.displayTags }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onSelect)
            .testTag("reglement_card_${livre.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 0.5.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Gavel,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${livre.nombreContenus} articles",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (livre.isCustom) {
                            Text(
                                text = "• Personnel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Document actif",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    Text(
                        text = livre.titre,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Text(
                        text = buildString {
                            if (livre.editionDate.isNotBlank()) append(livre.editionDate)
                            if (livre.langue.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(livre.langue)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (onExport != null) {
                    IconButton(
                        onClick = onExport,
                        modifier = Modifier.testTag("export_doc_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileUpload,
                            contentDescription = stringResource(R.string.backup_export_doc_cd),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (onEdit != null) {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Modifier", modifier = Modifier.size(18.dp))
                    }
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Supprimer", modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tags.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Text(
                                text = tag,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onResume,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("resume_reglement_${livre.id}"),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (lastReadLabel != null) {
                        "${stringResource(R.string.doc_resume_reading)} • $lastReadLabel"
                    } else {
                        stringResource(R.string.doc_resume_reading)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenSummary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_summary_${livre.id}"),
                ) {
                    Icon(Icons.Rounded.FormatListNumbered, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.doc_open_summary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (livre.preambule.isNotBlank()) {
                    OutlinedButton(
                        onClick = onReadPreamble,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("read_preamble_${livre.id}"),
                    ) {
                        Text(
                            text = stringResource(R.string.doc_preamble_title),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedBookCard(
    livre: LivreAvecNombre,
    isSelected: Boolean,
    onClick: () -> Unit,
    onEdit: (() -> Unit)?,
    onExport: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hymnal_cover)
    } else {
        null
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 0.5.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AsyncImage(
                model = R.drawable.img_hymnal_cover,
                contentDescription = livre.titre,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(76.dp)
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(10.dp)),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OfflineBadge()
                    if (livre.isCustom) {
                        Text(
                            text = "Personnel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Livre actif",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    text = livre.titre,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${livre.sousTitre} • ${livre.langue}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (livre.nombreTotalAttendu > 0) {
                    Spacer(modifier = Modifier.height(2.dp))
                    val progress = (livre.nombreContenus.toFloat() / livre.nombreTotalAttendu.toFloat())
                        .coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(99.dp)),
                    )
                    Text(
                        text = "${livre.nombreContenus} cantiques",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (onEdit != null || onExport != null || onDelete != null) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (onExport != null) {
                        IconButton(
                            onClick = onExport,
                            modifier = Modifier.testTag("export_doc_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FileUpload,
                                contentDescription = stringResource(R.string.backup_export_doc_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (onEdit != null) {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Modifier", modifier = Modifier.size(18.dp))
                        }
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Supprimer", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionTypeChip(
    icon: ImageVector,
    label: String,
    count: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    }
    val contentColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val secondaryContentColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 0.5.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                    count > 0 -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                color = contentColor,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = secondaryContentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

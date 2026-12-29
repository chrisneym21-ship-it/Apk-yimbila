package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ContenuAvecMeta
import com.example.data.local.LivreAvecNombre
import com.example.domain.SearchSortOrder
import com.example.ui.HymnalUiState
import com.example.ui.components.DidYouMeanBanner
import com.example.ui.components.EmptyStateView
import com.example.ui.components.HymnRowCard
import com.example.ui.components.OfflineBadge
import com.example.ui.components.QuickJumpDialog
import com.example.ui.components.TitleAutocompleteTray

@Composable
fun HomeScreen(
    state: HymnalUiState,
    onSearchQueryChange: (String) -> Unit,
    onSetSortOrder: (SearchSortOrder) -> Unit,
    onOpenHymn: (ContenuAvecMeta) -> Unit,
    onToggleFavorite: (ContenuAvecMeta) -> Unit,
    onPinToWorship: (ContenuAvecMeta) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenNewsList: () -> Unit,
    onOpenNewsDetail: (String) -> Unit,
    onSelectAllHymnals: () -> Unit,
    onSelectHymnal: (String) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    var showQuickJump by remember { mutableStateOf(false) }
    var showFilterMenu by remember { mutableStateOf(false) }

    val activeLivre = state.activeLivre
    val isAllHymnals = state.homeAllHymnals
    val isSearching = state.searchQuery.isNotBlank()

    val hymnalLivres = remember(state.livres) {
        state.livres.filter { it.type == "cantique" }
    }
    val allHymnalsTotal = remember(hymnalLivres) {
        hymnalLivres.sumOf { it.nombreContenus }
    }
    val allHymnalsContenus = remember(state.allGlobalContenus, isAllHymnals) {
        if (isAllHymnals) state.allGlobalContenus.filter { it.livreType == "cantique" } else emptyList()
    }

    // Scoped to the active document or all hymnals when the global cantiques filter is selected
    val activeFavorites = remember(state.favorites, activeLivre?.id, isAllHymnals) {
        when {
            isAllHymnals -> state.favorites.filter { it.livreType == "cantique" }
            activeLivre == null -> emptyList()
            else -> state.favorites.filter { it.livreId == activeLivre.id }
        }
    }
    val activeRecents = remember(state.recents, activeLivre?.id, isAllHymnals) {
        when {
            isAllHymnals -> state.recents.filter { it.livreType == "cantique" }
            activeLivre == null -> emptyList()
            else -> state.recents.filter { it.livreId == activeLivre.id }
        }
    }
    val quickShelf = remember(activeFavorites, activeRecents) {
        (activeFavorites + activeRecents).distinctBy { it.id }.take(8)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!isAllHymnals && activeLivre == null) {
                item(key = "no_active_doc") {
                    EmptyStateView(
                        icon = Icons.Outlined.LibraryBooks,
                        title = "Aucun ouvrage sélectionné",
                        body = "Ouvrez la Bibliothèque pour choisir le recueil, le règlement ou le texte à afficher ici.",
                        actionLabel = "Ouvrir la Bibliothèque",
                        onAction = onOpenLibrary,
                    )
                }
            } else {
                // Header card rendered instantly without transition lag
                if (!isSearching) {
                    item(key = "active_doc_header") {
                        if (isAllHymnals) {
                            AllHymnalsBanner(
                                totalCount = allHymnalsTotal,
                                hymnalCount = hymnalLivres.size,
                                onChangeDocument = onOpenLibrary,
                            )
                        } else if (activeLivre != null) {
                            ActiveDocumentBanner(
                                livre = activeLivre,
                                onChangeDocument = onOpenLibrary,
                            )
                        }
                    }
                }

                // Section Actualités (3 dernières annonces)
                if (!isSearching && state.latestAnnonces.isNotEmpty()) {
                    item(key = "home_news") {
                        HomeNewsSection(
                            annonces = state.latestAnnonces,
                            unreadCount = state.unreadAnnoncesCount,
                            onSeeAll = onOpenNewsList,
                            onOpenAnnonce = { annonce -> onOpenNewsDetail(annonce.id) },
                        )
                    }
                }

                // Search bar + hymnal filter dropdown + Quick Jump (#)
                item(key = "search_controls") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = onSearchQueryChange,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("search_input"),
                            placeholder = {
                                Text(
                                    text = if (isAllHymnals) {
                                        "Rechercher un numéro, titre ou parole…"
                                    } else {
                                        when (activeLivre?.type) {
                                            "reglement" -> "Rechercher un article, un mot-clé…"
                                            "bible" -> "Rechercher un verset, un chapitre…"
                                            "article" -> "Rechercher dans cet article…"
                                            else -> "Rechercher un numéro, titre ou parole…"
                                        }
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            trailingIcon = {
                                if (isSearching) {
                                    IconButton(
                                        onClick = { onSearchQueryChange("") },
                                        modifier = Modifier.testTag("search_clear_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.search_clear),
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                        )

                        if (hymnalLivres.isNotEmpty()) {
                            Box {
                                Surface(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { showFilterMenu = true }
                                        .testTag("home_filter_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isAllHymnals) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLowest
                                    },
                                    border = BorderStroke(
                                        width = if (isAllHymnals) 1.dp else 0.5.dp,
                                        color = if (isAllHymnals) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                    ),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = stringResource(R.string.home_filter_cd),
                                            tint = if (isAllHymnals) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = showFilterMenu,
                                    onDismissRequest = { showFilterMenu = false },
                                    modifier = Modifier.widthIn(min = 240.dp, max = 320.dp),
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.home_filter_all_hymnals),
                                                    fontWeight = if (isAllHymnals) FontWeight.SemiBold else FontWeight.Normal,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = allHymnalsTotal.toString(),
                                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isAllHymnals) Icons.Rounded.Check else Icons.Outlined.LibraryBooks,
                                                contentDescription = null,
                                                tint = if (isAllHymnals) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        },
                                        onClick = {
                                            showFilterMenu = false
                                            onSelectAllHymnals()
                                        },
                                        modifier = Modifier.testTag("home_filter_option_all"),
                                    )
                                    HorizontalDivider()
                                    hymnalLivres.forEach { hymnal ->
                                        val isCurrent = !isAllHymnals && activeLivre?.id == hymnal.id
                                        DropdownMenuItem(
                                            text = {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = hymnal.titre,
                                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = hymnal.nombreContenus.toString(),
                                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (isCurrent) Icons.Rounded.Check else Icons.Outlined.MusicNote,
                                                    contentDescription = null,
                                                    tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            },
                                            onClick = {
                                                showFilterMenu = false
                                                onSelectHymnal(hymnal.id)
                                            },
                                            modifier = Modifier.testTag("home_filter_option_${hymnal.id}"),
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showQuickJump = true }
                                .testTag("quick_jump_button"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primary,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Dialpad,
                                    contentDescription = "Recherche rapide par numéro ou titre",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }

                // Live typo correction banner ("Vouliez-vous dire…") + title prefix autocomplete
                if (isSearching && state.didYouMeanSuggestions.isNotEmpty()) {
                    item(key = "did_you_mean") {
                        DidYouMeanBanner(
                            suggestions = state.didYouMeanSuggestions,
                            onApplySuggestion = onSearchQueryChange,
                        )
                    }
                }

                if (isSearching && state.autocompleteTitles.isNotEmpty()) {
                    item(key = "autocomplete_tray") {
                        TitleAutocompleteTray(
                            suggestions = state.autocompleteTitles,
                            query = state.searchQuery,
                            showBookBadge = isAllHymnals,
                            onSelect = onOpenHymn,
                        )
                    }
                }

                // Favorites / Recent shelf strictly for this single active document
                if (!isSearching && quickShelf.isNotEmpty()) {
                    item(key = "quick_shelf") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "Favoris & récents",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(quickShelf, key = { "quick_${it.id}" }) { item ->
                                    Surface(
                                        modifier = Modifier
                                            .width(178.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { onOpenHymn(item) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                        border = BorderStroke(
                                            0.5.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                                        ),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Surface(
                                                modifier = Modifier.size(34.dp),
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = if (item.isArticle) "A${item.numero}" else item.numero.toString(),
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            fontFeatureSettings = "tnum",
                                                        ),
                                                        fontWeight = FontWeight.Medium,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    )
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.titre.ifBlank { item.displayLabel },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = item.displayLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Count + Sort toolbar
                item(key = "results_toolbar") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (isSearching) {
                                stringResource(R.string.search_results_count, state.searchResults.size)
                            } else if (isAllHymnals) {
                                "${state.searchResults.size} cantiques"
                            } else {
                                "${state.searchResults.size} ${activeLivre?.unitLabel.orEmpty()}"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (isSearching) {
                            val isByNumber = state.searchSortOrder == SearchSortOrder.NUMBER
                            IconButton(
                                onClick = {
                                    onSetSortOrder(
                                        if (isByNumber) SearchSortOrder.RELEVANCE else SearchSortOrder.NUMBER
                                    )
                                },
                                modifier = Modifier.testTag("toggle_sort_order"),
                            ) {
                                Icon(
                                    imageVector = if (isByNumber) Icons.Rounded.Tag else Icons.Rounded.SortByAlpha,
                                    contentDescription = stringResource(
                                        if (isByNumber) R.string.search_sort_number else R.string.search_sort_relevance
                                    ),
                                    tint = if (isByNumber) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }

                if (state.searchResults.isEmpty()) {
                    item(key = "empty_search") {
                        EmptyStateView(
                            icon = Icons.Rounded.SearchOff,
                            title = if (isSearching) "Aucun résultat dans cet ouvrage" else "Ouvrage vide",
                            body = if (isSearching) {
                                if (isAllHymnals) {
                                    "Essayez un autre numéro ou mot-clé dans tous les recueils."
                                } else {
                                    "Essayez un autre numéro ou mot-clé dans « ${activeLivre?.titre.orEmpty()} »."
                                }
                            } else {
                                "Ajoutez des éléments depuis la Bibliothèque pour commencer la lecture."
                            },
                            actionLabel = if (isSearching) stringResource(R.string.search_clear) else "Ouvrir la Bibliothèque",
                            onAction = {
                                if (isSearching) onSearchQueryChange("") else onOpenLibrary()
                            },
                        )
                    }
                } else {
                    items(
                        items = state.searchResults,
                        key = { it.contenu.id },
                    ) { result ->
                        HymnRowCard(
                            contenu = result.contenu,
                            matchReason = result.matchReason,
                            matchedSnippet = result.matchedSnippet,
                            highlightQuery = state.searchQuery,
                            showBookBadge = isAllHymnals,
                            onClick = { onOpenHymn(result.contenu) },
                            onToggleFavorite = { onToggleFavorite(result.contenu) },
                            onPinToWorship = { onPinToWorship(result.contenu) },
                        )
                    }
                }
            }
        }
    }

    if (showQuickJump && (isAllHymnals || activeLivre != null)) {
        QuickJumpDialog(
            allItems = if (isAllHymnals) allHymnalsContenus else state.allContenus,
            preferredLivreId = if (isAllHymnals) null else activeLivre?.id,
            searchIndex = if (isAllHymnals) state.allHymnalsSearchIndex else state.activeSearchIndex,
            onDismiss = { showQuickJump = false },
            onOpenItem = { item ->
                showQuickJump = false
                onOpenHymn(item)
            },
        )
    }
}

@Composable
private fun AllHymnalsBanner(
    totalCount: Int,
    hymnalCount: Int,
    onChangeDocument: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LibraryBooks,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.home_filter_all_hymnals),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                OfflineBadge()
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.home_filter_all_banner),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.home_filter_all_subtitle, totalCount, hymnalCount),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = onChangeDocument,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("home_change_book_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LibraryBooks,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Ouvrir la Bibliothèque",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveDocumentBanner(
    livre: LivreAvecNombre,
    onChangeDocument: () -> Unit,
) {
    val icon = when (livre.type) {
        "reglement" -> Icons.Outlined.Gavel
        "bible" -> Icons.Outlined.AutoStories
        "article" -> Icons.Outlined.Description
        else -> Icons.Outlined.MusicNote
    }
    val typeLabel = when (livre.type) {
        "reglement" -> "Règlement sélectionné"
        "bible" -> "Texte biblique sélectionné"
        "article" -> "Article sélectionné"
        else -> "Recueil sélectionné"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = typeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                OfflineBadge()
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = livre.titre,
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append("${livre.nombreContenus} ${livre.unitLabel}")
                        if (livre.editionDate.isNotBlank()) append(" • ${livre.editionDate}")
                        else if (livre.langue.isNotBlank()) append(" • ${livre.langue}")
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = onChangeDocument,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("home_change_book_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LibraryBooks,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Changer d'ouvrage",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

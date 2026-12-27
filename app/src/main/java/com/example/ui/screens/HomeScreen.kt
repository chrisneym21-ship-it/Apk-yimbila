package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Tag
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
    modifier: Modifier = Modifier,
) {
    var showQuickJump by remember { mutableStateOf(false) }

    val activeLivre = state.activeLivre
    val isSearching = state.searchQuery.isNotBlank()

    // Strictly scoped to the single document selected in Library
    val activeFavorites = remember(state.favorites, activeLivre?.id) {
        if (activeLivre == null) emptyList()
        else state.favorites.filter { it.livreId == activeLivre.id }
    }
    val activeRecents = remember(state.recents, activeLivre?.id) {
        if (activeLivre == null) emptyList()
        else state.recents.filter { it.livreId == activeLivre.id }
    }
    val quickShelf = remember(activeFavorites, activeRecents) {
        (activeFavorites + activeRecents).distinctBy { it.id }.take(8)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (activeLivre == null) {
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
                // Quiet unslop/hallmark header card for the single active document
                item(key = "active_doc_header") {
                    AnimatedVisibility(
                        visible = !isSearching,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        ActiveDocumentBanner(
                            livre = activeLivre,
                            onChangeDocument = onOpenLibrary,
                        )
                    }
                }

                // In-document search + Quick Jump (#) scoped strictly to activeLivre
                item(key = "search_controls") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = onSearchQueryChange,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("search_input"),
                            placeholder = {
                                Text(
                                    text = when (activeLivre.type) {
                                        "reglement" -> "Rechercher un article, un mot-clé…"
                                        "bible" -> "Rechercher un verset, un chapitre…"
                                        "article" -> "Rechercher dans cet article…"
                                        else -> "Rechercher un numéro, titre ou parole…"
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
                            showBookBadge = false,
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
                            } else {
                                "${state.searchResults.size} ${activeLivre.unitLabel}"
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
                                "Essayez un autre numéro ou mot-clé dans « ${activeLivre.titre} »."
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
                            showBookBadge = false,
                            onClick = { onOpenHymn(result.contenu) },
                            onToggleFavorite = { onToggleFavorite(result.contenu) },
                            onPinToWorship = { onPinToWorship(result.contenu) },
                        )
                    }
                }
            }
        }
    }

    if (showQuickJump && activeLivre != null) {
        QuickJumpDialog(
            allItems = state.allContenus,
            preferredLivreId = activeLivre.id,
            searchIndex = state.activeSearchIndex,
            onDismiss = { showQuickJump = false },
            onOpenItem = { item ->
                showQuickJump = false
                onOpenHymn(item)
            },
        )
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

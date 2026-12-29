package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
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
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CategorieAvecNombre
import com.example.data.local.ContenuAvecMeta
import com.example.ui.HymnalUiState
import com.example.ui.components.DocumentTextSheet
import com.example.ui.components.HymnRowCard

@Composable
fun CategoriesScreen(
    state: HymnalUiState,
    onOpenHymn: (ContenuAvecMeta) -> Unit,
    onToggleFavorite: (ContenuAvecMeta) -> Unit,
    onPinToWorship: (ContenuAvecMeta) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val activeLivre = state.activeLivre
    val isReglement = activeLivre?.type == "reglement"
    var showPreambleSheet by remember { mutableStateOf(false) }

    val defaultExpanded = state.categories.firstOrNull { it.nombreContenus > 0 }?.id.orEmpty()
    var expandedCatId by rememberSaveable(activeLivre?.id) { mutableStateOf(defaultExpanded) }
    var expandedChapitreKey by rememberSaveable(activeLivre?.id) { mutableStateOf("") }
    var expandedSectionKey by rememberSaveable(activeLivre?.id) { mutableStateOf("") }
    val itemsByCategory = remember(state.allContenus) {
        state.allContenus.groupBy { it.categorieId }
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(
                            if (isReglement) R.string.nav_summary else R.string.categories_title
                        ),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (isReglement) {
                            stringResource(
                                R.string.doc_summary_subtitle,
                                state.categories.size,
                                state.allContenus.size,
                            )
                        } else {
                            "${state.categories.size} grandes sections • ${state.allContenus.size} cantiques • ${activeLivre?.titre.orEmpty()}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Pinned Preamble card for regulation documents
            if (isReglement && !activeLivre?.preambule.isNullOrBlank()) {
                item(key = "preamble_pinned") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { showPreambleSheet = true }
                            .testTag("preamble_pinned_card"),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Surface(
                                modifier = Modifier.size(44.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.tertiary,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Gavel,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.doc_preamble_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                                Text(
                                    text = activeLivre.preambule.lineSequence().firstOrNull().orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }
            }

            items(state.categories, key = { it.id }) { category ->
                val isExpanded = expandedCatId == category.id
                val categoryItems = itemsByCategory[category.id].orEmpty()

                if (isReglement) {
                    ReglementTitreAccordion(
                        category = category,
                        isExpanded = isExpanded,
                        articles = categoryItems,
                        expandedChapitreKey = expandedChapitreKey,
                        expandedSectionKey = expandedSectionKey,
                        onToggleTitre = {
                            expandedCatId = if (isExpanded) "" else category.id
                        },
                        onToggleChapitre = { key ->
                            expandedChapitreKey = if (expandedChapitreKey == key) "" else key
                        },
                        onToggleSection = { key ->
                            expandedSectionKey = if (expandedSectionKey == key) "" else key
                        },
                        onOpenArticle = onOpenHymn,
                        onToggleFavorite = onToggleFavorite,
                        onPinToWorship = onPinToWorship,
                    )
                } else {
                    CategoryAccordionCard(
                        category = category,
                        isExpanded = isExpanded,
                        hymns = categoryItems,
                        expandedSubThemeKey = expandedChapitreKey,
                        onToggleExpand = {
                            expandedCatId = if (isExpanded) "" else category.id
                        },
                        onToggleSubTheme = { key ->
                            expandedChapitreKey = if (expandedChapitreKey == key) "" else key
                        },
                        onOpenHymn = onOpenHymn,
                        onToggleFavorite = onToggleFavorite,
                        onPinToWorship = onPinToWorship,
                    )
                }
            }

            // Bottom adoption/origin mention for documents that provide one
            if (!activeLivre?.mentionFinale.isNullOrBlank()) {
                item(key = "mention_finale") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(
                                        if (isReglement) R.string.doc_mention_title else R.string.reader_origin_note_title
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = activeLivre.mentionFinale,
                                style = MaterialTheme.typography.bodySmall,
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPreambleSheet && activeLivre != null) {
        DocumentTextSheet(
            title = stringResource(R.string.doc_preamble_title),
            subtitle = activeLivre.titre,
            bodyText = activeLivre.preambule,
            mentionFinale = activeLivre.mentionFinale.ifBlank { null },
            onDismiss = { showPreambleSheet = false },
        )
    }
}

@Composable
private fun ReglementTitreAccordion(
    category: CategorieAvecNombre,
    isExpanded: Boolean,
    articles: List<ContenuAvecMeta>,
    expandedChapitreKey: String,
    expandedSectionKey: String,
    onToggleTitre: () -> Unit,
    onToggleChapitre: (String) -> Unit,
    onToggleSection: (String) -> Unit,
    onOpenArticle: (ContenuAvecMeta) -> Unit,
    onToggleFavorite: (ContenuAvecMeta) -> Unit,
    onPinToWorship: (ContenuAvecMeta) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Level 1: TITRE
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onToggleTitre)
                .testTag("titre_card_${category.ordre}"),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(
                width = if (isExpanded) 1.dp else 0.5.dp,
                color = if (isExpanded) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
            ),
            tonalElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = category.numeroRomain.replace("TITRE ", ""),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = category.titre,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = stringResource(R.string.doc_articles_badge, category.nombreContenus),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(animationSpec = spring()),
            exit = shrinkVertically(animationSpec = spring()),
        ) {
            val groupedByChapitre = remember(articles) {
                articles.groupBy { it.chapitre.trim() }
            }

            Column(
                modifier = Modifier.padding(start = 10.dp, end = 2.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                groupedByChapitre.forEach { (chapitreName, chapArticles) ->
                    if (chapitreName.isBlank()) {
                        // Direct articles under TITRE (no chapitre)
                        chapArticles.forEach { article ->
                            HymnRowCard(
                                contenu = article,
                                onClick = { onOpenArticle(article) },
                                onToggleFavorite = { onToggleFavorite(article) },
                                onPinToWorship = { onPinToWorship(article) },
                            )
                        }
                    } else {
                        // Level 2: CHAPITRE
                        val chapKey = "${category.id}|$chapitreName"
                        val isChapExpanded = expandedChapitreKey == chapKey
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onToggleChapitre(chapKey) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                0.5.dp,
                                if (isChapExpanded) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = chapitreName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${chapArticles.size} article(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    imageVector = if (isChapExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = isChapExpanded,
                            enter = expandVertically(animationSpec = spring()),
                            exit = shrinkVertically(animationSpec = spring()),
                        ) {
                            val groupedBySection = remember(chapArticles) {
                                chapArticles.groupBy { it.section.trim() }
                            }
                            Column(
                                modifier = Modifier.padding(start = 10.dp, bottom = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                groupedBySection.forEach { (sectionName, secArticles) ->
                                    if (sectionName.isBlank()) {
                                        secArticles.forEach { article ->
                                            HymnRowCard(
                                                contenu = article,
                                                onClick = { onOpenArticle(article) },
                                                onToggleFavorite = { onToggleFavorite(article) },
                                                onPinToWorship = { onPinToWorship(article) },
                                            )
                                        }
                                    } else {
                                        // Level 3: SECTION
                                        val secKey = "$chapKey|$sectionName"
                                        val isSecExpanded = expandedSectionKey == secKey
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { onToggleSection(secKey) },
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = sectionName,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                    )
                                                    Text(
                                                        text = "${secArticles.size} article(s)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Icon(
                                                    imageVector = if (isSecExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }

                                        AnimatedVisibility(
                                            visible = isSecExpanded,
                                            enter = expandVertically(animationSpec = spring()),
                                            exit = shrinkVertically(animationSpec = spring()),
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(start = 6.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                secArticles.forEach { article ->
                                                    HymnRowCard(
                                                        contenu = article,
                                                        onClick = { onOpenArticle(article) },
                                                        onToggleFavorite = { onToggleFavorite(article) },
                                                        onPinToWorship = { onPinToWorship(article) },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryAccordionCard(
    category: CategorieAvecNombre,
    isExpanded: Boolean,
    hymns: List<ContenuAvecMeta>,
    expandedSubThemeKey: String,
    onToggleExpand: () -> Unit,
    onToggleSubTheme: (String) -> Unit,
    onOpenHymn: (ContenuAvecMeta) -> Unit,
    onToggleFavorite: (ContenuAvecMeta) -> Unit,
    onPinToWorship: (ContenuAvecMeta) -> Unit,
) {
    val hasItems = category.nombreContenus > 0

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onToggleExpand)
                .testTag("category_card_${category.numeroRomain}"),
            shape = RoundedCornerShape(20.dp),
            color = if (hasItems) {
                MaterialTheme.colorScheme.surfaceContainerLowest
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f)
            },
            border = BorderStroke(
                width = if (isExpanded) 1.dp else 0.5.dp,
                color = if (isExpanded) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                },
            ),
            tonalElevation = if (hasItems) 2.dp else 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = if (hasItems) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = category.numeroRomain,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (hasItems) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = category.titre,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (hasItems) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (hasItems) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ) {
                        Text(
                            text = if (hasItems) {
                                stringResource(R.string.categories_loaded_count, category.nombreContenus)
                            } else {
                                stringResource(R.string.categories_pending)
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasItems) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(animationSpec = spring()),
            exit = shrinkVertically(animationSpec = spring()),
        ) {
            if (hymns.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoStories,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.categories_empty_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.categories_empty_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                val hasSubThemes = remember(hymns) { hymns.any { it.chapitre.isNotBlank() } }
                if (!hasSubThemes) {
                    Column(
                        modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        hymns.forEach { hymn ->
                            HymnRowCard(
                                contenu = hymn,
                                onClick = { onOpenHymn(hymn) },
                                onToggleFavorite = { onToggleFavorite(hymn) },
                                onPinToWorship = { onPinToWorship(hymn) },
                            )
                        }
                    }
                } else {
                    val groupedBySubTheme = remember(hymns) {
                        val numberPrefix = Regex("^(\\d+)\\.")
                        hymns.groupBy { it.chapitre.trim() }
                            .entries
                            .sortedBy { (name, _) ->
                                numberPrefix.find(name)?.groupValues?.get(1)?.toIntOrNull() ?: Int.MAX_VALUE
                            }
                    }
                    Column(
                        modifier = Modifier.padding(start = 10.dp, end = 2.dp, bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        groupedBySubTheme.forEach { (subTheme, subHymns) ->
                            if (subTheme.isBlank()) {
                                subHymns.forEach { hymn ->
                                    HymnRowCard(
                                        contenu = hymn,
                                        onClick = { onOpenHymn(hymn) },
                                        onToggleFavorite = { onToggleFavorite(hymn) },
                                        onPinToWorship = { onPinToWorship(hymn) },
                                    )
                                }
                            } else {
                                val subKey = "${category.id}|$subTheme"
                                val isSubExpanded = expandedSubThemeKey == subKey
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onToggleSubTheme(subKey) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(
                                        0.5.dp,
                                        if (isSubExpanded) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                        },
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = subTheme,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "${subHymns.size} cantique(s)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isSubExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                AnimatedVisibility(
                                    visible = isSubExpanded,
                                    enter = expandVertically(animationSpec = spring()),
                                    exit = shrinkVertically(animationSpec = spring()),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(start = 6.dp, bottom = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        subHymns.forEach { hymn ->
                                            HymnRowCard(
                                                contenu = hymn,
                                                onClick = { onOpenHymn(hymn) },
                                                onToggleFavorite = { onToggleFavorite(hymn) },
                                                onPinToWorship = { onPinToWorship(hymn) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

package com.example.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.data.local.ContenuAvecMeta
import com.example.data.local.ListeCulteAvecNombre
import com.example.domain.HymnSearchEngine
import com.example.domain.HymnalSearchIndex
import com.example.ui.theme.LoraFontFamily

@Composable
fun OfflineBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.CloudOff,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Text(
                text = stringResource(R.string.badge_offline),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
    }
}

@Composable
fun HymnRowCard(
    contenu: ContenuAvecMeta,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPinToWorship: () -> Unit,
    modifier: Modifier = Modifier,
    matchReason: String? = null,
    matchedSnippet: String? = null,
    highlightQuery: String = "",
    showBookBadge: Boolean = false,
) {
    val favColor by animateColorAsState(
        targetValue = if (contenu.estFavori) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "favColor",
    )

    val isArticle = contenu.isArticle
    val badgeBg = if (isArticle) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val badgeFg = if (isArticle) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(if (isArticle) "article_card_${contenu.id}" else "hymn_card_${contenu.numero}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Hymn number or Article badge
            Surface(
                modifier = Modifier.size(46.dp),
                shape = RoundedCornerShape(14.dp),
                color = badgeBg,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isArticle) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "ART.",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = badgeFg.copy(alpha = 0.85f),
                            )
                            Text(
                                text = contenu.numero.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = badgeFg,
                            )
                        }
                    } else {
                        Text(
                            text = contenu.numero.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val cardTitle = if (isArticle && contenu.titre.isNotBlank() && contenu.titre != contenu.displayLabel) {
                    contenu.titre
                } else if (isArticle) {
                    contenu.texte.lineSequence().firstOrNull { it.isNotBlank() }?.take(90) ?: contenu.displayLabel
                } else {
                    contenu.titre
                }

                val highlightFg = MaterialTheme.colorScheme.primary
                val highlightBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                val titleAnnotated = remember(cardTitle, highlightQuery, highlightFg, highlightBg) {
                    buildHighlightedText(cardTitle, highlightQuery, highlightFg, highlightBg)
                }

                Text(
                    text = titleAnnotated,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isArticle) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.88f)
                        },
                    ) {
                        val badgeText = when {
                            isArticle -> contenu.shortDocBadge
                            showBookBadge -> "${contenu.shortDocBadge} • ${contenu.categorieRomain}"
                            else -> contenu.categorieRomain
                        }
                        Text(
                            text = badgeText,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isArticle) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                        )
                    }

                    val metaText = if (isArticle) {
                        contenu.chapitre.ifBlank {
                            contenu.categorieRomain
                        }
                    } else {
                        buildString {
                            if (!contenu.auteur.isNullOrBlank()) {
                                append(contenu.auteur)
                            } else {
                                append("Section ${contenu.categorieRomain}")
                            }
                            if (contenu.pages.isNotBlank()) {
                                append(" • p. ${contenu.pages}")
                            }
                        }
                    }
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!matchedSnippet.isNullOrBlank()) {
                    val snippetAnnotated = remember(matchedSnippet, highlightQuery, highlightFg, highlightBg) {
                        buildHighlightedText("« $matchedSnippet »", highlightQuery, highlightFg, highlightBg)
                    }
                    Text(
                        text = snippetAnnotated,
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else if (!matchReason.isNullOrBlank() && matchReason != "Titre") {
                    Text(
                        text = matchReason,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 48dp touch target actions
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag(if (isArticle) "fav_art_${contenu.id}" else "fav_button_${contenu.numero}"),
            ) {
                Icon(
                    imageVector = if (contenu.estFavori) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (contenu.estFavori) {
                        stringResource(R.string.reader_favorite_remove)
                    } else {
                        stringResource(R.string.reader_favorite_add)
                    },
                    tint = favColor,
                    modifier = Modifier.size(22.dp),
                )
            }

            if (!isArticle) {
                IconButton(
                    onClick = onPinToWorship,
                    modifier = Modifier.testTag("pin_button_${contenu.numero}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BookmarkAdd,
                        contentDescription = stringResource(R.string.reader_pin_culte),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier.size(72.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Text(actionLabel)
            }
        }
    }
}

private fun buildHighlightedText(
    text: String,
    query: String,
    highlightColor: Color,
    highlightBg: Color,
) = buildAnnotatedString {
    append(text)
    if (query.isBlank()) return@buildAnnotatedString
    val ranges = HymnSearchEngine.findHighlightRanges(text, query)
    for (range in ranges) {
        if (range.first >= 0 && range.last < text.length && range.first <= range.last) {
            addStyle(
                style = SpanStyle(
                    color = highlightColor,
                    background = highlightBg,
                    fontWeight = FontWeight.Bold,
                ),
                start = range.first,
                end = range.last + 1,
            )
        }
    }
}

@Composable
fun QuickJumpDialog(
    allItems: List<ContenuAvecMeta>,
    preferredLivreId: String?,
    onDismiss: () -> Unit,
    onOpenItem: (ContenuAvecMeta) -> Unit,
    searchIndex: HymnalSearchIndex? = null,
) {
    var input by remember { mutableStateOf("") }
    val resolvedIndex = searchIndex ?: remember(allItems) { HymnalSearchIndex.build(allItems) }
    val trimmedInput = input.trim()
    val outcome = remember(resolvedIndex, trimmedInput, preferredLivreId) {
        if (trimmedInput.isEmpty()) {
            null
        } else {
            HymnSearchEngine.findQuickJumpSmart(resolvedIndex, trimmedInput, preferredLivreId)
        }
    }
    val matches = remember(outcome) { outcome?.results?.take(8)?.map { it.contenu }.orEmpty() }
    val didYouMean = outcome?.didYouMeanSuggestions.orEmpty()

    fun submit() {
        val first = matches.firstOrNull()
        if (first != null) {
            onOpenItem(first)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Dialpad,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = "Accès rapide",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.take(40) },
                    label = { Text("Numéro ou début du titre") },
                    placeholder = { Text("Ex. 65, 113, Mvu, Yikan…") },
                    singleLine = true,
                    trailingIcon = {
                        if (input.isNotEmpty()) {
                            IconButton(onClick = { input = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Effacer",
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = { submit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_jump_input"),
                )

                if (trimmedInput.isNotEmpty()) {
                    if (didYouMean.isNotEmpty()) {
                        DidYouMeanBanner(
                            suggestions = didYouMean,
                            onApplySuggestion = { input = it },
                        )
                    }

                    if (matches.isEmpty()) {
                        Text(
                            text = stringResource(R.string.quick_jump_none),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.quick_jump_matches_count, outcome?.results?.size ?: matches.size),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val highlightFg = MaterialTheme.colorScheme.primary
                        val highlightBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        matches.forEach { item ->
                            val titleText = item.titre.ifBlank { item.livreTitre }
                            val titleAnnotated = remember(titleText, trimmedInput, highlightFg, highlightBg) {
                                buildHighlightedText(titleText, trimmedInput, highlightFg, highlightBg)
                            }
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenItem(item) }
                                    .testTag("quick_jump_match_${item.id}"),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (item.isArticle) {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer
                                        },
                                    ) {
                                        Text(
                                            text = if (item.isArticle) "A${item.numero}" else item.numero.toString(),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.Medium,
                                            color = if (item.isArticle) {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            },
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = titleAnnotated,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${item.shortDocBadge} • ${item.displayLabel}",
                                            style = MaterialTheme.typography.bodySmall,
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
        },
        confirmButton = {
            Button(
                onClick = { submit() },
                enabled = matches.isNotEmpty(),
                modifier = Modifier.testTag("quick_jump_confirm"),
            ) {
                Text(stringResource(R.string.quick_jump_open))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentTextSheet(
    title: String,
    subtitle: String,
    bodyText: String,
    mentionFinale: String? = null,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 22.dp, end = 22.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        modifier = Modifier.size(40.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Gavel,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            bodyText.trim().split(Regex("\\n\\s*\\n+")).forEach { paragraph ->
                if (paragraph.isNotBlank()) {
                    Text(
                        text = paragraph.trim(),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = LoraFontFamily,
                            lineHeight = 26.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (!mentionFinale.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = mentionFinale,
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PinToWorshipDialog(
    contenu: ContenuAvecMeta,
    listes: List<ListeCulteAvecNombre>,
    onDismiss: () -> Unit,
    onPinExisting: (listeId: Long, note: String) -> Unit,
    onCreateAndPin: (nom: String, dateLabel: String, note: String) -> Unit,
) {
    val roles = listOf("Entrée", "Louange", "Offrandes", "Prédication", "Envoi")
    var selectedRole by remember { mutableStateOf("Louange") }
    var customRole by remember { mutableStateOf("") }
    var createNewMode by remember { mutableStateOf(listes.isEmpty()) }
    var selectedListeId by remember { mutableLongStateOf(listes.firstOrNull()?.id ?: -1L) }
    var newListName by remember { mutableStateOf("") }
    var newListDate by remember { mutableStateOf("Dimanche") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.QueueMusic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = "Épingler ${contenu.displayLabel}",
                style = MaterialTheme.typography.headlineMedium,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = contenu.titre,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = "Moment du culte",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    roles.forEach { role ->
                        FilterChip(
                            selected = selectedRole == role && customRole.isBlank(),
                            onClick = {
                                selectedRole = role
                                customRole = ""
                            },
                            label = { Text(role) },
                        )
                    }
                }
                OutlinedTextField(
                    value = customRole,
                    onValueChange = { customRole = it },
                    label = { Text(stringResource(R.string.worship_role_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (!createNewMode && listes.isNotEmpty()) {
                    Text(
                        text = "Choisir une liste",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listes.forEach { liste ->
                            val isSelected = liste.id == selectedListeId
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedListeId = liste.id },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = liste.nom,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${liste.dateLabel} • ${liste.nombreItems} cantique(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    TextButton(
                        onClick = { createNewMode = true },
                        contentPadding = PaddingValues(horizontal = 4.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.worship_new_list))
                    }
                } else {
                    OutlinedTextField(
                        value = newListName,
                        onValueChange = { newListName = it },
                        label = { Text(stringResource(R.string.worship_list_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newListDate,
                        onValueChange = { newListDate = it },
                        label = { Text(stringResource(R.string.worship_list_date_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val role = customRole.trim().ifBlank { selectedRole }
                    if (createNewMode) {
                        if (newListName.isNotBlank()) {
                            onCreateAndPin(newListName, newListDate, role)
                        }
                    } else if (selectedListeId > 0) {
                        onPinExisting(selectedListeId, role)
                    }
                },
                enabled = if (createNewMode) newListName.isNotBlank() else selectedListeId > 0,
                modifier = Modifier.testTag("pin_dialog_confirm"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

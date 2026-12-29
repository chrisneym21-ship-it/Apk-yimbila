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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.data.local.ListeCulteAvecNombre
import com.example.data.local.ListeCulteItemDetail
import com.example.ui.HymnalUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.HymnRowCard

@Composable
fun WorshipScreen(
    state: HymnalUiState,
    onOpenHymn: (ContenuAvecMeta) -> Unit,
    onOpenWorshipQueue: (listeId: Long, startContenuId: String) -> Unit,
    onToggleFavorite: (ContenuAvecMeta) -> Unit,
    onPinToWorship: (ContenuAvecMeta) -> Unit,
    onCreateListe: (nom: String, dateLabel: String) -> Unit,
    onDeleteListe: (listeId: Long, nom: String) -> Unit,
    onRemoveItem: (itemId: Long) -> Unit,
    onMoveItem: (items: List<ListeCulteItemDetail>, fromIndex: Int, toIndex: Int) -> Unit,
    onAddHymnToListe: (listeId: Long, contenu: ContenuAvecMeta, note: String) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Listes, 1 = Favoris
    var showCreateDialog by remember { mutableStateOf(false) }
    var listToDelete by remember { mutableStateOf<ListeCulteAvecNombre?>(null) }
    var pickerTargetListe by remember { mutableStateOf<ListeCulteAvecNombre?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.worship_title),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            modifier = Modifier.testTag("worship_tab_lists"),
                            label = { Text(stringResource(R.string.worship_tab_lists)) },
                        )
                        SegmentedButton(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.testTag("worship_tab_favorites"),
                            label = {
                                Text(stringResource(R.string.worship_tab_favorites, state.favorites.size))
                            },
                        )
                    }
                }
            }

            if (selectedTab == 0) {
                if (state.listesCulte.isEmpty()) {
                    item(key = "empty_lists") {
                        EmptyStateView(
                            icon = Icons.Rounded.QueueMusic,
                            title = "Aucune liste de culte",
                            body = "Créez une liste pour épingler les cantiques prévus et passer de l'un à l'autre en un clic.",
                            actionLabel = stringResource(R.string.worship_new_list),
                            onAction = { showCreateDialog = true },
                        )
                    }
                } else {
                    items(state.listesCulte, key = { "liste_${it.id}" }) { liste ->
                        val items = state.listeItemsMap[liste.id].orEmpty()
                        WorshipListCard(
                            liste = liste,
                            items = items,
                            onStartService = {
                                items.firstOrNull()?.let { first ->
                                    onOpenWorshipQueue(liste.id, first.contenuId)
                                }
                            },
                            onOpenItem = { item ->
                                onOpenWorshipQueue(liste.id, item.contenuId)
                            },
                            onMoveUp = { idx -> onMoveItem(items, idx, idx - 1) },
                            onMoveDown = { idx -> onMoveItem(items, idx, idx + 1) },
                            onRemoveItem = { item -> onRemoveItem(item.itemId) },
                            onAddHymns = { pickerTargetListe = liste },
                            onDeleteList = { listToDelete = liste },
                        )
                    }
                }
            } else {
                if (state.favorites.isEmpty()) {
                    item(key = "empty_favorites") {
                        EmptyStateView(
                            icon = Icons.Outlined.FavoriteBorder,
                            title = stringResource(R.string.worship_empty_favorites_title),
                            body = stringResource(R.string.worship_empty_favorites_body),
                        )
                    }
                } else {
                    items(state.favorites, key = { "fav_${it.id}" }) { fav ->
                        HymnRowCard(
                            contenu = fav,
                            onClick = { onOpenHymn(fav) },
                            onToggleFavorite = { onToggleFavorite(fav) },
                            onPinToWorship = { onPinToWorship(fav) },
                        )
                    }
                }
            }
        }

        if (selectedTab == 0) {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.worship_new_list)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("create_worship_list_fab"),
            )
        }
    }

    if (showCreateDialog) {
        CreateWorshipListDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { nom, date ->
                showCreateDialog = false
                onCreateListe(nom, date)
            },
        )
    }

    listToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { listToDelete = null },
            title = { Text(stringResource(R.string.worship_delete_list)) },
            text = { Text("Voulez-vous supprimer la liste « ${target.nom} » ? Les cantiques resteront disponibles dans le recueil.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteListe(target.id, target.nom)
                        listToDelete = null
                    }
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { listToDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    pickerTargetListe?.let { target ->
        val hymnals = remember(state.livres) {
            state.livres.filter { it.type == "cantique" }
        }
        val allHymns = remember(state.allGlobalContenus) {
            state.allGlobalContenus.filter { it.isHymn }
        }
        val existingIds = remember(state.listeItemsMap, target.id) {
            state.listeItemsMap[target.id].orEmpty().map { it.contenuId }.toSet()
        }
        WorshipHymnPickerSheet(
            listeNom = target.nom,
            hymnals = hymnals,
            allHymns = allHymns,
            existingContenuIds = existingIds,
            onAddHymn = { hymn, role -> onAddHymnToListe(target.id, hymn, role) },
            onDismiss = { pickerTargetListe = null },
        )
    }
}

@Composable
private fun WorshipListCard(
    liste: ListeCulteAvecNombre,
    items: List<ListeCulteItemDetail>,
    onStartService: () -> Unit,
    onOpenItem: (ListeCulteItemDetail) -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onRemoveItem: (ListeCulteItemDetail) -> Unit,
    onAddHymns: () -> Unit,
    onDeleteList: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("worship_list_card_${liste.id}"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        tonalElevation = 2.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = liste.nom,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${liste.dateLabel} • ${items.size} cantique(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDeleteList) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.worship_delete_list),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (items.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onStartService,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("start_service_button_${liste.id}"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.worship_start_service))
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onAddHymns)
                            .testTag("add_hymns_to_liste_${liste.id}"),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Ajouter", modifier = Modifier.size(18.dp))
                            Text("Chants", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                items.forEachIndexed { idx, item ->
                    if (idx > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenItem(item) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            modifier = Modifier.size(34.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = item.numero.toString(),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = item.shortSourceBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                if (item.note.isNotBlank()) {
                                    Text(
                                        text = "• ${item.note}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (item.estArchive) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier.testTag("worship_archived_badge_${item.contenuId}"),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.worship_item_archived),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = item.titre,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = if (item.estArchive) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (idx > 0) {
                            IconButton(onClick = { onMoveUp(idx) }) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Monter",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (idx < items.lastIndex) {
                            IconButton(onClick = { onMoveDown(idx) }) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = "Descendre",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        IconButton(onClick = { onRemoveItem(item) }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.worship_remove_item),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.worship_empty_list),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onAddHymns,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_hymns_to_liste_${liste.id}"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ajouter des chants")
                }
            }
        }
    }
}

@Composable
private fun CreateWorshipListDialog(
    onDismiss: () -> Unit,
    onCreate: (nom: String, dateLabel: String) -> Unit,
) {
    var nom by remember { mutableStateOf("") }
    var dateLabel by remember { mutableStateOf("Dimanche") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.worship_create_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nom,
                    onValueChange = { nom = it },
                    label = { Text(stringResource(R.string.worship_list_name_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_worship_list_name"),
                )
                OutlinedTextField(
                    value = dateLabel,
                    onValueChange = { dateLabel = it },
                    label = { Text(stringResource(R.string.worship_list_date_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(nom, dateLabel) },
                enabled = nom.isNotBlank(),
                modifier = Modifier.testTag("confirm_create_worship_list"),
            ) {
                Text(stringResource(R.string.action_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

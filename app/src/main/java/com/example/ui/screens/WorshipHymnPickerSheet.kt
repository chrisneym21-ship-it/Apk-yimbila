package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ContenuAvecMeta
import com.example.data.local.LivreAvecNombre
import com.example.domain.HymnalSearchIndex
import com.example.ui.components.DidYouMeanBanner
import com.example.ui.components.TitleAutocompleteTray

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorshipHymnPickerSheet(
    listeNom: String,
    hymnals: List<LivreAvecNombre>,
    allHymns: List<ContenuAvecMeta>,
    existingContenuIds: Set<String>,
    onAddHymn: (ContenuAvecMeta, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var selectedLivreId by remember { mutableStateOf<String?>(null) } // null = all hymnals
    var selectedRole by remember { mutableStateOf("Louange") }
    val roles = remember {
        listOf("Entrée", "Louange", "Pardon", "Parole", "Offrandes", "Sainte Cène", "Envoi")
    }

    val pickerIndex = remember(allHymns, selectedLivreId) {
        val byBook = if (selectedLivreId == null) allHymns else allHymns.filter { it.livreId == selectedLivreId }
        HymnalSearchIndex.build(byBook)
    }
    val searchOutcome = remember(pickerIndex, query) {
        pickerIndex.search(query)
    }
    val filteredResults = remember(searchOutcome) {
        searchOutcome.results.take(120)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .navigationBarsPadding(),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ajouter des chants",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Liste : $listeNom",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("picker_close_button"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search across selected or all hymnals
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Numéro, titre ou parole…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotBlank()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Effacer")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("picker_search_input"),
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Multi-hymnal filter strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedLivreId == null,
                    onClick = { selectedLivreId = null },
                    label = { Text("Tous (${allHymns.size})") },
                    modifier = Modifier.testTag("picker_filter_all"),
                )
                hymnals.forEach { livre ->
                    FilterChip(
                        selected = selectedLivreId == livre.id,
                        onClick = { selectedLivreId = livre.id },
                        label = { Text("${livre.shortBadge} (${livre.nombreContenus})") },
                        modifier = Modifier.testTag("picker_filter_${livre.id}"),
                    )
                }
            }

            // Liturgical moment selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Moment :",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                roles.forEach { role ->
                    val selected = selectedRole == role
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedRole = role },
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Text(
                            text = role,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(top = 6.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                thickness = 0.5.dp,
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (query.isNotBlank() && searchOutcome.didYouMeanSuggestions.isNotEmpty()) {
                    item(key = "picker_did_you_mean") {
                        DidYouMeanBanner(
                            suggestions = searchOutcome.didYouMeanSuggestions,
                            onApplySuggestion = { query = it },
                        )
                    }
                }
                if (query.isNotBlank() && searchOutcome.autocompleteTitles.isNotEmpty()) {
                    item(key = "picker_autocomplete") {
                        TitleAutocompleteTray(
                            suggestions = searchOutcome.autocompleteTitles,
                            query = query,
                            showBookBadge = selectedLivreId == null,
                            headerLabel = "Ajout rapide par titre",
                            testTagPrefix = "picker_auto",
                            onSelect = { hymn -> onAddHymn(hymn, selectedRole) },
                        )
                    }
                }
                items(
                    items = filteredResults,
                    key = { "pick_${it.contenu.id}" },
                ) { result ->
                    val hymn = result.contenu
                    val alreadyIn = hymn.id in existingContenuIds
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onAddHymn(hymn, selectedRole) }
                            .testTag("picker_add_${hymn.id}"),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(
                            0.5.dp,
                            if (alreadyIn) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                modifier = Modifier.size(40.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = hymn.numero.toString(),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = hymn.titre,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${hymn.shortDocBadge} • ${hymn.auteur ?: hymn.categorieRomain}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Surface(
                                modifier = Modifier.size(34.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = if (alreadyIn) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary,
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (alreadyIn) Icons.Rounded.Check else Icons.Rounded.Add,
                                        contentDescription = if (alreadyIn) "Ajouté" else "Ajouter",
                                        tint = if (alreadyIn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp),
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

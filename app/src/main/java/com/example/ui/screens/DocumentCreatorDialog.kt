package com.example.ui.screens

import com.example.R

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.CustomDocumentDraft
import com.example.domain.CustomEntryDraft
import com.example.domain.DocumentTemplateType
import java.util.UUID

@Composable
fun DocumentCreatorDialog(
    initialDraft: CustomDocumentDraft,
    onDismiss: () -> Unit,
    onSave: (CustomDocumentDraft, Boolean) -> Unit,
) {
    val isEditing = initialDraft.existingLivreId != null
    var templateType by remember(initialDraft) { mutableStateOf(initialDraft.templateType) }
    var titre by remember(initialDraft) { mutableStateOf(initialDraft.titre) }
    var sousTitre by remember(initialDraft) { mutableStateOf(initialDraft.sousTitre) }
    var langue by remember(initialDraft) { mutableStateOf(initialDraft.langue.ifBlank { initialDraft.templateType.defaultLang }) }
    var editeur by remember(initialDraft) { mutableStateOf(initialDraft.editeur) }
    var editionDate by remember(initialDraft) { mutableStateOf(initialDraft.editionDate) }
    var tags by remember(initialDraft) { mutableStateOf(initialDraft.tags) }
    var preambule by remember(initialDraft) { mutableStateOf(initialDraft.preambule) }
    var mentionFinale by remember(initialDraft) { mutableStateOf(initialDraft.mentionFinale) }

    var entries by remember(initialDraft) {
        mutableStateOf(
            if (initialDraft.entries.isNotEmpty()) {
                initialDraft.entries
            } else {
                listOf(
                    CustomEntryDraft(
                        localId = UUID.randomUUID().toString().take(8),
                        numero = "1",
                        section = initialDraft.templateType.defaultSectionName,
                        sousSection = if (initialDraft.templateType == DocumentTemplateType.BIBLE) "1" else "",
                    )
                )
            }
        )
    }

    var activeSection by remember { mutableIntStateOf(0) } // 0 = Modèle & Fiche, 1 = Contenu (Tableau)
    var showValidationError by remember { mutableStateOf(false) }
    var exportAfterSave by remember { mutableStateOf(false) }

    val canSave = titre.isNotBlank()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("creator_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fermer",
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEditing) "Modifier l'ouvrage" else "Nouvel ouvrage",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${templateType.label} • ${entries.size} ${templateType.unitPlural}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = {
                            if (!canSave) {
                                showValidationError = true
                                activeSection = 0
                            } else {
                                onSave(
                                    CustomDocumentDraft(
                                        existingLivreId = initialDraft.existingLivreId,
                                        templateType = templateType,
                                        titre = titre,
                                        sousTitre = sousTitre,
                                        langue = langue,
                                        editeur = editeur,
                                        editionDate = editionDate,
                                        tags = tags,
                                        preambule = preambule,
                                        mentionFinale = mentionFinale,
                                        entries = entries,
                                    ),
                                    exportAfterSave,
                                )
                            }
                        },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("creator_save_button"),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Enregistrer")
                    }
                }

                // Quiet 2-step tab switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CreatorTabPill(
                        label = "1. Fiche du modèle",
                        selected = activeSection == 0,
                        onClick = { activeSection = 0 },
                        modifier = Modifier.weight(1f),
                    )
                    CreatorTabPill(
                        label = "2. Champs (${entries.size})",
                        selected = activeSection == 1,
                        onClick = { activeSection = 1 },
                        modifier = Modifier.weight(1f),
                    )
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    thickness = 0.5.dp,
                )

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (activeSection == 0) {
                        if (!isEditing) {
                            item(key = "template_picker") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Modèle d'ouvrage",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    val row1 = listOf(DocumentTemplateType.RECUEIL, DocumentTemplateType.REGLEMENT)
                                    val row2 = listOf(DocumentTemplateType.BIBLE, DocumentTemplateType.ARTICLE)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        row1.forEach { type ->
                                            TemplateChoiceTile(
                                                type = type,
                                                selected = templateType == type,
                                                onClick = {
                                                    templateType = type
                                                    langue = type.defaultLang
                                                    if (entries.size == 1 && entries.first().titre.isBlank() && entries.first().texte.isBlank()) {
                                                        entries = listOf(
                                                            entries.first().copy(
                                                                section = type.defaultSectionName,
                                                                sousSection = if (type == DocumentTemplateType.BIBLE) "1" else "",
                                                            )
                                                        )
                                                    }
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        row2.forEach { type ->
                                            TemplateChoiceTile(
                                                type = type,
                                                selected = templateType == type,
                                                onClick = {
                                                    templateType = type
                                                    langue = type.defaultLang
                                                    if (entries.size == 1 && entries.first().titre.isBlank() && entries.first().texte.isBlank()) {
                                                        entries = listOf(
                                                            entries.first().copy(
                                                                section = type.defaultSectionName,
                                                                sousSection = if (type == DocumentTemplateType.BIBLE) "1" else "",
                                                            )
                                                        )
                                                    }
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "metadata_fields") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    OutlinedTextField(
                                        value = titre,
                                        onValueChange = {
                                            titre = it
                                            showValidationError = false
                                        },
                                        label = {
                                            Text(
                                                when (templateType) {
                                                    DocumentTemplateType.RECUEIL -> "Titre du recueil *"
                                                    DocumentTemplateType.REGLEMENT -> "Titre du règlement *"
                                                    DocumentTemplateType.BIBLE -> "Nom du livre biblique *"
                                                    DocumentTemplateType.ARTICLE -> "Titre de l'article *"
                                                }
                                            )
                                        },
                                        isError = showValidationError && titre.isBlank(),
                                        supportingText = if (showValidationError && titre.isBlank()) {
                                            { Text("Champ obligatoire") }
                                        } else null,
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("creator_title_input"),
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = sousTitre,
                                            onValueChange = { sousTitre = it },
                                            label = {
                                                Text(
                                                    when (templateType) {
                                                        DocumentTemplateType.BIBLE -> "Traduction / version"
                                                        DocumentTemplateType.ARTICLE -> "Auteur ou thème"
                                                        else -> "Sous-titre / branche"
                                                    }
                                                )
                                            },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = langue,
                                            onValueChange = { langue = it },
                                            label = { Text("Langue") },
                                            singleLine = true,
                                            modifier = Modifier.weight(0.7f),
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = editeur,
                                            onValueChange = { editeur = it },
                                            label = {
                                                Text(
                                                    if (templateType == DocumentTemplateType.ARTICLE) "Auteur / source" else "Éditeur / source"
                                                )
                                            },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = editionDate,
                                            onValueChange = { editionDate = it },
                                            label = { Text("Année / édition") },
                                            singleLine = true,
                                            modifier = Modifier.weight(0.7f),
                                        )
                                    }

                                    OutlinedTextField(
                                        value = tags,
                                        onValueChange = { tags = it },
                                        label = { Text("Mots-clés (séparés par des virgules)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    if (templateType == DocumentTemplateType.REGLEMENT || templateType == DocumentTemplateType.ARTICLE) {
                                        OutlinedTextField(
                                            value = preambule,
                                            onValueChange = { preambule = it },
                                            label = {
                                                Text(
                                                    if (templateType == DocumentTemplateType.REGLEMENT) "Préambule (optionnel)" else "Introduction / chapô (optionnel)"
                                                )
                                            },
                                            minLines = 2,
                                            maxLines = 5,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }

                                    if (templateType == DocumentTemplateType.REGLEMENT) {
                                        OutlinedTextField(
                                            value = mentionFinale,
                                            onValueChange = { mentionFinale = it },
                                            label = { Text("Mention finale / adoption (optionnel)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "export_after_save_option") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.backup_export_after_save),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Switch(
                                        checked = exportAfterSave,
                                        onCheckedChange = { exportAfterSave = it },
                                        modifier = Modifier.testTag("creator_export_after_save_switch"),
                                    )
                                }
                            }
                        }

                        item(key = "go_step2") {
                            OutlinedButton(
                                onClick = { activeSection = 1 },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Passer aux champs de contenu (${entries.size})")
                            }
                        }
                    } else {
                        item(key = "entries_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when (templateType) {
                                            DocumentTemplateType.RECUEIL -> "Tableau des cantiques"
                                            DocumentTemplateType.REGLEMENT -> "Tableau des articles"
                                            DocumentTemplateType.BIBLE -> "Tableau des versets"
                                            DocumentTemplateType.ARTICLE -> "Blocs et sections"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Ajoutez, dupliquez ou réordonnez chaque ligne librement.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        val last = entries.lastOrNull()
                                        val nextNum = ((last?.numero?.toIntOrNull() ?: entries.size) + 1).toString()
                                        entries = entries + CustomEntryDraft(
                                            localId = UUID.randomUUID().toString().take(8),
                                            numero = nextNum,
                                            section = last?.section.orEmpty().ifBlank { templateType.defaultSectionName },
                                            sousSection = last?.sousSection.orEmpty().ifBlank {
                                                if (templateType == DocumentTemplateType.BIBLE) "1" else ""
                                            },
                                        )
                                    },
                                    modifier = Modifier.testTag("creator_add_row_top"),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Ajouter")
                                }
                            }
                        }

                        itemsIndexed(
                            items = entries,
                            key = { _, item -> item.localId },
                        ) { index, entry ->
                            EntryModuleCard(
                                index = index,
                                total = entries.size,
                                templateType = templateType,
                                entry = entry,
                                onUpdate = { updated ->
                                    entries = entries.toMutableList().apply { set(index, updated) }
                                },
                                onMoveUp = {
                                    if (index > 0) {
                                        val m = entries.toMutableList()
                                        val item = m.removeAt(index)
                                        m.add(index - 1, item)
                                        entries = m
                                    }
                                },
                                onMoveDown = {
                                    if (index < entries.lastIndex) {
                                        val m = entries.toMutableList()
                                        val item = m.removeAt(index)
                                        m.add(index + 1, item)
                                        entries = m
                                    }
                                },
                                onDuplicate = {
                                    val nextNum = ((entry.numero.toIntOrNull() ?: (index + 1)) + 1).toString()
                                    val copy = entry.copy(
                                        localId = UUID.randomUUID().toString().take(8),
                                        existingContenuId = null,
                                        numero = nextNum,
                                    )
                                    entries = entries.toMutableList().apply { add(index + 1, copy) }
                                },
                                onDelete = {
                                    if (entries.size > 1) {
                                        entries = entries.toMutableList().apply { removeAt(index) }
                                    }
                                },
                            )
                        }

                        item(key = "add_row_bottom") {
                            OutlinedButton(
                                onClick = {
                                    val last = entries.lastOrNull()
                                    val nextNum = ((last?.numero?.toIntOrNull() ?: entries.size) + 1).toString()
                                    entries = entries + CustomEntryDraft(
                                        localId = UUID.randomUUID().toString().take(8),
                                        numero = nextNum,
                                        section = last?.section.orEmpty().ifBlank { templateType.defaultSectionName },
                                        sousSection = last?.sousSection.orEmpty().ifBlank {
                                            if (templateType == DocumentTemplateType.BIBLE) "1" else ""
                                        },
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("creator_add_row_bottom"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    when (templateType) {
                                        DocumentTemplateType.RECUEIL -> "Ajouter un cantique"
                                        DocumentTemplateType.REGLEMENT -> "Ajouter un article"
                                        DocumentTemplateType.BIBLE -> "Ajouter un verset"
                                        DocumentTemplateType.ARTICLE -> "Ajouter une section"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatorTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            0.5.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        ),
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TemplateChoiceTile(
    type: DocumentTemplateType,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val icon: ImageVector = when (type) {
        DocumentTemplateType.RECUEIL -> Icons.Outlined.MenuBook
        DocumentTemplateType.REGLEMENT -> Icons.Outlined.Gavel
        DocumentTemplateType.BIBLE -> Icons.Outlined.AutoStories
        DocumentTemplateType.ARTICLE -> Icons.Outlined.Description
    }
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("template_choice_${type.name.lowercase()}"),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 0.5.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = type.label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = type.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EntryModuleCard(
    index: Int,
    total: Int,
    templateType: DocumentTemplateType,
    entry: CustomEntryDraft,
    onUpdate: (CustomEntryDraft) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Card toolbar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(6.dp),
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = when (templateType) {
                            DocumentTemplateType.RECUEIL -> "Cantique #${index + 1}"
                            DocumentTemplateType.REGLEMENT -> "Article #${index + 1}"
                            DocumentTemplateType.BIBLE -> "Verset #${index + 1}"
                            DocumentTemplateType.ARTICLE -> "Bloc #${index + 1}"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (index > 0) {
                    IconButton(onClick = onMoveUp) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Monter", modifier = Modifier.size(18.dp))
                    }
                }
                if (index < total - 1) {
                    IconButton(onClick = onMoveDown) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Descendre", modifier = Modifier.size(18.dp))
                    }
                }
                IconButton(onClick = onDuplicate) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Dupliquer", modifier = Modifier.size(18.dp))
                }
                if (total > 1) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Supprimer la ligne",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Number + Title / Chapter row
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = entry.numero,
                    onValueChange = { onUpdate(entry.copy(numero = it)) },
                    label = {
                        Text(
                            if (templateType == DocumentTemplateType.BIBLE) "Verset" else "N°"
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.width(78.dp),
                )
                if (templateType == DocumentTemplateType.BIBLE) {
                    OutlinedTextField(
                        value = entry.sousSection,
                        onValueChange = { onUpdate(entry.copy(sousSection = it)) },
                        label = { Text("Chapitre") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    OutlinedTextField(
                        value = entry.titre,
                        onValueChange = { onUpdate(entry.copy(titre = it)) },
                        label = {
                            Text(
                                when (templateType) {
                                    DocumentTemplateType.RECUEIL -> "Titre du cantique"
                                    DocumentTemplateType.REGLEMENT -> "Intitulé (optionnel)"
                                    DocumentTemplateType.ARTICLE -> "Sous-titre de section"
                                    DocumentTemplateType.BIBLE -> "Titre"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Section / Author row
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = entry.section,
                    onValueChange = { onUpdate(entry.copy(section = it)) },
                    label = {
                        Text(
                            when (templateType) {
                                DocumentTemplateType.RECUEIL -> "Section / thème"
                                DocumentTemplateType.REGLEMENT -> "Titre (ex. TITRE I)"
                                DocumentTemplateType.BIBLE -> "Groupe / section"
                                DocumentTemplateType.ARTICLE -> "Partie"
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                if (templateType == DocumentTemplateType.RECUEIL) {
                    OutlinedTextField(
                        value = entry.auteur,
                        onValueChange = { onUpdate(entry.copy(auteur = it)) },
                        label = { Text("Auteur") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f),
                    )
                } else if (templateType == DocumentTemplateType.REGLEMENT) {
                    OutlinedTextField(
                        value = entry.sousSection,
                        onValueChange = { onUpdate(entry.copy(sousSection = it)) },
                        label = { Text("Chapitre / sec.") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f),
                    )
                }
            }

            // Body text field
            OutlinedTextField(
                value = entry.texte,
                onValueChange = { onUpdate(entry.copy(texte = it)) },
                label = {
                    Text(
                        when (templateType) {
                            DocumentTemplateType.RECUEIL -> "Paroles (couplets & Refrain :)"
                            DocumentTemplateType.REGLEMENT -> "Texte de l'article"
                            DocumentTemplateType.BIBLE -> "Texte du verset"
                            DocumentTemplateType.ARTICLE -> "Paragraphes"
                        }
                    )
                },
                minLines = if (templateType == DocumentTemplateType.BIBLE) 2 else 3,
                maxLines = 10,
                modifier = Modifier.fillMaxWidth(),
            )

            if (templateType == DocumentTemplateType.REGLEMENT || templateType == DocumentTemplateType.BIBLE) {
                OutlinedTextField(
                    value = entry.note,
                    onValueChange = { onUpdate(entry.copy(note = it)) },
                    label = { Text("Note marginale (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

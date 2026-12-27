package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.example.R
import com.example.data.backup.BackupLogEntry
import com.example.data.backup.BackupSnapshotInfo
import com.example.data.backup.BackupStatus
import com.example.data.backup.BackupUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dialogue plein écran de gestion complète des sauvegardes hors-ligne :
 * dossier SAF, export de tous les ouvrages, instantanés disponibles et journal.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupManagementDialog(
    backupState: BackupUiState,
    onDismiss: () -> Unit,
    onChooseFolder: () -> Unit,
    onDisconnectFolder: () -> Unit,
    onBackupNow: () -> Unit,
    onExportAllCustomDocs: () -> Unit,
    onImportBackup: () -> Unit,
    onRestoreSnapshot: (BackupSnapshotInfo) -> Unit,
    onShareSnapshot: (BackupSnapshotInfo) -> Unit,
    onDeleteSnapshot: (BackupSnapshotInfo) -> Unit
) {
    val dateFormatter = remember {
        SimpleDateFormat("d MMM yyyy 'à' HH:mm:ss", Locale.FRENCH)
    }
    var pendingDeleteSnapshot by remember { mutableStateOf<BackupSnapshotInfo?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("backup_management_dialog"),
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.backup_section_title),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("backup_management_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Fermer"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Carte résumé du dossier et actions rapides
                item(key = "folder_summary") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when {
                                            !backupState.hasFolder ->
                                                stringResource(R.string.backup_folder_not_configured)
                                            backupState.status == BackupStatus.FOLDER_UNAVAILABLE ->
                                                stringResource(R.string.backup_folder_unavailable)
                                            else ->
                                                backupState.folderDisplayName ?: "Dossier Yimbila"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Sous-dossier : Yimbila/{index.json, sauvegarde_active.json, historique/, ouvrages/}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // Actions de dossier
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onChooseFolder,
                                    enabled = !backupState.isBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("backup_mgmt_change_folder_button")
                                ) {
                                    Text(
                                        text = when {
                                            !backupState.hasFolder ->
                                                stringResource(R.string.backup_choose_folder)
                                            backupState.status == BackupStatus.FOLDER_UNAVAILABLE ->
                                                stringResource(R.string.backup_reconnect_button)
                                            else ->
                                                stringResource(R.string.backup_change_folder)
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (backupState.hasFolder) {
                                    OutlinedButton(
                                        onClick = onDisconnectFolder,
                                        enabled = !backupState.isBusy,
                                        modifier = Modifier.testTag("backup_mgmt_disconnect_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.LinkOff,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.backup_disconnect_button),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            // Actions de sauvegarde / export / import
                            Button(
                                onClick = onBackupNow,
                                enabled = backupState.hasFolder &&
                                    backupState.status != BackupStatus.FOLDER_UNAVAILABLE &&
                                    !backupState.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("backup_mgmt_save_now_button")
                            ) {
                                if (backupState.isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Save,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(stringResource(R.string.backup_now_button))
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onExportAllCustomDocs,
                                    enabled = backupState.hasFolder &&
                                        backupState.status != BackupStatus.FOLDER_UNAVAILABLE &&
                                        backupState.customDocs.isNotEmpty() &&
                                        !backupState.isBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("backup_mgmt_export_all_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudUpload,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.backup_export_all_button),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = onImportBackup,
                                    enabled = !backupState.isBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("backup_mgmt_import_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FileOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.backup_import_button),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Résumé des données actuelles sur l'appareil
                item(key = "device_counts") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Données incluses sur l'appareil",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            val c = backupState.currentCounts
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                CompactCountChip("Ouvrages", c.customDocumentsCount)
                                CompactCountChip("Chants", c.entriesCount)
                                CompactCountChip("Favoris", c.favoritesCount)
                                CompactCountChip("Listes", c.worshipListsCount)
                            }
                            if (c.bundledOverridesCount > 0) {
                                Text(
                                    text = "${c.bundledOverridesCount} modification(s) locale(s) sur les recueils intégrés",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Instantanés disponibles
                item(key = "history_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.backup_history_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (backupState.snapshots.isEmpty()) {
                    item(key = "history_empty") {
                        Text(
                            text = stringResource(R.string.backup_history_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                } else {
                    items(
                        items = backupState.snapshots,
                        key = { it.documentUriString }
                    ) { snapshot ->
                        SnapshotRowCard(
                            snapshot = snapshot,
                            dateText = if (snapshot.lastModifiedMs > 0L) {
                                dateFormatter.format(Date(snapshot.lastModifiedMs))
                            } else {
                                "Date inconnue"
                            },
                            sizeText = formatFileSizeFr(snapshot.sizeBytes),
                            enabled = !backupState.isBusy,
                            onRestore = { onRestoreSnapshot(snapshot) },
                            onShare = { onShareSnapshot(snapshot) },
                            onDelete = { pendingDeleteSnapshot = snapshot }
                        )
                    }
                }

                // Journal récent
                item(key = "log_header") {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.backup_log_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (backupState.historyLog.isEmpty()) {
                    item(key = "log_empty") {
                        Text(
                            text = stringResource(R.string.backup_log_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(
                        items = backupState.historyLog,
                        key = { "${it.timestampMs}_${it.action}_${it.detail.hashCode()}" }
                    ) { entry ->
                        LogEntryRow(
                            entry = entry,
                            dateText = dateFormatter.format(Date(entry.timestampMs))
                        )
                    }
                }
            }
        }
    }

    pendingDeleteSnapshot?.let { snapshot ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSnapshot = null },
            title = { Text("Supprimer cet instantané ?") },
            text = {
                Text(
                    "Le fichier « ${snapshot.fileName} » sera supprimé définitivement du dossier de sauvegarde."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteSnapshot = null
                        onDeleteSnapshot(snapshot)
                    },
                    modifier = Modifier.testTag("backup_confirm_delete_snapshot_button")
                ) {
                    Text(
                        text = stringResource(R.string.backup_delete_button),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSnapshot = null }) {
                    Text(stringResource(R.string.backup_preview_cancel))
                }
            }
        )
    }
}

@Composable
private fun CompactCountChip(label: String, count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SnapshotRowCard(
    snapshot: BackupSnapshotInfo,
    dateText: String,
    sizeText: String,
    enabled: Boolean,
    onRestore: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("backup_snapshot_card_${snapshot.fileName}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (snapshot.isActive || snapshot.isPreRestore) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (snapshot.isActive) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.tertiaryContainer
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (snapshot.isPreRestore) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                                Text(
                                    text = if (snapshot.isActive) "Active" else "Sécurité",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (snapshot.isActive) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    }
                                )
                            }
                        }
                    }
                    Text(
                        text = snapshot.fileName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "$dateText • $sizeText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onRestore,
                enabled = enabled
            ) {
                Icon(
                    imageVector = Icons.Outlined.Restore,
                    contentDescription = stringResource(R.string.backup_restore_button),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onShare,
                enabled = enabled
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = stringResource(R.string.backup_share_button)
                )
            }
            if (!snapshot.isActive) {
                IconButton(
                    onClick = onDelete,
                    enabled = enabled
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.backup_delete_button),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun LogEntryRow(
    entry: BackupLogEntry,
    dateText: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (entry.success) {
                    Icons.Rounded.CheckCircle
                } else {
                    Icons.Rounded.ErrorOutline
                },
                contentDescription = if (entry.success) "Réussi" else "Échec",
                tint = if (entry.success) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.detail,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$dateText • ${entry.action}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatFileSizeFr(bytes: Long): String {
    if (bytes <= 0L) return "0 o"
    if (bytes < 1024L) return "$bytes o"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.FRENCH, "%.1f Ko", kb)
    val mb = kb / 1024.0
    return String.format(Locale.FRENCH, "%.2f Mo", mb)
}

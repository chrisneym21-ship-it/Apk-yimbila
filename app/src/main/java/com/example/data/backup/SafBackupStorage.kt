package com.example.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

private const val MIME_DIR = DocumentsContract.Document.MIME_TYPE_DIR
private const val MIME_JSON = "application/json"
private const val PRE_RESTORE_PREFIX = "yimbila_pre_restore_"

sealed interface SafReadResult {
    data class Success(
        val fileName: String,
        val content: String,
        val sizeBytes: Long
    ) : SafReadResult

    data class Error(val messageFr: String) : SafReadResult
}

sealed interface SafWriteResult {
    data class Success(
        val activeUri: Uri?,
        val snapshotUri: Uri?,
        val historyCount: Int,
        val exportedDocsCount: Int,
        val prunedCount: Int
    ) : SafWriteResult

    data class Error(
        val messageFr: String,
        val folderUnavailable: Boolean = false
    ) : SafWriteResult
}

sealed interface SafExportResult {
    data class Success(
        val fileUri: Uri,
        val fileName: String
    ) : SafExportResult

    data class Error(
        val messageFr: String,
        val folderUnavailable: Boolean = false
    ) : SafExportResult
}

data class SafFolderHandles(
    val rootDocUri: Uri,
    val rootDocId: String,
    val historyDocUri: Uri,
    val historyDocId: String,
    val ouvragesDocUri: Uri,
    val ouvragesDocId: String
)

private data class ChildDocument(
    val docId: String,
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val lastModifiedMs: Long,
    val sizeBytes: Long
)

/**
 * Gestionnaire de stockage hors-ligne via Storage Access Framework (DocumentsContract).
 * Aucune permission de stockage globale n'est requise.
 */
class SafBackupStorage(private val context: Context) {

    private val resolver get() = context.contentResolver

    fun hasPersistedReadWritePermission(treeUriString: String?): Boolean {
        if (treeUriString.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return false
        return resolver.persistedUriPermissions.any { perm ->
            perm.uri == uri && perm.isReadPermission && perm.isWritePermission
        }
    }

    fun takePersistablePermission(treeUri: Uri): Boolean {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        return runCatching {
            resolver.takePersistableUriPermission(treeUri, flags)
            true
        }.getOrDefault(false)
    }

    suspend fun resolveDisplayName(treeUri: Uri): String = withContext(Dispatchers.IO) {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        if (docId != null) {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            runCatching {
                resolver.query(
                    docUri,
                    arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val name = cursor.getString(0)
                        if (!name.isNullOrBlank()) return@withContext name
                    }
                }
            }
        }
        val fallback = treeUri.lastPathSegment
            ?.substringAfter(':')
            ?.substringAfterLast('/')
            ?.takeIf { it.isNotBlank() }
        fallback ?: "Dossier externe"
    }

    suspend fun verifyFolderAccessible(treeUri: Uri): Boolean = withContext(Dispatchers.IO) {
        if (!hasPersistedReadWritePermission(treeUri.toString())) return@withContext false
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext false
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        runCatching {
            resolver.query(
                docUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                ),
                null,
                null,
                null
            )?.use { cursor ->
                cursor.moveToFirst()
            } ?: false
        }.getOrDefault(false)
    }

    suspend fun ensureFolderHierarchy(treeUri: Uri): SafFolderHandles? = withContext(Dispatchers.IO) {
        val treeDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext null
        val treeDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)

        val rootDir = findOrCreateDirectory(treeUri, treeDocId, treeDocUri, BACKUP_ROOT_FOLDER_NAME)
            ?: return@withContext null
        val historyDir = findOrCreateDirectory(
            treeUri,
            rootDir.docId,
            rootDir.uri,
            BACKUP_HISTORY_FOLDER_NAME
        ) ?: return@withContext null
        val ouvragesDir = findOrCreateDirectory(
            treeUri,
            rootDir.docId,
            rootDir.uri,
            BACKUP_DOCUMENTS_FOLDER_NAME
        ) ?: return@withContext null

        SafFolderHandles(
            rootDocUri = rootDir.uri,
            rootDocId = rootDir.docId,
            historyDocUri = historyDir.uri,
            historyDocId = historyDir.docId,
            ouvragesDocUri = ouvragesDir.uri,
            ouvragesDocId = ouvragesDir.docId
        )
    }

    suspend fun writeActiveBackupAndIndex(
        treeUri: Uri,
        activeJson: String,
        snapshotFileName: String,
        indexBuilder: (historyCount: Int, exportedDocsCount: Int) -> BackupIndexInfo
    ): SafWriteResult = withContext(Dispatchers.IO) {
        if (!verifyFolderAccessible(treeUri)) {
            return@withContext SafWriteResult.Error(
                messageFr = "Le dossier de sauvegarde n'est plus accessible. Veuillez le reconnecter.",
                folderUnavailable = true
            )
        }
        val handles = ensureFolderHierarchy(treeUri)
            ?: return@withContext SafWriteResult.Error(
                messageFr = "Impossible de créer la structure Yimbila dans le dossier choisi.",
                folderUnavailable = true
            )

        val activeUri = upsertJsonFile(
            treeUri = treeUri,
            parentDocId = handles.rootDocId,
            parentDocUri = handles.rootDocUri,
            fileName = BACKUP_ACTIVE_FILE_NAME,
            content = activeJson
        ) ?: return@withContext SafWriteResult.Error("Échec de l'écriture de sauvegarde_active.json.")

        val snapshotUri = upsertJsonFile(
            treeUri = treeUri,
            parentDocId = handles.historyDocId,
            parentDocUri = handles.historyDocUri,
            fileName = snapshotFileName,
            content = activeJson
        ) ?: return@withContext SafWriteResult.Error("Échec de la création du point de sauvegarde dans l'historique.")

        val prunedCount = pruneHistory(treeUri, handles.historyDocId)
        val remainingHistory = listHistorySnapshots(treeUri, handles.historyDocId).size
        val exportedDocsCount = listChildren(treeUri, handles.ouvragesDocId)
            .count { it.mimeType != MIME_DIR && it.name.endsWith(".json", ignoreCase = true) }

        val indexJson = BackupDataCodec.encodeIndex(indexBuilder(remainingHistory, exportedDocsCount))
        val indexUri = upsertJsonFile(
            treeUri = treeUri,
            parentDocId = handles.rootDocId,
            parentDocUri = handles.rootDocUri,
            fileName = BACKUP_INDEX_FILE_NAME,
            content = indexJson
        )
        if (indexUri == null) {
            return@withContext SafWriteResult.Error("Sauvegarde créée, mais impossible de mettre à jour index.json.")
        }

        SafWriteResult.Success(
            activeUri = activeUri,
            snapshotUri = snapshotUri,
            historyCount = remainingHistory,
            exportedDocsCount = exportedDocsCount,
            prunedCount = prunedCount
        )
    }

    suspend fun writePreRestoreSnapshot(
        treeUri: Uri,
        snapshotJson: String,
        fileName: String
    ): SafWriteResult = withContext(Dispatchers.IO) {
        if (!verifyFolderAccessible(treeUri)) {
            return@withContext SafWriteResult.Error(
                messageFr = "Le dossier de sauvegarde n'est plus accessible.",
                folderUnavailable = true
            )
        }
        val handles = ensureFolderHierarchy(treeUri)
            ?: return@withContext SafWriteResult.Error(
                messageFr = "Impossible d'accéder au dossier historique.",
                folderUnavailable = true
            )
        val uri = upsertJsonFile(
            treeUri = treeUri,
            parentDocId = handles.historyDocId,
            parentDocUri = handles.historyDocUri,
            fileName = fileName,
            content = snapshotJson
        ) ?: return@withContext SafWriteResult.Error("Impossible de créer la sauvegarde de sécurité.")

        val pruned = pruneHistory(treeUri, handles.historyDocId)
        val historyCount = listHistorySnapshots(treeUri, handles.historyDocId).size
        val exportedDocsCount = listChildren(treeUri, handles.ouvragesDocId)
            .count { it.mimeType != MIME_DIR && it.name.endsWith(".json", ignoreCase = true) }

        SafWriteResult.Success(
            activeUri = null,
            snapshotUri = uri,
            historyCount = historyCount,
            exportedDocsCount = exportedDocsCount,
            prunedCount = pruned
        )
    }

    suspend fun writeExportedDocument(
        treeUri: Uri,
        fileName: String,
        json: String
    ): SafExportResult = withContext(Dispatchers.IO) {
        if (!verifyFolderAccessible(treeUri)) {
            return@withContext SafExportResult.Error(
                messageFr = "Le dossier de sauvegarde n'est plus accessible.",
                folderUnavailable = true
            )
        }
        val handles = ensureFolderHierarchy(treeUri)
            ?: return@withContext SafExportResult.Error(
                messageFr = "Impossible de créer le sous-dossier ouvrages.",
                folderUnavailable = true
            )
        val uri = upsertJsonFile(
            treeUri = treeUri,
            parentDocId = handles.ouvragesDocId,
            parentDocUri = handles.ouvragesDocUri,
            fileName = fileName,
            content = json
        ) ?: return@withContext SafExportResult.Error("Impossible d'écrire le fichier « $fileName ».")

        SafExportResult.Success(fileUri = uri, fileName = fileName)
    }

    suspend fun listSnapshots(treeUri: Uri): List<BackupSnapshotInfo> = withContext(Dispatchers.IO) {
        if (!verifyFolderAccessible(treeUri)) return@withContext emptyList()
        val handles = ensureFolderHierarchy(treeUri) ?: return@withContext emptyList()

        val result = mutableListOf<BackupSnapshotInfo>()
        val rootChildren = listChildren(treeUri, handles.rootDocId)
        rootChildren
            .firstOrNull { it.mimeType != MIME_DIR && it.name == BACKUP_ACTIVE_FILE_NAME }
            ?.let { active ->
                result.add(
                    BackupSnapshotInfo(
                        documentUriString = active.uri.toString(),
                        fileName = active.name,
                        lastModifiedMs = active.lastModifiedMs,
                        sizeBytes = active.sizeBytes,
                        isPreRestore = false,
                        isActive = true
                    )
                )
            }

        val history = listHistorySnapshots(treeUri, handles.historyDocId)
            .sortedByDescending { it.lastModifiedMs }
        result.addAll(history)
        result
    }

    suspend fun countExportedDocuments(treeUri: Uri): Int = withContext(Dispatchers.IO) {
        if (!verifyFolderAccessible(treeUri)) return@withContext 0
        val handles = ensureFolderHierarchy(treeUri) ?: return@withContext 0
        listChildren(treeUri, handles.ouvragesDocId)
            .count { it.mimeType != MIME_DIR && it.name.endsWith(".json", ignoreCase = true) }
    }

    suspend fun deleteDocumentUri(documentUri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            DocumentsContract.deleteDocument(resolver, documentUri)
        }.getOrDefault(false)
    }

    suspend fun readTextWithSizeCheck(
        uri: Uri,
        maxBytes: Long = BACKUP_MAX_FILE_BYTES
    ): SafReadResult = withContext(Dispatchers.IO) {
        var displayName = "fichier.json"
        var declaredSize: Long? = null

        runCatching {
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx).orEmpty().ifBlank { displayName }
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        declaredSize = cursor.getLong(sizeIdx)
                    }
                }
            }
        }

        if (declaredSize != null && declaredSize!! > maxBytes) {
            return@withContext SafReadResult.Error(
                "Le fichier « $displayName » dépasse la taille maximale autorisée (${maxBytes / (1024 * 1024)} Mo)."
            )
        }

        return@withContext runCatching {
            val stream = resolver.openInputStream(uri)
                ?: return@withContext SafReadResult.Error("Impossible d'ouvrir le fichier sélectionné.")
            stream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        return@withContext SafReadResult.Error(
                            "Le fichier « $displayName » dépasse la taille maximale autorisée (${maxBytes / (1024 * 1024)} Mo)."
                        )
                    }
                    out.write(buffer, 0, read)
                }
                val text = out.toString(StandardCharsets.UTF_8.name())
                SafReadResult.Success(
                    fileName = displayName,
                    content = text,
                    sizeBytes = total
                )
            }
        }.getOrElse { error ->
            SafReadResult.Error(
                "Impossible de lire le fichier « $displayName » : ${error.localizedMessage ?: "erreur d'accès"}."
            )
        }
    }

    suspend fun writeTextToUri(uri: Uri, content: String): Boolean = withContext(Dispatchers.IO) {
        val bytes = content.toByteArray(StandardCharsets.UTF_8)
        runCatching {
            resolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(bytes)
                out.flush()
                true
            } ?: false
        }.getOrDefault(false)
    }

    private fun pruneHistory(treeUri: Uri, historyDocId: String): Int {
        val snapshots = listHistorySnapshots(treeUri, historyDocId)
        val toDelete = BackupDataCodec.selectSnapshotsToDelete(
            snapshots = snapshots,
            maxRegular = BACKUP_MAX_HISTORY_SNAPSHOTS,
            maxPreRestore = BACKUP_MAX_PRE_RESTORE_SNAPSHOTS
        )
        var deleted = 0
        for (snapshot in toDelete) {
            val uri = runCatching { Uri.parse(snapshot.documentUriString) }.getOrNull() ?: continue
            val ok = runCatching { DocumentsContract.deleteDocument(resolver, uri) }.getOrDefault(false)
            if (ok) deleted++
        }
        return deleted
    }

    private fun listHistorySnapshots(treeUri: Uri, historyDocId: String): List<BackupSnapshotInfo> {
        return listChildren(treeUri, historyDocId)
            .filter { it.mimeType != MIME_DIR && it.name.endsWith(".json", ignoreCase = true) }
            .map { child ->
                BackupSnapshotInfo(
                    documentUriString = child.uri.toString(),
                    fileName = child.name,
                    lastModifiedMs = child.lastModifiedMs,
                    sizeBytes = child.sizeBytes,
                    isPreRestore = child.name.startsWith(PRE_RESTORE_PREFIX, ignoreCase = true),
                    isActive = false
                )
            }
    }

    private fun findOrCreateDirectory(
        treeUri: Uri,
        parentDocId: String,
        parentDocUri: Uri,
        name: String
    ): ChildDocument? {
        val existing = listChildren(treeUri, parentDocId)
            .firstOrNull { it.mimeType == MIME_DIR && it.name.equals(name, ignoreCase = true) }
        if (existing != null) return existing

        val createdUri = runCatching {
            DocumentsContract.createDocument(resolver, parentDocUri, MIME_DIR, name)
        }.getOrNull() ?: return null
        val createdDocId = runCatching { DocumentsContract.getDocumentId(createdUri) }.getOrNull()
            ?: return null

        return ChildDocument(
            docId = createdDocId,
            uri = createdUri,
            name = name,
            mimeType = MIME_DIR,
            lastModifiedMs = System.currentTimeMillis(),
            sizeBytes = 0L
        )
    }

    private fun upsertJsonFile(
        treeUri: Uri,
        parentDocId: String,
        parentDocUri: Uri,
        fileName: String,
        content: String
    ): Uri? {
        val existing = listChildren(treeUri, parentDocId)
            .firstOrNull { it.mimeType != MIME_DIR && it.name == fileName }
        val targetUri = existing?.uri ?: runCatching {
            DocumentsContract.createDocument(resolver, parentDocUri, MIME_JSON, fileName)
        }.getOrNull() ?: return null

        val bytes = content.toByteArray(StandardCharsets.UTF_8)
        val written = runCatching {
            resolver.openOutputStream(targetUri, "wt")?.use { out ->
                out.write(bytes)
                out.flush()
                true
            } ?: false
        }.getOrDefault(false)

        return if (written) targetUri else null
    }

    private fun listChildren(treeUri: Uri, parentDocId: String): List<ChildDocument> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE
        )
        val items = mutableListOf<ChildDocument>()
        runCatching {
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else ""
                    if (docId.isBlank()) continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                    val mod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    items.add(
                        ChildDocument(
                            docId = docId,
                            uri = uri,
                            name = name,
                            mimeType = mime,
                            lastModifiedMs = mod,
                            sizeBytes = size
                        )
                    )
                }
            }
        }
        return items
    }
}

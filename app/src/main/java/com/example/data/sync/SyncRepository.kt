package com.example.data.sync

import androidx.room.withTransaction
import com.example.data.HymnalRepository
import com.example.data.local.AnnonceEntity
import com.example.data.local.CategorieEntity
import com.example.data.local.ContenuEntity
import com.example.data.local.HymnalDatabase
import com.example.data.local.LivreEntity
import com.example.data.local.SyncStateEntity
import com.example.domain.TextNormalizer
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

class SyncRepository(
    private val db: HymnalDatabase,
    private val apiService: SyncApiService,
    private val moshi: Moshi = SyncNetworkClient.moshi,
    private val onContentsChanged: (() -> Unit)? = null,
) {
    private val livreDao = db.livreDao()
    private val categorieDao = db.categorieDao()
    private val contenuDao = db.contenuDao()
    private val annonceDao = db.annonceDao()
    private val syncStateDao = db.syncStateDao()

    private val syncMutex = Mutex()

    fun observeLastSyncAtMs(): Flow<Long> =
        syncStateDao.observeValue(KEY_LAST_SYNC_MS).combine(
            syncStateDao.observeValue(KEY_LAST_COUNT)
        ) { tsRaw, _ -> tsRaw?.toLongOrNull() ?: 0L }

    fun observeLastError(): Flow<String?> =
        syncStateDao.observeValue(KEY_LAST_ERROR)

    fun observeLastAppliedCount(): Flow<Int> =
        syncStateDao.observeValue(KEY_LAST_COUNT).combine(
            syncStateDao.observeValue(KEY_LAST_SYNC_MS)
        ) { countRaw, _ -> countRaw?.toIntOrNull() ?: 0 }

    suspend fun getCursor(): String =
        syncStateDao.getValue(KEY_CURSOR)?.takeIf { it.isNotBlank() } ?: INITIAL_CURSOR

    suspend fun synchronize(): SyncResult = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            var cursor = getCursor()
            var until: String? = null
            var totalApplied = 0
            var anyContentsChanged = false
            var anyAnnoncesChanged = false
            var pages = 0

            try {
                while (pages < MAX_PAGES_PER_RUN) {
                    pages++
                    val response = apiService.fetchChanges(
                        cursor = cursor,
                        limit = DEFAULT_LIMIT,
                        until = until,
                    )

                    if (!response.isSuccessful) {
                        return@withContext when (response.code()) {
                            400 -> {
                                val msg = "Curseur ou paramètres invalides (400). Le curseur local a été conservé."
                                syncStateDao.upsert(SyncStateEntity(KEY_LAST_ERROR, msg))
                                SyncResult.BadRequest(msg)
                            }
                            503 -> {
                                val msg = "Serveur momentanément indisponible (503). Nouvelle tentative automatique prévue."
                                syncStateDao.upsert(SyncStateEntity(KEY_LAST_ERROR, msg))
                                SyncResult.RetryableError(msg)
                            }
                            else -> {
                                val msg = "Échec de la synchronisation (HTTP ${response.code()})."
                                syncStateDao.upsert(SyncStateEntity(KEY_LAST_ERROR, msg))
                                if (response.code() in 500..599) {
                                    SyncResult.RetryableError(msg)
                                } else {
                                    SyncResult.FatalError(msg)
                                }
                            }
                        }
                    }

                    val body = response.body()
                    if (body == null) {
                        val msg = "Réponse vide du serveur de synchronisation."
                        syncStateDao.upsert(SyncStateEntity(KEY_LAST_ERROR, msg))
                        return@withContext SyncResult.RetryableError(msg)
                    }

                    if (until == null && !body.until.isNullOrBlank()) {
                        until = body.until
                    }

                    val nextCursor = body.nextCursor?.takeIf { it.isNotBlank() } ?: cursor
                    val pageStats = applyPageInTransaction(
                        changes = body.changes,
                        nextCursor = nextCursor,
                    )

                    totalApplied += pageStats.appliedCount
                    anyContentsChanged = anyContentsChanged || pageStats.contentsChanged
                    anyAnnoncesChanged = anyAnnoncesChanged || pageStats.annoncesChanged
                    cursor = nextCursor

                    if (!body.hasMore) break
                    if (body.changes.isEmpty() && body.nextCursor.isNullOrBlank()) break
                }

                val nowMs = System.currentTimeMillis()
                db.withTransaction {
                    syncStateDao.upsert(SyncStateEntity(KEY_LAST_SYNC_MS, nowMs.toString()))
                    syncStateDao.upsert(SyncStateEntity(KEY_LAST_COUNT, totalApplied.toString()))
                    syncStateDao.delete(KEY_LAST_ERROR)
                }

                if (anyContentsChanged) {
                    onContentsChanged?.invoke()
                }

                SyncResult.Success(
                    appliedChanges = totalApplied,
                    contentsChanged = anyContentsChanged,
                    annoncesChanged = anyAnnoncesChanged,
                    lastSyncedAtMs = nowMs,
                )
            } catch (e: IOException) {
                val msg = "Connexion indisponible. Les données hors-ligne restent accessibles."
                runCatching { syncStateDao.upsert(SyncStateEntity(KEY_LAST_ERROR, msg)) }
                SyncResult.RetryableError(msg)
            } catch (e: Exception) {
                val msg = "Synchronisation interrompue : ${e.localizedMessage ?: "erreur interne"}"
                runCatching { syncStateDao.upsert(SyncStateEntity(KEY_LAST_ERROR, msg)) }
                SyncResult.FatalError(msg)
            }
        }
    }

    /**
     * Applique une page de changements et enregistre `nextCursor` dans UNE SEULE
     * transaction Room. En cas d'exception, toute la transaction (y compris le curseur)
     * est annulée.
     */
    internal suspend fun applyPageInTransaction(
        changes: List<SyncChangeDto>,
        nextCursor: String,
        beforeCommitHook: (() -> Unit)? = null,
    ): PageApplyStats {
        var applied = 0
        var contentsChanged = false
        var annoncesChanged = false

        db.withTransaction {
            val livresChanges = changes.filter { it.entity == ENTITY_LIVRES }
            val categoriesChanges = changes.filter { it.entity == ENTITY_CATEGORIES }
            val contenusChanges = changes.filter { it.entity == ENTITY_CONTENUS }
            val annoncesChanges = changes.filter { it.entity == ENTITY_ANNONCES }

            // 1. Livres (parents FK)
            for (change in livresChanges) {
                if (applyLivreChange(change)) applied++
            }

            // 2. Catégories (dépendent de livres)
            for (change in categoriesChanges) {
                if (applyCategorieChange(change)) applied++
            }

            // 3. Contenus (dépendent de livres et catégories)
            for (change in contenusChanges) {
                if (applyContenuChange(change)) {
                    applied++
                    contentsChanged = true
                }
            }

            // 4. Annonces (table indépendante)
            for (change in annoncesChanges) {
                if (applyAnnonceChange(change)) {
                    applied++
                    annoncesChanged = true
                }
            }

            beforeCommitHook?.invoke()

            syncStateDao.upsert(SyncStateEntity(KEY_CURSOR, nextCursor))
        }

        return PageApplyStats(
            appliedCount = applied,
            contentsChanged = contentsChanged,
            annoncesChanged = annoncesChanged,
        )
    }

    private suspend fun applyLivreChange(change: SyncChangeDto): Boolean {
        val existing = livreDao.getById(change.id)
        if (existing != null && isCustomLivre(existing)) {
            return false
        }

        return when (change.operation.lowercase()) {
            OP_DELETE -> {
                if (existing != null) {
                    livreDao.archiveById(change.id)
                    true
                } else {
                    false
                }
            }
            OP_UPSERT -> {
                val data = change.data ?: return false
                val targetId = data.optString("id")?.takeIf { it.isNotBlank() } ?: change.id
                if (targetId != change.id) return false

                if (existing != null) {
                    val merged = existing.copy(
                        titre = data.optString("titre") ?: existing.titre,
                        type = data.optString("type") ?: existing.type,
                        langue = data.optString("langue") ?: existing.langue,
                        sousTitre = data.optString("sousTitre") ?: existing.sousTitre,
                        editeur = data.optString("editeur") ?: existing.editeur,
                        nombreTotalAttendu = data.optInt("nombreTotalAttendu") ?: existing.nombreTotalAttendu,
                        estActif = data.optBoolean("estActif") ?: existing.estActif,
                        tags = data.optString("tags") ?: existing.tags,
                        preambule = data.optString("preambule") ?: existing.preambule,
                        mentionFinale = data.optString("mentionFinale") ?: existing.mentionFinale,
                        editionDate = data.optString("editionDate") ?: existing.editionDate,
                        estArchive = false,
                    )
                    livreDao.update(merged)
                } else {
                    val entity = LivreEntity(
                        id = targetId,
                        titre = data.optString("titre").orEmpty(),
                        sousTitre = data.optString("sousTitre").orEmpty(),
                        type = data.optString("type") ?: "cantique",
                        langue = data.optString("langue").orEmpty(),
                        editeur = data.optString("editeur").orEmpty(),
                        nombreTotalAttendu = data.optInt("nombreTotalAttendu") ?: 0,
                        estActif = data.optBoolean("estActif") ?: true,
                        tags = data.optString("tags").orEmpty(),
                        preambule = data.optString("preambule").orEmpty(),
                        mentionFinale = data.optString("mentionFinale").orEmpty(),
                        editionDate = data.optString("editionDate").orEmpty(),
                        estArchive = false,
                    )
                    livreDao.upsert(entity)
                }
                true
            }
            else -> false
        }
    }

    private suspend fun applyCategorieChange(change: SyncChangeDto): Boolean {
        val existing = categorieDao.getById(change.id)
        if (existing != null) {
            val parent = livreDao.getById(existing.livreId)
            if (parent != null && isCustomLivre(parent)) return false
        }

        return when (change.operation.lowercase()) {
            OP_DELETE -> {
                if (existing != null) {
                    categorieDao.archiveById(change.id)
                    true
                } else {
                    false
                }
            }
            OP_UPSERT -> {
                val data = change.data ?: return false
                val targetId = data.optString("id")?.takeIf { it.isNotBlank() } ?: change.id
                if (targetId != change.id) return false

                if (existing != null) {
                    val nextLivreId = data.optString("livreId") ?: existing.livreId
                    val merged = existing.copy(
                        livreId = nextLivreId,
                        titre = data.optString("titre") ?: existing.titre,
                        ordre = data.optInt("ordre") ?: existing.ordre,
                        numeroRomain = data.optString("numeroRomain") ?: existing.numeroRomain,
                        estArchive = false,
                    )
                    categorieDao.update(merged)
                } else {
                    val livreId = data.optString("livreId")?.takeIf { it.isNotBlank() } ?: return false
                    val parent = livreDao.getById(livreId)
                    if (parent != null && isCustomLivre(parent)) return false
                    val entity = CategorieEntity(
                        id = targetId,
                        livreId = livreId,
                        numeroRomain = data.optString("numeroRomain").orEmpty(),
                        ordre = data.optInt("ordre") ?: 0,
                        titre = data.optString("titre").orEmpty(),
                        estArchive = false,
                    )
                    categorieDao.upsert(entity)
                }
                true
            }
            else -> false
        }
    }

    private suspend fun applyContenuChange(change: SyncChangeDto): Boolean {
        val existing = contenuDao.getById(change.id)
        if (existing != null) {
            val parent = livreDao.getById(existing.livreId)
            if (parent != null && isCustomLivre(parent)) return false
        }

        return when (change.operation.lowercase()) {
            OP_DELETE -> {
                if (existing != null) {
                    contenuDao.archiveById(change.id)
                    true
                } else {
                    false
                }
            }
            OP_UPSERT -> {
                val data = change.data ?: return false
                val targetId = data.optString("id")?.takeIf { it.isNotBlank() } ?: change.id
                if (targetId != change.id) return false

                if (existing != null) {
                    val nextLivreId = data.optString("livreId") ?: existing.livreId
                    val nextCategorieId = data.optString("categorieId") ?: existing.categorieId
                    val nextNumero = data.optInt("numero") ?: existing.numero
                    val nextTitre = data.optString("titre") ?: existing.titre
                    val nextTexte = data.optString("texte") ?: existing.texte
                    val nextAuteur = if (data.containsKey("auteur")) data.optNullableString("auteur") else existing.auteur
                    val nextPages = data.optString("pages") ?: existing.pages
                    val nextTags = data.optString("tags") ?: existing.tags
                    val nextIncomplete = data.optBoolean("estNoteIncomplete") ?: existing.estNoteIncomplete
                    val nextKind = data.optString("kind") ?: existing.kind
                    val nextLabel = data.optString("label") ?: existing.label
                    val nextHierarchie = data.optString("hierarchie") ?: existing.hierarchie
                    val nextChapitre = data.optString("chapitre") ?: existing.chapitre
                    val nextSection = data.optString("section") ?: existing.section
                    val nextNoteOrigine = if (data.containsKey("noteOrigine")) {
                        data.optNullableString("noteOrigine")
                    } else {
                        existing.noteOrigine
                    }
                    val nextAnnotationsJson = if (data.containsKey("annotationsJson")) {
                        data.optJsonString("annotationsJson", moshi)
                    } else {
                        existing.annotationsJson
                    }
                    val nextTexteNormalise = data.optString("texteNormalise")
                        ?.takeIf { it.isNotBlank() }
                        ?: computeNormalizedText(
                            numero = nextNumero,
                            label = nextLabel,
                            titre = nextTitre,
                            auteur = nextAuteur,
                            tags = nextTags,
                            hierarchie = nextHierarchie,
                            chapitre = nextChapitre,
                            section = nextSection,
                            texte = nextTexte,
                        )

                    val merged = existing.copy(
                        livreId = nextLivreId,
                        categorieId = nextCategorieId,
                        numero = nextNumero,
                        titre = nextTitre,
                        texte = nextTexte,
                        auteur = nextAuteur,
                        pages = nextPages,
                        tags = nextTags,
                        estFavori = existing.estFavori, // Règle absolue : ne jamais modifier estFavori
                        estNoteIncomplete = nextIncomplete,
                        texteNormalise = nextTexteNormalise,
                        kind = nextKind,
                        label = nextLabel,
                        hierarchie = nextHierarchie,
                        chapitre = nextChapitre,
                        section = nextSection,
                        noteOrigine = nextNoteOrigine,
                        annotationsJson = nextAnnotationsJson,
                        estArchive = false,
                    )
                    contenuDao.update(merged)
                } else {
                    val livreId = data.optString("livreId")?.takeIf { it.isNotBlank() } ?: return false
                    val categorieId = data.optString("categorieId")?.takeIf { it.isNotBlank() } ?: return false
                    val parent = livreDao.getById(livreId)
                    if (parent != null && isCustomLivre(parent)) return false

                    val numero = data.optInt("numero") ?: 0
                    val titre = data.optString("titre").orEmpty()
                    val texte = data.optString("texte").orEmpty()
                    val auteur = data.optNullableString("auteur")
                    val tags = data.optString("tags").orEmpty()
                    val label = data.optString("label").orEmpty()
                    val hierarchie = data.optString("hierarchie").orEmpty()
                    val chapitre = data.optString("chapitre").orEmpty()
                    val section = data.optString("section").orEmpty()
                    val texteNormalise = data.optString("texteNormalise")
                        ?.takeIf { it.isNotBlank() }
                        ?: computeNormalizedText(
                            numero = numero,
                            label = label,
                            titre = titre,
                            auteur = auteur,
                            tags = tags,
                            hierarchie = hierarchie,
                            chapitre = chapitre,
                            section = section,
                            texte = texte,
                        )

                    val entity = ContenuEntity(
                        id = targetId,
                        livreId = livreId,
                        categorieId = categorieId,
                        numero = numero,
                        titre = titre,
                        auteur = auteur,
                        pages = data.optString("pages").orEmpty(),
                        texte = texte,
                        tags = tags,
                        estFavori = false,
                        estNoteIncomplete = data.optBoolean("estNoteIncomplete") ?: false,
                        texteNormalise = texteNormalise,
                        kind = data.optString("kind") ?: "cantique",
                        label = label,
                        hierarchie = hierarchie,
                        chapitre = chapitre,
                        section = section,
                        noteOrigine = data.optNullableString("noteOrigine"),
                        annotationsJson = if (data.containsKey("annotationsJson")) {
                            data.optJsonString("annotationsJson", moshi)
                        } else {
                            null
                        },
                        estArchive = false,
                    )
                    // Utilisation de @Upsert (jamais REPLACE) pour ne jamais déclencher ON DELETE CASCADE
                    contenuDao.upsert(entity)
                }
                true
            }
            else -> false
        }
    }

    private suspend fun applyAnnonceChange(change: SyncChangeDto): Boolean {
        return when (change.operation.lowercase()) {
            OP_DELETE -> {
                annonceDao.deleteById(change.id)
                true
            }
            OP_UPSERT -> {
                val data = change.data ?: return false
                val targetId = data.optString("id")?.takeIf { it.isNotBlank() } ?: change.id
                val existing = annonceDao.getById(targetId)
                val nextImagePath = if (data.containsKey("image_path")) {
                    data.optNullableString("image_path")
                } else {
                    existing?.imagePath
                }
                val entity = AnnonceEntity(
                    id = targetId,
                    titre = data.optString("titre") ?: existing?.titre.orEmpty(),
                    texte = data.optString("texte") ?: existing?.texte.orEmpty(),
                    imagePath = nextImagePath,
                    changedAt = change.changedAt.ifBlank { existing?.changedAt.orEmpty() },
                    estLue = existing?.estLue ?: false,
                )
                annonceDao.upsert(entity)
                true
            }
            else -> false
        }
    }

    private fun isCustomLivre(livre: LivreEntity): Boolean {
        val hasCustomTag = livre.tags.split(",")
            .any { it.trim().equals("custom", ignoreCase = true) }
        return hasCustomTag && livre.id !in HymnalRepository.BUNDLED_LIVRE_IDS
    }

    private fun computeNormalizedText(
        numero: Int,
        label: String,
        titre: String,
        auteur: String?,
        tags: String,
        hierarchie: String,
        chapitre: String,
        section: String,
        texte: String,
    ): String {
        val raw = listOf(
            numero.toString(),
            label,
            titre,
            auteur.orEmpty(),
            tags,
            hierarchie,
            chapitre,
            section,
            texte,
        ).joinToString(" ")
        return TextNormalizer.normalize(raw)
    }

    internal data class PageApplyStats(
        val appliedCount: Int,
        val contentsChanged: Boolean,
        val annoncesChanged: Boolean,
    )

    companion object {
        const val INITIAL_CURSOR = "2026-12-28T06:34:07.392921Z~2632"
        const val KEY_CURSOR = "cursor"
        const val KEY_LAST_SYNC_MS = "last_sync_success_ms"
        const val KEY_LAST_ERROR = "last_sync_error"
        const val KEY_LAST_COUNT = "last_sync_applied_count"

        private const val ENTITY_LIVRES = "livres"
        private const val ENTITY_CATEGORIES = "categories"
        private const val ENTITY_CONTENUS = "contenus"
        private const val ENTITY_ANNONCES = "annonces"

        private const val OP_UPSERT = "upsert"
        private const val OP_DELETE = "delete"

        private const val DEFAULT_LIMIT = 200
        private const val MAX_PAGES_PER_RUN = 100
    }
}

private fun Map<String, Any?>.optString(key: String): String? {
    if (!containsKey(key)) return null
    val value = this[key] ?: return null
    return when (value) {
        is String -> value
        is Number -> if (value is Double && value % 1.0 == 0.0) value.toLong().toString() else value.toString()
        is Boolean -> value.toString()
        else -> value.toString()
    }
}

private fun Map<String, Any?>.optNullableString(key: String): String? {
    if (!containsKey(key)) return null
    val value = this[key] ?: return null
    return value.toString()
}

private fun Map<String, Any?>.optInt(key: String): Int? {
    if (!containsKey(key)) return null
    val value = this[key] ?: return null
    return when (value) {
        is Number -> value.toInt()
        is String -> value.trim().toIntOrNull()
        else -> null
    }
}

private fun Map<String, Any?>.optBoolean(key: String): Boolean? {
    if (!containsKey(key)) return null
    val value = this[key] ?: return null
    return when (value) {
        is Boolean -> value
        is Number -> value.toInt() != 0
        is String -> when (value.trim().lowercase()) {
            "true", "1" -> true
            "false", "0" -> false
            else -> null
        }
        else -> null
    }
}

private fun Map<String, Any?>.optJsonString(key: String, moshi: Moshi): String? {
    if (!containsKey(key)) return null
    val value = this[key] ?: return null
    return if (value is String) {
        value
    } else {
        runCatching { moshi.adapter(Any::class.java).toJson(value) }.getOrNull()
    }
}

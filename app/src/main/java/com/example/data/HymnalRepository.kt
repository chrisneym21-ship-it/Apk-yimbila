package com.example.data

import android.content.Context
import com.example.data.local.AnnonceEntity
import com.example.data.local.CategorieAvecNombre
import com.example.data.local.CategorieEntity
import com.example.data.local.ContenuAvecMeta
import com.example.data.local.ContenuEntity
import com.example.data.local.HymnalDatabase
import com.example.data.local.ListeCulteAvecNombre
import com.example.data.local.ListeCulteEntity
import com.example.data.local.ListeCulteItemDetail
import com.example.data.local.ListeCulteItemEntity
import com.example.data.local.LivreAvecNombre
import com.example.data.local.LivreEntity
import com.example.domain.CustomDocumentDraft
import com.example.domain.CustomEntryDraft
import com.example.domain.DocumentTemplateType
import androidx.room.withTransaction
import com.example.data.backup.BackupCategorieDto
import com.example.data.backup.BackupContenuDto
import com.example.data.backup.BackupCounts
import com.example.data.backup.BackupCustomDocSummary
import com.example.data.backup.BackupListeCulteDto
import com.example.data.backup.BackupListeCulteItemDto
import com.example.data.backup.BackupLivreDto
import com.example.data.backup.BackupPackage
import com.example.data.backup.BackupPreferencesDto
import com.example.data.backup.BackupRestoreResult
import com.example.data.backup.BACKUP_FORMAT_DOCUMENT
import com.example.data.backup.BACKUP_FORMAT_FULL
import com.example.data.backup.BACKUP_SCHEMA_VERSION
import com.example.data.backup.RestoreMode
import com.example.domain.TextNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

class HymnalRepository(
    private val context: Context,
    private val db: HymnalDatabase,
) {
    private val livreDao = db.livreDao()
    private val categorieDao = db.categorieDao()
    private val contenuDao = db.contenuDao()
    private val listeCulteDao = db.listeCulteDao()
    private val annonceDao = db.annonceDao()

    fun observeLivres(): Flow<List<LivreAvecNombre>> = livreDao.observeAllLivres()

    fun observeCategories(livreId: String): Flow<List<CategorieAvecNombre>> =
        categorieDao.observeCategoriesForLivre(livreId)

    fun observeContenus(livreId: String): Flow<List<ContenuAvecMeta>> =
        contenuDao.observeContenusForLivre(livreId)

    fun observeAllContenusGlobal(): Flow<List<ContenuAvecMeta>> =
        contenuDao.observeAllContenusGlobal()

    fun observeFavorites(): Flow<List<ContenuAvecMeta>> = contenuDao.observeFavorites()

    fun observeContenuById(id: String): Flow<ContenuAvecMeta?> = contenuDao.observeContenuById(id)

    fun observeListesCulte(): Flow<List<ListeCulteAvecNombre>> = listeCulteDao.observeAllListes()

    fun observeItemsForListe(listeId: Long): Flow<List<ListeCulteItemDetail>> =
        listeCulteDao.observeItemsForListe(listeId)

    fun observeAllListeItemsDetailed(): Flow<List<ListeCulteItemDetail>> =
        listeCulteDao.observeAllItemsDetailed()

    fun observeAllAnnonces(): Flow<List<AnnonceEntity>> = annonceDao.observeAll()

    fun observeLatestAnnonces(limit: Int = 3): Flow<List<AnnonceEntity>> =
        annonceDao.observeLatest(limit)

    fun observeUnreadAnnoncesCount(): Flow<Int> = annonceDao.observeUnreadCount()

    fun observeAnnonceById(id: String): Flow<AnnonceEntity?> = annonceDao.observeById(id)

    suspend fun markAnnonceAsRead(id: String) = withContext(Dispatchers.IO) {
        annonceDao.markAsRead(id)
    }

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (livreDao.count() == 0) {
            val lot1Json = context.assets.open("data/cantiques_lot1.json").bufferedReader().use { it.readText() }
            val parsedLot1 = JsonLotImporter.parseLotJson(lot1Json)
            livreDao.insertIgnore(parsedLot1.livre)
            categorieDao.insertAllIgnore(parsedLot1.categories)
            contenuDao.insertAll(parsedLot1.contenus)

            val lot2Json = context.assets.open("data/cantiques_lot2_16_210.json").bufferedReader().use { it.readText() }
            val parsedLot2 = JsonLotImporter.parseLotJson(lot2Json)
            parsedLot2.categories.forEach { cat ->
                if (categorieDao.getById(cat.id) == null) {
                    categorieDao.insertIgnore(cat)
                } else {
                    categorieDao.updateTitle(cat.id, cat.titre)
                }
            }
            contenuDao.insertAll(parsedLot2.contenus)

            // Mark two classic hymns as initial favorites for instant preview
            contenuDao.setFavorite("yimbila_eec_1", true)
            contenuDao.setFavorite("yimbila_eec_4", true)
        } else if (contenuDao.countForLivre("yimbila_eec") < 210) {
            val lot2Json = context.assets.open("data/cantiques_lot2_16_210.json").bufferedReader().use { it.readText() }
            importJsonLot(lot2Json)
        }

        // Always ensure Nkunga mia Kintwadi (947 cantiques complets, n° 1–947) is seeded & updated offline
        val nmkLivre = livreDao.getById("nkunga_mia_kintwadi")
        if (nmkLivre == null ||
            contenuDao.countForLivre("nkunga_mia_kintwadi") < 947 ||
            nmkLivre.editionDate != JsonLotImporter.NMK_EDITION_DATE
        ) {
            val nmkJson = context.assets.open("data/nkunga_mia_kintwadi.json").bufferedReader().use { it.readText() }
            importJsonLot(
                jsonString = nmkJson,
                forcedLivreId = "nkunga_mia_kintwadi",
                forcedLivreTitre = "Nkunga mia Kintwadi",
            )
        }

        // Always ensure Cantique des chants (138 cantiques, n° 1–138) is seeded & updated offline
        val cdcLivre = livreDao.getById("cantique_des_chants")
        if (cdcLivre == null ||
            contenuDao.countForLivre("cantique_des_chants") < 138 ||
            cdcLivre.editionDate != JsonLotImporter.CDC_EDITION_DATE
        ) {
            val cdcJson = context.assets.open("data/cantique_des_chants.json").bufferedReader().use { it.readText() }
            importJsonLot(
                jsonString = cdcJson,
                forcedLivreId = "cantique_des_chants",
                forcedLivreTitre = "Cantique des chants",
            )
        }

        // Always ensure the ECODI 2016 Internal Regulations document is seeded offline
        if (livreDao.exists("eec-ecodi-reglement-2016") == 0 ||
            contenuDao.countForLivre("eec-ecodi-reglement-2016") < 152
        ) {
            val ecodiJson = context.assets.open("data/reglement_interieur_ecodi.json").bufferedReader().use { it.readText() }
            importJsonLot(ecodiJson)
        }

        // Always ensure the JEEC 2008 Internal Regulations document is seeded offline
        if (livreDao.exists("eec-jeec-reglement-2008") == 0 ||
            contenuDao.countForLivre("eec-jeec-reglement-2008") < 115
        ) {
            val jeecJson = context.assets.open("data/reglement_interieur_jeec.json").bufferedReader().use { it.readText() }
            importJsonLot(jeecJson)
        }

        // Always ensure the EEC 2011 Textes Fondamentaux (603 articles + 4 doctrinal sections) are seeded offline
        if (livreDao.exists("eec-textes-fondamentaux-2011") == 0 ||
            contenuDao.countForLivre("eec-textes-fondamentaux-2011") < 607
        ) {
            val eecTfJson = context.assets.open("data/textes_fondamentaux_eec.json").bufferedReader().use { it.readText() }
            importJsonLot(eecTfJson)
        }

        // Always ensure the CBE 2001/2010 Internal Regulations (138 articles) are seeded offline
        if (livreDao.exists("eec-cbe-reglement-2010") == 0 ||
            contenuDao.countForLivre("eec-cbe-reglement-2010") < 138
        ) {
            val cbeJson = context.assets.open("data/reglement_interieur_cbe.json").bufferedReader().use { it.readText() }
            importJsonLot(cbeJson)
        }

        // Always ensure the EUC 2015 Textes Fondamentaux (252 articles) are seeded offline
        if (livreDao.exists("eec-euc-textes-fondamentaux-2015") == 0 ||
            contenuDao.countForLivre("eec-euc-textes-fondamentaux-2015") < 252
        ) {
            val eucJson = context.assets.open("data/textes_fondamentaux_euc.json").bufferedReader().use { it.readText() }
            importJsonLot(eucJson)
        }

        if (listeCulteDao.count() == 0) {
            val listeId = listeCulteDao.insertListe(
                ListeCulteEntity(
                    nom = "Culte du Dimanche",
                    dateLabel = "Prochain culte",
                    description = "Sélection prête pour le déroulement du culte",
                )
            )
            listeCulteDao.insertItems(
                listOf(
                    ListeCulteItemEntity(listeId = listeId, contenuId = "yimbila_eec_1", ordre = 1, note = "Entrée"),
                    ListeCulteItemEntity(listeId = listeId, contenuId = "yimbila_eec_4", ordre = 2, note = "Louange"),
                    ListeCulteItemEntity(listeId = listeId, contenuId = "yimbila_eec_13", ordre = 3, note = "Offrandes"),
                    ListeCulteItemEntity(listeId = listeId, contenuId = "yimbila_eec_11", ordre = 4, note = "Envoi"),
                )
            )
        }
    }

    suspend fun importJsonLot(
        jsonString: String,
        forcedLivreId: String? = null,
        forcedLivreTitre: String? = null,
    ): Int = withContext(Dispatchers.IO) {
        val parsed = JsonLotImporter.parseLotJson(
            jsonString = jsonString,
            forcedLivreId = forcedLivreId,
            forcedLivreTitre = forcedLivreTitre,
        )
        if (livreDao.exists(parsed.livre.id) == 0) {
            livreDao.insertIgnore(parsed.livre)
        } else {
            livreDao.updateMetadata(
                id = parsed.livre.id,
                editeur = parsed.livre.editeur,
                nombreTotalAttendu = parsed.livre.nombreTotalAttendu,
                mentionFinale = parsed.livre.mentionFinale,
                editionDate = parsed.livre.editionDate,
            )
        }
        for (cat in parsed.categories) {
            val existing = categorieDao.getById(cat.id)
            if (existing == null) {
                categorieDao.insertIgnore(cat)
            } else if (cat.titre.isNotBlank() && existing.titre != cat.titre) {
                categorieDao.updateTitle(cat.id, cat.titre)
            }
        }
        val preservedFavorites = parsed.contenus.map { contenu ->
            val wasFav = contenuDao.isFavorite(contenu.id) ?: false
            contenu.copy(estFavori = wasFav)
        }
        contenuDao.upsertAllPreservingCascade(preservedFavorites)
        preservedFavorites.size
    }

    suspend fun toggleFavorite(contenuId: String, currentFavorite: Boolean) =
        withContext(Dispatchers.IO) {
            contenuDao.setFavorite(contenuId, !currentFavorite)
        }

    suspend fun createListeCulte(nom: String, dateLabel: String, description: String = ""): Long =
        withContext(Dispatchers.IO) {
            listeCulteDao.insertListe(
                ListeCulteEntity(
                    nom = nom.trim(),
                    dateLabel = dateLabel.trim().ifBlank { "Culte" },
                    description = description.trim(),
                )
            )
        }

    suspend fun deleteListeCulte(listeId: Long) = withContext(Dispatchers.IO) {
        listeCulteDao.deleteListe(listeId)
    }

    suspend fun pinContenuToListe(listeId: Long, contenuId: String, note: String) =
        withContext(Dispatchers.IO) {
            val nextOrdre = listeCulteDao.maxOrdre(listeId) + 1
            listeCulteDao.insertItem(
                ListeCulteItemEntity(
                    listeId = listeId,
                    contenuId = contenuId,
                    ordre = nextOrdre,
                    note = note.trim(),
                )
            )
        }

    suspend fun removeItemFromListe(itemId: Long) = withContext(Dispatchers.IO) {
        listeCulteDao.deleteItem(itemId)
    }

    suspend fun moveItem(items: List<ListeCulteItemDetail>, fromIndex: Int, toIndex: Int) =
        withContext(Dispatchers.IO) {
            if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) return@withContext
            val mutable = items.toMutableList()
            val moved = mutable.removeAt(fromIndex)
            mutable.add(toIndex, moved)
            mutable.forEachIndexed { idx, detail ->
                listeCulteDao.updateItemOrdre(detail.itemId, idx + 1)
            }
        }

    suspend fun saveCustomDocument(draft: CustomDocumentDraft): String = withContext(Dispatchers.IO) {
        val cleanTitle = draft.titre.trim()
        val slug = TextNormalizer.normalize(cleanTitle)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(28)
            .ifBlank { "doc" }
        val livreId = draft.existingLivreId
            ?: "custom_${draft.templateType.dbType}_${slug}_${UUID.randomUUID().toString().take(6)}"

        val userTags = draft.tags.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals("custom", ignoreCase = true) }
        val storedTags = (userTags + "custom").distinct().joinToString(", ")

        val validEntries = draft.entries.filter {
            it.titre.isNotBlank() || it.texte.isNotBlank()
        }

        val livre = LivreEntity(
            id = livreId,
            titre = cleanTitle,
            sousTitre = draft.sousTitre.trim().ifBlank { draft.templateType.label },
            type = draft.templateType.dbType,
            langue = draft.langue.trim().ifBlank { draft.templateType.defaultLang },
            editeur = draft.editeur.trim().ifBlank { "Création locale" },
            nombreTotalAttendu = validEntries.size,
            estActif = true,
            tags = storedTags,
            preambule = draft.preambule.trim(),
            mentionFinale = draft.mentionFinale.trim(),
            editionDate = draft.editionDate.trim(),
        )

        if (livreDao.exists(livreId) == 0) {
            livreDao.insertIgnore(livre)
        } else {
            livreDao.update(livre)
        }

        // Build deterministic categories from unique section names preserving appearance order
        val sectionOrder = linkedMapOf<String, CategorieEntity>()
        val existingCats = categorieDao.getForLivre(livreId).associateBy { it.titre.trim() }
        validEntries.forEachIndexed { idx, entry ->
            val sectionName = entry.section.trim().ifBlank { draft.templateType.defaultSectionName }
            if (!sectionOrder.containsKey(sectionName)) {
                val order = sectionOrder.size + 1
                val roman = toRomanSimple(order)
                val catId = existingCats[sectionName]?.id
                    ?: "${livreId}_cat_${order}"
                sectionOrder[sectionName] = CategorieEntity(
                    id = catId,
                    livreId = livreId,
                    numeroRomain = when (draft.templateType) {
                        DocumentTemplateType.BIBLE -> sectionName.removePrefix("Chapitre").trim().take(6).ifBlank { order.toString() }
                        else -> roman
                    },
                    ordre = order,
                    titre = sectionName,
                )
            }
        }
        if (sectionOrder.isEmpty()) {
            sectionOrder[draft.templateType.defaultSectionName] = CategorieEntity(
                id = "${livreId}_cat_1",
                livreId = livreId,
                numeroRomain = "I",
                ordre = 1,
                titre = draft.templateType.defaultSectionName,
            )
        }

        val kind = when (draft.templateType) {
            DocumentTemplateType.RECUEIL -> "cantique"
            DocumentTemplateType.REGLEMENT -> "article"
            DocumentTemplateType.BIBLE -> "verset"
            DocumentTemplateType.ARTICLE -> "article"
        }

        val contenus = validEntries.mapIndexed { idx, entry ->
            val sectionName = entry.section.trim().ifBlank { draft.templateType.defaultSectionName }
            val cat = sectionOrder.getValue(sectionName)
            val num = entry.numero.trim().toIntOrNull() ?: (idx + 1)
            val contenuId = entry.existingContenuId?.takeIf { it.isNotBlank() }
                ?: "${livreId}_${entry.localId.ifBlank { (idx + 1).toString() }}"
            val label = when (draft.templateType) {
                DocumentTemplateType.RECUEIL -> "Cantique n° $num"
                DocumentTemplateType.REGLEMENT -> "Article $num"
                DocumentTemplateType.BIBLE -> {
                    val ch = entry.sousSection.trim().ifBlank { sectionName }
                    "$ch:$num"
                }
                DocumentTemplateType.ARTICLE -> entry.titre.trim().ifBlank { "Section $num" }
            }
            val titleText = when (draft.templateType) {
                DocumentTemplateType.BIBLE -> entry.titre.trim().ifBlank { entry.texte.trim().take(64) }
                else -> entry.titre.trim().ifBlank { label }
            }
            val hierarchie = when (draft.templateType) {
                DocumentTemplateType.REGLEMENT -> listOf(sectionName, entry.sousSection.trim()).filter { it.isNotBlank() }.joinToString(" > ")
                DocumentTemplateType.BIBLE -> listOf(cleanTitle, entry.sousSection.trim().ifBlank { sectionName }).filter { it.isNotBlank() }.joinToString(" > ")
                else -> sectionName
            }
            val wasFav = contenuDao.isFavorite(contenuId) ?: false
            val normalizedBlob = TextNormalizer.normalize(
                listOf(num.toString(), label, titleText, entry.auteur, sectionName, entry.sousSection, entry.texte, draft.tags).joinToString(" ")
            )
            ContenuEntity(
                id = contenuId,
                livreId = livreId,
                categorieId = cat.id,
                numero = num,
                titre = titleText,
                auteur = entry.auteur.trim().ifBlank { null },
                pages = "",
                texte = entry.texte.trim(),
                tags = storedTags,
                estFavori = wasFav,
                estNoteIncomplete = false,
                texteNormalise = normalizedBlob,
                kind = kind,
                label = label,
                hierarchie = hierarchie,
                chapitre = entry.sousSection.trim(),
                section = sectionName,
                noteOrigine = entry.note.trim().ifBlank { null },
            )
        }

        categorieDao.insertAll(sectionOrder.values.toList())
        if (contenus.isNotEmpty()) {
            contenuDao.upsertAllPreservingCascade(contenus)
            contenuDao.deleteForLivreNotIn(livreId, contenus.map { it.id })
        } else {
            contenuDao.deleteForLivre(livreId)
        }
        livreId
    }

    suspend fun loadCustomDocumentDraft(livreId: String): CustomDocumentDraft? = withContext(Dispatchers.IO) {
        val livre = livreDao.getById(livreId) ?: return@withContext null
        val templateType = DocumentTemplateType.fromDbType(livre.type)
        val catsById = categorieDao.getForLivre(livreId).associateBy { it.id }
        val entries = contenuDao.getForLivre(livreId).mapIndexed { idx, c ->
            CustomEntryDraft(
                localId = "existing_${idx}_${c.id.takeLast(6)}",
                existingContenuId = c.id,
                numero = c.numero.toString(),
                titre = c.titre,
                section = c.section.ifBlank { catsById[c.categorieId]?.titre.orEmpty() },
                sousSection = c.chapitre,
                auteur = c.auteur.orEmpty(),
                texte = c.texte,
                note = c.noteOrigine.orEmpty(),
            )
        }
        val cleanTags = livre.tags.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals("custom", ignoreCase = true) }
            .joinToString(", ")

        CustomDocumentDraft(
            existingLivreId = livre.id,
            templateType = templateType,
            titre = livre.titre,
            sousTitre = livre.sousTitre,
            langue = livre.langue,
            editeur = livre.editeur,
            editionDate = livre.editionDate,
            tags = cleanTags,
            preambule = livre.preambule,
            mentionFinale = livre.mentionFinale,
            entries = entries,
        )
    }

    suspend fun deleteCustomDocument(livreId: String): Boolean = withContext(Dispatchers.IO) {
        val livre = livreDao.getById(livreId) ?: return@withContext false
        val isCustom = livre.tags.split(",").any { it.trim().equals("custom", ignoreCase = true) }
        if (!isCustom) return@withContext false
        livreDao.deleteById(livreId)
        true
    }

    companion object {
        val BUNDLED_LIVRE_IDS: Set<String> = setOf(
            "yimbila_eec",
            "nkunga_mia_kintwadi",
            "cantique_des_chants",
            "eec-ecodi-reglement-2016",
            "eec-jeec-reglement-2008",
            "eec-textes-fondamentaux-2011",
            "eec-cbe-reglement-2010",
            "eec-euc-textes-fondamentaux-2015",
        )
    }

    fun isCustomLivre(livre: LivreEntity): Boolean {
        val hasCustomTag = livre.tags.split(",")
            .any { it.trim().equals("custom", ignoreCase = true) }
        return hasCustomTag && livre.id !in BUNDLED_LIVRE_IDS
    }

    suspend fun getCustomLivresSummary(): List<BackupCustomDocSummary> = withContext(Dispatchers.IO) {
        val allLivres = livreDao.getAllLivres()
        val customLivres = allLivres.filter { isCustomLivre(it) }
        if (customLivres.isEmpty()) return@withContext emptyList()
        val customContenus = customLivres.map { it.id }.chunked(500)
            .flatMap { contenuDao.getForLivres(it) }
        val countsByLivre = customContenus.groupingBy { it.livreId }.eachCount()
        customLivres.map { livre ->
            BackupCustomDocSummary(
                livreId = livre.id,
                titre = livre.titre,
                type = livre.type,
                entriesCount = countsByLivre[livre.id] ?: 0,
            )
        }
    }

    suspend fun computeCurrentCounts(modifiedBundledIds: Set<String>): BackupCounts =
        withContext(Dispatchers.IO) {
            val allLivres = livreDao.getAllLivres()
            val customIds = allLivres.filter { isCustomLivre(it) }.map { it.id }
            val customEntriesCount = if (customIds.isEmpty()) {
                0
            } else {
                customIds.chunked(500).sumOf { contenuDao.getForLivres(it).size }
            }
            val bundledOverrideCount = if (modifiedBundledIds.isEmpty()) {
                0
            } else {
                modifiedBundledIds.toList().chunked(500)
                    .flatMap { contenuDao.getByIds(it) }
                    .count { it.livreId in BUNDLED_LIVRE_IDS }
            }
            val favoriteCount = contenuDao.getFavoriteIds().size
            val listsCount = listeCulteDao.getAllListes().size
            val itemsCount = listeCulteDao.getAllItems().size
            BackupCounts(
                customDocumentsCount = customIds.size,
                entriesCount = customEntriesCount,
                bundledOverridesCount = bundledOverrideCount,
                favoritesCount = favoriteCount,
                worshipListsCount = listsCount,
                worshipListItemsCount = itemsCount,
            )
        }

    suspend fun buildBackupPackage(
        source: String,
        modifiedBundledIds: Set<String>,
        preferences: BackupPreferencesDto?,
    ): BackupPackage = withContext(Dispatchers.IO) {
        val allLivres = livreDao.getAllLivres()
        val customLivres = allLivres.filter { isCustomLivre(it) }
        val customIds = customLivres.map { it.id }

        val customCategories = customIds.chunked(500)
            .flatMap { categorieDao.getCategoriesForLivres(it) }
        val customContenus = customIds.chunked(500)
            .flatMap { contenuDao.getForLivres(it) }

        val bundledOverrides = if (modifiedBundledIds.isEmpty()) {
            emptyList()
        } else {
            modifiedBundledIds.toList().chunked(500)
                .flatMap { contenuDao.getByIds(it) }
                .filter { it.livreId in BUNDLED_LIVRE_IDS }
        }

        val favoriteIds = contenuDao.getFavoriteIds()
        val worshipLists = listeCulteDao.getAllListes()
        val worshipListItems = listeCulteDao.getAllItems()

        BackupPackage(
            format = BACKUP_FORMAT_FULL,
            schemaVersion = BACKUP_SCHEMA_VERSION,
            appVersion = "1.0",
            exportedAt = System.currentTimeMillis(),
            source = source,
            customLivres = customLivres.map { it.toBackupDto() },
            customCategories = customCategories.map { it.toBackupDto() },
            customContenus = customContenus.map { it.toBackupDto() },
            bundledOverrides = bundledOverrides.map { it.toBackupDto() },
            favoriteIds = favoriteIds,
            worshipLists = worshipLists.map { it.toBackupDto() },
            worshipListItems = worshipListItems.map { it.toBackupDto() },
            preferences = preferences,
        )
    }

    suspend fun exportSingleDocumentPackage(livreId: String): BackupPackage? =
        withContext(Dispatchers.IO) {
            val livre = livreDao.getById(livreId) ?: return@withContext null
            val categories = categorieDao.getForLivre(livreId)
            val contenus = contenuDao.getForLivre(livreId)
            val favIds = contenus.filter { it.estFavori }.map { it.id }
            BackupPackage(
                format = BACKUP_FORMAT_DOCUMENT,
                schemaVersion = BACKUP_SCHEMA_VERSION,
                appVersion = "1.0",
                exportedAt = System.currentTimeMillis(),
                source = "document_export",
                customLivres = listOf(livre.toBackupDto()),
                customCategories = categories.map { it.toBackupDto() },
                customContenus = contenus.map { it.toBackupDto() },
                bundledOverrides = emptyList(),
                favoriteIds = favIds,
                worshipLists = emptyList(),
                worshipListItems = emptyList(),
                preferences = null,
            )
        }

    suspend fun restoreBackup(
        pkg: BackupPackage,
        mode: RestoreMode,
        currentModifiedBundledIds: Set<String>,
        safetyBackupCreated: Boolean = false,
        safetyBackupName: String? = null,
    ): Pair<BackupRestoreResult.Success, Set<String>> = withContext(Dispatchers.IO) {
        val effectiveMode = if (pkg.isSingleDocument) RestoreMode.MERGE else mode
        val updatedModifiedIds = if (effectiveMode == RestoreMode.REPLACE) {
            mutableSetOf()
        } else {
            currentModifiedBundledIds.toMutableSet()
        }

        val result = db.withTransaction {
            val existingBundledIds = BUNDLED_LIVRE_IDS

            // En mode REPLACE sur sauvegarde complète, supprimer uniquement les ouvrages personnalisés,
            // jamais les recueils intégrés.
            if (effectiveMode == RestoreMode.REPLACE) {
                val customToDelete = livreDao.getAllLivres()
                    .filter { isCustomLivre(it) }
                    .map { it.id }
                if (customToDelete.isNotEmpty()) {
                    customToDelete.chunked(500).forEach { livreDao.deleteLivresByIds(it) }
                }
                contenuDao.clearAllFavorites()
                listeCulteDao.deleteAllListes()
            }

            // 1. Importer les livres personnalisés (en protégeant toujours les IDs intégrés)
            val allowedLivres = pkg.customLivres.filter { it.id !in existingBundledIds }
            val allowedLivreIds = allowedLivres.map { it.id }.toSet()
            allowedLivres.forEach { dto ->
                val ensuredTags = dto.tags.split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && !it.equals("custom", ignoreCase = true) }
                    .let { (it + "custom").distinct().joinToString(", ") }
                val entity = dto.toEntity(tagsOverride = ensuredTags)
                if (livreDao.exists(entity.id) == 0) {
                    livreDao.insertIgnore(entity)
                } else {
                    livreDao.update(entity)
                }
            }

            // 2. Importer les catégories des livres personnalisés importés
            val allowedCategories = pkg.customCategories
                .filter { it.livreId in allowedLivreIds }
                .map { it.toEntity() }
            if (allowedCategories.isNotEmpty()) {
                categorieDao.insertAll(allowedCategories)
            }

            // 3. Importer les contenus des livres personnalisés (conserve annotationsJson)
            val allowedContenus = pkg.customContenus
                .filter { it.livreId in allowedLivreIds }
                .map { it.toEntity() }
            if (allowedContenus.isNotEmpty()) {
                contenuDao.upsertAllPreservingCascade(allowedContenus)
            }

            // 4. Importer les modifications/annotations sur les recueils intégrés
            val allowedOverrides = pkg.bundledOverrides
                .filter { it.livreId in existingBundledIds }
            var appliedOverrides = 0
            if (allowedOverrides.isNotEmpty()) {
                val existingCatsMap = allowedOverrides.map { it.livreId }.distinct()
                    .chunked(500)
                    .flatMap { categorieDao.getCategoriesForLivres(it) }
                    .map { it.id }
                    .toSet()
                val validOverrideEntities = allowedOverrides
                    .filter { it.categorieId in existingCatsMap || livreDao.exists(it.livreId) > 0 }
                    .map { dto ->
                        dto.toEntity()
                    }
                if (validOverrideEntities.isNotEmpty()) {
                    contenuDao.upsertAllPreservingCascade(validOverrideEntities)
                    validOverrideEntities.forEach { updatedModifiedIds.add(it.id) }
                    appliedOverrides = validOverrideEntities.size
                }
            }

            // 5. Favoris (union en MERGE, remplacement en REPLACE)
            val validFavoriteIds = if (pkg.favoriteIds.isEmpty()) {
                emptyList()
            } else {
                pkg.favoriteIds.distinct().chunked(500)
                    .flatMap { contenuDao.getByIds(it) }
                    .map { it.id }
            }
            if (validFavoriteIds.isNotEmpty()) {
                validFavoriteIds.chunked(500).forEach { contenuDao.setFavorites(it) }
            }

            // 6. Listes de culte & éléments ordonnés (ignorées pour un document seul)
            var appliedLists = 0
            if (!pkg.isSingleDocument && pkg.worshipLists.isNotEmpty()) {
                val existingListsByKey = if (effectiveMode == RestoreMode.MERGE) {
                    listeCulteDao.getAllListes().associateBy {
                        it.nom.trim().lowercase() to it.dateLabel.trim().lowercase()
                    }.toMutableMap()
                } else {
                    mutableMapOf()
                }
                val idRemap = mutableMapOf<Long, Long>()
                val existingItemsByList = if (effectiveMode == RestoreMode.MERGE) {
                    listeCulteDao.getAllItems().groupBy { it.listeId }.toMutableMap()
                } else {
                    mutableMapOf()
                }

                for (listDto in pkg.worshipLists) {
                    val key = listDto.nom.trim().lowercase() to listDto.dateLabel.trim().lowercase()
                    val existing = existingListsByKey[key]
                    val targetId = if (effectiveMode == RestoreMode.MERGE && existing != null) {
                        existing.id
                    } else {
                        val newId = listeCulteDao.insertListe(
                            ListeCulteEntity(
                                nom = listDto.nom.trim(),
                                dateLabel = listDto.dateLabel.trim().ifBlank { "Culte" },
                                description = listDto.description.trim(),
                                createdAt = listDto.createdAt,
                            )
                        )
                        existingListsByKey[key] = ListeCulteEntity(
                            id = newId,
                            nom = listDto.nom.trim(),
                            dateLabel = listDto.dateLabel.trim().ifBlank { "Culte" },
                            description = listDto.description.trim(),
                            createdAt = listDto.createdAt,
                        )
                        newId
                    }
                    idRemap[listDto.id] = targetId
                    appliedLists++
                }

                // Vérifier quels contenuId existent réellement pour éviter toute violation de clé étrangère
                val allItemContenuIds = pkg.worshipListItems.map { it.contenuId }.distinct()
                val existingContenuIds = allItemContenuIds.chunked(500)
                    .flatMap { contenuDao.getByIds(it) }
                    .map { it.id }
                    .toSet()

                val itemsByTarget = pkg.worshipListItems
                    .filter { it.contenuId in existingContenuIds && idRemap.containsKey(it.listeId) }
                    .groupBy { idRemap.getValue(it.listeId) }

                for ((targetListId, incomingItems) in itemsByTarget) {
                    val alreadyPresent = existingItemsByList[targetListId].orEmpty()
                        .map { it.contenuId }
                        .toSet()
                    var nextOrdre = listeCulteDao.maxOrdre(targetListId)
                    val toInsert = incomingItems
                        .sortedBy { it.ordre }
                        .filter { effectiveMode == RestoreMode.REPLACE || it.contenuId !in alreadyPresent }
                        .map { dto ->
                            nextOrdre++
                            ListeCulteItemEntity(
                                listeId = targetListId,
                                contenuId = dto.contenuId,
                                ordre = if (effectiveMode == RestoreMode.REPLACE) dto.ordre else nextOrdre,
                                note = dto.note.trim(),
                            )
                        }
                    if (toInsert.isNotEmpty()) {
                        listeCulteDao.insertItems(toInsert)
                    }
                }
            }

            BackupRestoreResult.Success(
                mode = effectiveMode,
                isSingleDocument = pkg.isSingleDocument,
                appliedDocuments = allowedLivres.size,
                appliedEntries = allowedContenus.size,
                appliedOverrides = appliedOverrides,
                appliedFavorites = validFavoriteIds.size,
                appliedLists = appliedLists,
                safetyBackupCreated = safetyBackupCreated,
                safetyBackupName = safetyBackupName,
            )
        }

        result to updatedModifiedIds
    }

    private fun LivreEntity.toBackupDto() = BackupLivreDto(
        id = id,
        titre = titre,
        sousTitre = sousTitre,
        type = type,
        langue = langue,
        editeur = editeur,
        nombreTotalAttendu = nombreTotalAttendu,
        estActif = estActif,
        tags = tags,
        preambule = preambule,
        mentionFinale = mentionFinale,
        editionDate = editionDate,
    )

    private fun BackupLivreDto.toEntity(tagsOverride: String = tags) = LivreEntity(
        id = id,
        titre = titre,
        sousTitre = sousTitre,
        type = type,
        langue = langue,
        editeur = editeur,
        nombreTotalAttendu = nombreTotalAttendu,
        estActif = estActif,
        tags = tagsOverride,
        preambule = preambule,
        mentionFinale = mentionFinale,
        editionDate = editionDate,
    )

    private fun CategorieEntity.toBackupDto() = BackupCategorieDto(
        id = id,
        livreId = livreId,
        numeroRomain = numeroRomain,
        ordre = ordre,
        titre = titre,
    )

    private fun BackupCategorieDto.toEntity() = CategorieEntity(
        id = id,
        livreId = livreId,
        numeroRomain = numeroRomain,
        ordre = ordre,
        titre = titre,
    )

    private fun ContenuEntity.toBackupDto() = BackupContenuDto(
        id = id,
        livreId = livreId,
        categorieId = categorieId,
        numero = numero,
        titre = titre,
        auteur = auteur,
        pages = pages,
        texte = texte,
        tags = tags,
        estFavori = estFavori,
        estNoteIncomplete = estNoteIncomplete,
        texteNormalise = texteNormalise,
        kind = kind,
        label = label,
        hierarchie = hierarchie,
        chapitre = chapitre,
        section = section,
        noteOrigine = noteOrigine,
        annotationsJson = annotationsJson,
    )

    private fun BackupContenuDto.toEntity() = ContenuEntity(
        id = id,
        livreId = livreId,
        categorieId = categorieId,
        numero = numero,
        titre = titre,
        auteur = auteur,
        pages = pages,
        texte = texte,
        tags = tags,
        estFavori = estFavori,
        estNoteIncomplete = estNoteIncomplete,
        texteNormalise = texteNormalise,
        kind = kind,
        label = label,
        hierarchie = hierarchie,
        chapitre = chapitre,
        section = section,
        noteOrigine = noteOrigine,
        annotationsJson = annotationsJson,
    )

    private fun ListeCulteEntity.toBackupDto() = BackupListeCulteDto(
        id = id,
        nom = nom,
        dateLabel = dateLabel,
        description = description,
        createdAt = createdAt,
    )

    private fun ListeCulteItemEntity.toBackupDto() = BackupListeCulteItemDto(
        listeId = listeId,
        contenuId = contenuId,
        ordre = ordre,
        note = note,
    )

    private fun toRomanSimple(number: Int): String {
        val map = listOf(
            100 to "C", 90 to "XC", 50 to "L", 40 to "XL",
            10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I",
        )
        var n = number.coerceAtLeast(1)
        val sb = StringBuilder()
        for ((value, symbol) in map) {
            while (n >= value) {
                sb.append(symbol)
                n -= value
            }
        }
        return sb.toString()
    }
}

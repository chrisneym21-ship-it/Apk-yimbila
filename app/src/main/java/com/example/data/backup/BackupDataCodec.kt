package com.example.data.backup

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BackupDataCodec {

    private val fileTimestampFormat = SimpleDateFormat("yyyy-MM-dd_HHmmss", Locale.US)

    fun formatSnapshotFileName(
        timestampMs: Long = System.currentTimeMillis(),
        isPreRestore: Boolean = false
    ): String {
        val stamp = synchronized(fileTimestampFormat) {
            fileTimestampFormat.format(Date(timestampMs))
        }
        return if (isPreRestore) {
            "yimbila_pre_restore_$stamp.json"
        } else {
            "yimbila_backup_$stamp.json"
        }
    }

    fun buildDocumentExportFileName(type: String, title: String): String {
        val safeType = slugify(type).ifBlank { "ouvrage" }.take(24)
        val safeTitle = slugify(title).ifBlank { "sans_titre" }.take(48)
        return "${safeType}_${safeTitle}.json"
    }

    fun slugify(input: String): String {
        val normalized = Normalizer.normalize(input.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        val withoutAccents = normalized.replace("\\p{Mn}+".toRegex(), "")
        return withoutAccents
            .replace("[^a-z0-9]+".toRegex(), "_")
            .trim('_')
    }

    fun encodePackage(pkg: BackupPackage, pretty: Boolean = false): String {
        val root = JSONObject()
        root.put("format", pkg.format)
        root.put("schemaVersion", pkg.schemaVersion)
        root.put("appVersion", pkg.appVersion)
        root.put("exportedAt", pkg.exportedAt)
        root.put("source", pkg.source)

        val counts = pkg.counts
        root.put(
            "summary",
            JSONObject()
                .put("customDocumentsCount", counts.customDocumentsCount)
                .put("entriesCount", counts.entriesCount)
                .put("bundledOverridesCount", counts.bundledOverridesCount)
                .put("favoritesCount", counts.favoritesCount)
                .put("worshipListsCount", counts.worshipListsCount)
                .put("worshipListItemsCount", counts.worshipListItemsCount)
        )

        root.put("customLivres", encodeLivres(pkg.customLivres))
        root.put("customCategories", encodeCategories(pkg.customCategories))
        root.put("customContenus", encodeContenus(pkg.customContenus))

        if (!pkg.isSingleDocument) {
            root.put("bundledOverrides", encodeContenus(pkg.bundledOverrides))
            root.put("favoriteIds", JSONArray().apply { pkg.favoriteIds.forEach { put(it) } })
            root.put("worshipLists", encodeWorshipLists(pkg.worshipLists))
            root.put("worshipListItems", encodeWorshipListItems(pkg.worshipListItems))
            pkg.preferences?.let { root.put("preferences", encodePreferences(it)) }
        }

        return if (pretty) root.toString(2) else root.toString()
    }

    fun encodeIndex(index: BackupIndexInfo): String {
        val root = JSONObject()
            .put("format", index.format)
            .put("schemaVersion", index.schemaVersion)
            .put("updatedAt", index.updatedAt)
            .put("folderName", index.folderName)
            .put("activeBackupFile", index.activeBackupFile)
            .put("historyCount", index.historyCount)
            .put("exportedDocumentsCount", index.exportedDocumentsCount)
            .put(
                "counts",
                JSONObject()
                    .put("customDocumentsCount", index.counts.customDocumentsCount)
                    .put("entriesCount", index.counts.entriesCount)
                    .put("bundledOverridesCount", index.counts.bundledOverridesCount)
                    .put("favoritesCount", index.counts.favoritesCount)
                    .put("worshipListsCount", index.counts.worshipListsCount)
                    .put("worshipListItemsCount", index.counts.worshipListItemsCount)
            )
        return root.toString(2)
    }

    fun validateAndDecode(rawJson: String, declaredSizeBytes: Long? = null): BackupValidationResult {
        val actualBytes = rawJson.toByteArray(Charsets.UTF_8).size.toLong()
        if ((declaredSizeBytes != null && declaredSizeBytes > BACKUP_MAX_FILE_BYTES) ||
            actualBytes > BACKUP_MAX_FILE_BYTES
        ) {
            return BackupValidationResult.Invalid(
                "Le fichier dépasse la taille maximale autorisée (25 Mo)."
            )
        }
        if (rawJson.isBlank()) {
            return BackupValidationResult.Invalid(
                "Le fichier sélectionné est vide."
            )
        }

        val root = try {
            JSONObject(rawJson)
        } catch (_: JSONException) {
            return BackupValidationResult.Invalid(
                "Le fichier JSON est corrompu ou illisible."
            )
        }

        val format = root.optString("format", "").trim()
        if (format != BACKUP_FORMAT_FULL && format != BACKUP_FORMAT_DOCUMENT) {
            return BackupValidationResult.Invalid(
                "Format de fichier non reconnu. Sélectionnez une sauvegarde ou un ouvrage Yimbila."
            )
        }

        if (!root.has("schemaVersion")) {
            return BackupValidationResult.Invalid(
                "Version du schéma manquante dans le fichier."
            )
        }
        val schemaVersion = root.optInt("schemaVersion", -1)
        if (schemaVersion != BACKUP_SCHEMA_VERSION) {
            return BackupValidationResult.Invalid(
                "Version de sauvegarde incompatible (version $schemaVersion, attendue : $BACKUP_SCHEMA_VERSION)."
            )
        }

        return try {
            val customLivres = decodeLivres(root.optJSONArray("customLivres"))
            val customCategories = decodeCategories(root.optJSONArray("customCategories"))
            val customContenus = decodeContenus(root.optJSONArray("customContenus"))

            if (format == BACKUP_FORMAT_DOCUMENT && customLivres.isEmpty()) {
                return BackupValidationResult.Invalid(
                    "Ce fichier d'ouvrage ne contient aucun document valide."
                )
            }

            val bundledOverrides = if (format == BACKUP_FORMAT_FULL) {
                decodeContenus(root.optJSONArray("bundledOverrides"))
            } else {
                emptyList()
            }

            val favoriteIds = if (format == BACKUP_FORMAT_FULL) {
                decodeStringList(root.optJSONArray("favoriteIds"))
            } else {
                emptyList()
            }

            val worshipLists = if (format == BACKUP_FORMAT_FULL) {
                decodeWorshipLists(root.optJSONArray("worshipLists"))
            } else {
                emptyList()
            }

            val worshipListItems = if (format == BACKUP_FORMAT_FULL) {
                decodeWorshipListItems(root.optJSONArray("worshipListItems"))
            } else {
                emptyList()
            }

            val preferences = if (format == BACKUP_FORMAT_FULL && root.has("preferences") && !root.isNull("preferences")) {
                decodePreferences(root.getJSONObject("preferences"))
            } else {
                null
            }

            BackupValidationResult.Valid(
                BackupPackage(
                    format = format,
                    schemaVersion = schemaVersion,
                    appVersion = root.optString("appVersion", "1.0"),
                    exportedAt = root.optLong("exportedAt", 0L),
                    source = root.optString("source", "import"),
                    customLivres = customLivres,
                    customCategories = customCategories,
                    customContenus = customContenus,
                    bundledOverrides = bundledOverrides,
                    favoriteIds = favoriteIds,
                    worshipLists = worshipLists,
                    worshipListItems = worshipListItems,
                    preferences = preferences
                )
            )
        } catch (e: IllegalArgumentException) {
            BackupValidationResult.Invalid(e.message ?: "Structure de sauvegarde invalide.")
        } catch (_: JSONException) {
            BackupValidationResult.Invalid("Certains champs de la sauvegarde sont mal formés.")
        }
    }

    fun selectSnapshotsToDelete(
        snapshots: List<BackupSnapshotInfo>,
        maxRegular: Int = BACKUP_MAX_HISTORY_SNAPSHOTS,
        maxPreRestore: Int = BACKUP_MAX_PRE_RESTORE_SNAPSHOTS
    ): List<BackupSnapshotInfo> {
        val regularToDelete = snapshots
            .filter { !it.isActive && !it.isPreRestore && it.fileName.startsWith("yimbila_backup_") }
            .sortedWith(compareByDescending<BackupSnapshotInfo> { it.lastModifiedMs }.thenByDescending { it.fileName })
            .drop(maxRegular.coerceAtLeast(0))

        val preRestoreToDelete = snapshots
            .filter { !it.isActive && it.isPreRestore && it.fileName.startsWith("yimbila_pre_restore_") }
            .sortedWith(compareByDescending<BackupSnapshotInfo> { it.lastModifiedMs }.thenByDescending { it.fileName })
            .drop(maxPreRestore.coerceAtLeast(0))

        return regularToDelete + preRestoreToDelete
    }

    fun encodeLogEntries(entries: List<BackupLogEntry>): String {
        val array = JSONArray()
        entries.take(BACKUP_MAX_LOG_ENTRIES).forEach { entry ->
            array.put(
                JSONObject()
                    .put("t", entry.timestampMs)
                    .put("a", entry.action)
                    .put("ok", entry.success)
                    .put("d", entry.detail)
            )
        }
        return array.toString()
    }

    fun decodeLogEntries(raw: String?): List<BackupLogEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        BackupLogEntry(
                            timestampMs = obj.optLong("t", 0L),
                            action = obj.optString("a", ""),
                            success = obj.optBoolean("ok", true),
                            detail = obj.optString("d", "")
                        )
                    )
                }
            }
        } catch (_: JSONException) {
            emptyList()
        }
    }

    private fun encodeLivres(items: List<BackupLivreDto>): JSONArray = JSONArray().apply {
        items.forEach { livre ->
            put(
                JSONObject()
                    .put("id", livre.id)
                    .put("titre", livre.titre)
                    .put("sousTitre", livre.sousTitre)
                    .put("type", livre.type)
                    .put("langue", livre.langue)
                    .put("editeur", livre.editeur)
                    .put("nombreTotalAttendu", livre.nombreTotalAttendu)
                    .put("estActif", livre.estActif)
                    .put("tags", livre.tags)
                    .put("preambule", livre.preambule)
                    .put("mentionFinale", livre.mentionFinale)
                    .put("editionDate", livre.editionDate)
            )
        }
    }

    private fun decodeLivres(array: JSONArray?): List<BackupLivreDto> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.optString("id", "").trim()
                val titre = obj.optString("titre", "").trim()
                if (id.isBlank() || titre.isBlank()) {
                    throw IllegalArgumentException("Un ouvrage de la sauvegarde manque d'identifiant ou de titre.")
                }
                add(
                    BackupLivreDto(
                        id = id,
                        titre = titre,
                        sousTitre = obj.optString("sousTitre", ""),
                        type = obj.optString("type", "recueil"),
                        langue = obj.optString("langue", "fr"),
                        editeur = obj.optString("editeur", ""),
                        nombreTotalAttendu = obj.optInt("nombreTotalAttendu", 0),
                        estActif = obj.optBoolean("estActif", true),
                        tags = obj.optString("tags", "custom"),
                        preambule = obj.optString("preambule", ""),
                        mentionFinale = obj.optString("mentionFinale", ""),
                        editionDate = obj.optString("editionDate", "")
                    )
                )
            }
        }
    }

    private fun encodeCategories(items: List<BackupCategorieDto>): JSONArray = JSONArray().apply {
        items.forEach { cat ->
            put(
                JSONObject()
                    .put("id", cat.id)
                    .put("livreId", cat.livreId)
                    .put("numeroRomain", cat.numeroRomain)
                    .put("ordre", cat.ordre)
                    .put("titre", cat.titre)
            )
        }
    }

    private fun decodeCategories(array: JSONArray?): List<BackupCategorieDto> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.optString("id", "").trim()
                val livreId = obj.optString("livreId", "").trim()
                if (id.isBlank() || livreId.isBlank()) {
                    throw IllegalArgumentException("Une catégorie de la sauvegarde est incomplète.")
                }
                add(
                    BackupCategorieDto(
                        id = id,
                        livreId = livreId,
                        numeroRomain = obj.optString("numeroRomain", ""),
                        ordre = obj.optInt("ordre", 0),
                        titre = obj.optString("titre", "")
                    )
                )
            }
        }
    }

    private fun encodeContenus(items: List<BackupContenuDto>): JSONArray = JSONArray().apply {
        items.forEach { c ->
            put(
                JSONObject()
                    .put("id", c.id)
                    .put("livreId", c.livreId)
                    .put("categorieId", c.categorieId)
                    .put("numero", c.numero)
                    .put("titre", c.titre)
                    .put("auteur", c.auteur ?: JSONObject.NULL)
                    .put("pages", c.pages)
                    .put("texte", c.texte)
                    .put("tags", c.tags)
                    .put("estFavori", c.estFavori)
                    .put("estNoteIncomplete", c.estNoteIncomplete)
                    .put("texteNormalise", c.texteNormalise)
                    .put("kind", c.kind)
                    .put("label", c.label)
                    .put("hierarchie", c.hierarchie)
                    .put("chapitre", c.chapitre)
                    .put("section", c.section)
                    .put("noteOrigine", c.noteOrigine ?: JSONObject.NULL)
                    .put("annotationsJson", c.annotationsJson ?: JSONObject.NULL)
            )
        }
    }

    private fun decodeContenus(array: JSONArray?): List<BackupContenuDto> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.optString("id", "").trim()
                val livreId = obj.optString("livreId", "").trim()
                val categorieId = obj.optString("categorieId", "").trim()
                if (id.isBlank() || livreId.isBlank() || categorieId.isBlank()) {
                    throw IllegalArgumentException("Un texte de la sauvegarde manque d'identifiants obligatoires.")
                }
                add(
                    BackupContenuDto(
                        id = id,
                        livreId = livreId,
                        categorieId = categorieId,
                        numero = obj.optInt("numero", 0),
                        titre = obj.optString("titre", ""),
                        auteur = obj.optNullableString("auteur"),
                        pages = obj.optString("pages", ""),
                        texte = obj.optString("texte", ""),
                        tags = obj.optString("tags", ""),
                        estFavori = obj.optBoolean("estFavori", false),
                        estNoteIncomplete = obj.optBoolean("estNoteIncomplete", false),
                        texteNormalise = obj.optString("texteNormalise", ""),
                        kind = obj.optString("kind", "cantique"),
                        label = obj.optString("label", ""),
                        hierarchie = obj.optString("hierarchie", ""),
                        chapitre = obj.optString("chapitre", ""),
                        section = obj.optString("section", ""),
                        noteOrigine = obj.optNullableString("noteOrigine"),
                        annotationsJson = obj.optNullableString("annotationsJson")
                    )
                )
            }
        }
    }

    private fun encodeWorshipLists(items: List<BackupListeCulteDto>): JSONArray = JSONArray().apply {
        items.forEach { list ->
            put(
                JSONObject()
                    .put("id", list.id)
                    .put("nom", list.nom)
                    .put("dateLabel", list.dateLabel)
                    .put("description", list.description)
                    .put("createdAt", list.createdAt)
            )
        }
    }

    private fun decodeWorshipLists(array: JSONArray?): List<BackupListeCulteDto> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val nom = obj.optString("nom", "").trim()
                if (nom.isBlank()) {
                    throw IllegalArgumentException("Une liste de culte de la sauvegarde n'a pas de nom.")
                }
                add(
                    BackupListeCulteDto(
                        id = obj.optLong("id", 0L),
                        nom = nom,
                        dateLabel = obj.optString("dateLabel", ""),
                        description = obj.optString("description", ""),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }
    }

    private fun encodeWorshipListItems(items: List<BackupListeCulteItemDto>): JSONArray = JSONArray().apply {
        items.forEach { item ->
            put(
                JSONObject()
                    .put("listeId", item.listeId)
                    .put("contenuId", item.contenuId)
                    .put("ordre", item.ordre)
                    .put("note", item.note)
            )
        }
    }

    private fun decodeWorshipListItems(array: JSONArray?): List<BackupListeCulteItemDto> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val contenuId = obj.optString("contenuId", "").trim()
                if (contenuId.isBlank()) continue
                add(
                    BackupListeCulteItemDto(
                        listeId = obj.optLong("listeId", 0L),
                        contenuId = contenuId,
                        ordre = obj.optInt("ordre", 0),
                        note = obj.optString("note", "")
                    )
                )
            }
        }
    }

    private fun encodePreferences(prefs: BackupPreferencesDto): JSONObject = JSONObject()
        .put("themeMode", prefs.themeMode)
        .put("readingFont", prefs.readingFont)
        .put("tabThemesEncoded", prefs.tabThemesEncoded)
        .put("fontSizeSp", prefs.fontSizeSp.toDouble())
        .put("keepScreenOn", prefs.keepScreenOn)
        .put("activeLivreId", prefs.activeLivreId)
        .put("recentContenuIds", JSONArray().apply { prefs.recentContenuIds.forEach { put(it) } })
        .put(
            "lastReadByLivre",
            JSONObject().apply {
                prefs.lastReadByLivre.forEach { (k, v) -> put(k, v) }
            }
        )

    private fun decodePreferences(obj: JSONObject): BackupPreferencesDto {
        val lastReadMap = mutableMapOf<String, String>()
        obj.optJSONObject("lastReadByLivre")?.let { mapObj ->
            val keys = mapObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = mapObj.optString(k, "")
                if (k.isNotBlank() && v.isNotBlank()) {
                    lastReadMap[k] = v
                }
            }
        }
        return BackupPreferencesDto(
            themeMode = obj.optString("themeMode", "SYSTEM"),
            readingFont = obj.optString("readingFont", "LORA"),
            tabThemesEncoded = obj.optString("tabThemesEncoded", ""),
            fontSizeSp = obj.optDouble("fontSizeSp", 19.0).toFloat(),
            keepScreenOn = obj.optBoolean("keepScreenOn", true),
            activeLivreId = obj.optString("activeLivreId", "yimbila_eec"),
            recentContenuIds = decodeStringList(obj.optJSONArray("recentContenuIds")),
            lastReadByLivre = lastReadMap
        )
    }

    private fun decodeStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val v = array.optString(i, "").trim()
                if (v.isNotBlank()) add(v)
            }
        }
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key)
    }
}

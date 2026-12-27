package com.example.domain

import org.json.JSONArray
import org.json.JSONObject

data class HymnStrophe(
    val numero: Int,
    val texte: String,
)

data class HymnLayoutTrace(
    val pageDebut: Int?,
    val pageFin: Int?,
    val colonneDepart: String,
    val continuiteDetectee: Boolean,
    val needsReview: Boolean,
)

data class HymnInterleavedVerse(
    val apresStrophe: Int,
    val texte: String,
    val reference: String,
)

data class HymnAnnotations(
    val sourceId: String,
    val numeroOuTitre: String,
    val notesGauche: String?,
    val referencesDroite: String?,
    val refrain: String? = null,
    val referencesBibliques: List<String>,
    val strophes: List<HymnStrophe>,
    val layoutTrace: HymnLayoutTrace?,
    val renvoisMelodies: List<String> = emptyList(),
    val reunionJeunesse: Boolean = false,
    val sousTitreLiturgique: String? = null,
    val notesMusicalesAlt: String? = null,
    val ligneChantSolfa: String? = null,
    val amenFinal: String? = null,
    val positionRefrain: String? = null,
    val versetsIntercales: List<HymnInterleavedVerse> = emptyList(),
    val noteVerification: String? = null,
) {
    val hasDisplayBadges: Boolean
        get() = !notesGauche.isNullOrBlank() ||
            !referencesDroite.isNullOrBlank() ||
            layoutTrace != null ||
            reunionJeunesse ||
            !notesMusicalesAlt.isNullOrBlank() ||
            renvoisMelodies.isNotEmpty() ||
            !noteVerification.isNullOrBlank()
}

object HymnAnnotationsCodec {
    private val refrainPrefixRegex = Regex(
        "^(?:ref\\.?|ref\\s*:|refain\\s*:|refrai\\s*:|r\\.|ret\\.|mef\\.|8ef\\.|refrain\\b|choeur\\b|chœur\\b)\\s*",
        RegexOption.IGNORE_CASE,
    )

    fun parse(json: String?): HymnAnnotations? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(json)
            val sourceId = optStringOrNull(obj, "id").orEmpty()
            val numeroOuTitre = optStringOrNull(obj, "numero_ou_titre").orEmpty()
            val notesGauche = optStringOrNull(obj, "notes_gauche")
            val referencesDroite = optStringOrNull(obj, "references_droite")
            val refrain = optStringOrNull(obj, "refrain")

            val refsBib = buildList {
                val arr = obj.optJSONArray("references_bibliques")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val value = arr.optString(i, "").trim()
                        if (value.isNotEmpty() && !value.equals("null", ignoreCase = true)) {
                            add(value)
                        }
                    }
                }
            }

            val strophes = buildList {
                val arr = obj.optJSONArray("strophes")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val s = arr.optJSONObject(i) ?: continue
                        val num = if (s.has("numero") && !s.isNull("numero")) s.optInt("numero", i + 1) else i + 1
                        val text = optStringOrNull(s, "texte").orEmpty()
                        if (text.isNotBlank()) {
                            add(HymnStrophe(numero = num, texte = text))
                        }
                    }
                }
            }

            val layoutTrace = obj.optJSONObject("layout_trace")?.let { lt ->
                val pageDebut = if (lt.has("page_debut") && !lt.isNull("page_debut")) lt.optInt("page_debut") else null
                val pageFin = if (lt.has("page_fin") && !lt.isNull("page_fin")) lt.optInt("page_fin") else null
                val colonne = optStringOrNull(lt, "colonne_depart").orEmpty()
                val continuite = lt.optBoolean("continuite_detectee", false)
                val needsReview = lt.optBoolean("needs_review", false)
                HymnLayoutTrace(
                    pageDebut = pageDebut,
                    pageFin = pageFin,
                    colonneDepart = colonne,
                    continuiteDetectee = continuite,
                    needsReview = needsReview,
                )
            }

            val renvoisMelodies = parseStringOrArray(obj, "renvois_melodies")
            val reunionJeunesse = obj.optBoolean("reunion_jeunesse", false)
            val sousTitreLiturgique = optStringOrNull(obj, "sous_titre_liturgique")
            val notesMusicalesAlt = optStringOrNull(obj, "notes_musicales_alt")
            val ligneChantSolfa = optStringOrNull(obj, "ligne_chant_solfa")
            val amenFinal = optStringOrNull(obj, "amen_final")
            val positionRefrain = optStringOrNull(obj, "position_refrain")
            val versetsIntercales = buildList {
                val arr = obj.optJSONArray("versets_intercales")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val apresStrophe = item.optInt("apres_strophe", 0)
                        val texte = optStringOrNull(item, "texte").orEmpty()
                        val reference = optStringOrNull(item, "reference").orEmpty()
                        if (apresStrophe > 0 && (texte.isNotBlank() || reference.isNotBlank())) {
                            add(
                                HymnInterleavedVerse(
                                    apresStrophe = apresStrophe,
                                    texte = texte,
                                    reference = reference,
                                ),
                            )
                        }
                    }
                }
            }
            val noteVerification = optStringOrNull(obj, "note_verification")

            HymnAnnotations(
                sourceId = sourceId,
                numeroOuTitre = numeroOuTitre,
                notesGauche = notesGauche,
                referencesDroite = referencesDroite,
                refrain = refrain,
                referencesBibliques = refsBib,
                strophes = strophes,
                layoutTrace = layoutTrace,
                renvoisMelodies = renvoisMelodies,
                reunionJeunesse = reunionJeunesse,
                sousTitreLiturgique = sousTitreLiturgique,
                notesMusicalesAlt = notesMusicalesAlt,
                ligneChantSolfa = ligneChantSolfa,
                amenFinal = amenFinal,
                positionRefrain = positionRefrain,
                versetsIntercales = versetsIntercales,
                noteVerification = noteVerification,
            )
        }.getOrNull()
    }

    fun buildSerializedJson(sourceObj: JSONObject): String? {
        val hasStructuredFields = sourceObj.has("numero_ou_titre") ||
            sourceObj.has("notes_gauche") ||
            sourceObj.has("references_droite") ||
            sourceObj.has("refrain") ||
            sourceObj.has("references_bibliques") ||
            sourceObj.has("strophes") ||
            sourceObj.has("layout_trace") ||
            sourceObj.has("renvois_melodies") ||
            sourceObj.has("reunion_jeunesse") ||
            sourceObj.has("sous_titre_liturgique") ||
            sourceObj.has("notes_musicales_alt") ||
            sourceObj.has("ligne_chant_solfa") ||
            sourceObj.has("amen_final") ||
            sourceObj.has("position_refrain") ||
            sourceObj.has("versets_intercales") ||
            sourceObj.has("note_verification")
        if (!hasStructuredFields) return null

        val out = JSONObject()
        out.put("id", optStringOrNull(sourceObj, "id").orEmpty())
        out.put("numero_ou_titre", optStringOrNull(sourceObj, "numero_ou_titre").orEmpty())
        optStringOrNull(sourceObj, "notes_gauche")?.let { out.put("notes_gauche", it) }
        optStringOrNull(sourceObj, "references_droite")?.let { out.put("references_droite", it) }
        optStringOrNull(sourceObj, "refrain")?.let { out.put("refrain", it) }
        val renvoisList = parseStringOrArray(sourceObj, "renvois_melodies")
        if (renvoisList.isNotEmpty()) {
            val renvoisArr = JSONArray()
            renvoisList.forEach { renvoisArr.put(it) }
            out.put("renvois_melodies", renvoisArr)
        }
        if (sourceObj.optBoolean("reunion_jeunesse", false)) {
            out.put("reunion_jeunesse", true)
        }
        optStringOrNull(sourceObj, "sous_titre_liturgique")?.let { out.put("sous_titre_liturgique", it) }
        optStringOrNull(sourceObj, "notes_musicales_alt")?.let { out.put("notes_musicales_alt", it) }
        optStringOrNull(sourceObj, "ligne_chant_solfa")?.let { out.put("ligne_chant_solfa", it) }
        optStringOrNull(sourceObj, "amen_final")?.let { out.put("amen_final", it) }
        optStringOrNull(sourceObj, "position_refrain")?.let { out.put("position_refrain", it) }
        val versetsArr = sourceObj.optJSONArray("versets_intercales")
        if (versetsArr != null && versetsArr.length() > 0) {
            val cleanVersets = JSONArray()
            for (i in 0 until versetsArr.length()) {
                val item = versetsArr.optJSONObject(i) ?: continue
                val apres = item.optInt("apres_strophe", 0)
                val texte = optStringOrNull(item, "texte").orEmpty()
                val reference = optStringOrNull(item, "reference").orEmpty()
                if (apres > 0 && (texte.isNotBlank() || reference.isNotBlank())) {
                    cleanVersets.put(
                        JSONObject().apply {
                            put("apres_strophe", apres)
                            put("texte", texte)
                            put("reference", reference)
                        },
                    )
                }
            }
            if (cleanVersets.length() > 0) {
                out.put("versets_intercales", cleanVersets)
            }
        }
        optStringOrNull(sourceObj, "note_verification")?.let { out.put("note_verification", it) }

        val refsArr = JSONArray()
        val srcRefs = sourceObj.optJSONArray("references_bibliques")
        if (srcRefs != null) {
            for (i in 0 until srcRefs.length()) {
                val value = srcRefs.optString(i, "").trim()
                if (value.isNotEmpty() && !value.equals("null", ignoreCase = true)) {
                    refsArr.put(value)
                }
            }
        }
        out.put("references_bibliques", refsArr)

        val strophesArr = JSONArray()
        val srcStrophes = sourceObj.optJSONArray("strophes")
        if (srcStrophes != null) {
            for (i in 0 until srcStrophes.length()) {
                val s = srcStrophes.optJSONObject(i) ?: continue
                val text = optStringOrNull(s, "texte").orEmpty()
                if (text.isBlank()) continue
                val sOut = JSONObject()
                val num = if (s.has("numero") && !s.isNull("numero")) s.optInt("numero", i + 1) else i + 1
                sOut.put("numero", num)
                sOut.put("texte", text)
                strophesArr.put(sOut)
            }
        }
        out.put("strophes", strophesArr)

        sourceObj.optJSONObject("layout_trace")?.let { lt ->
            val ltOut = JSONObject()
            if (lt.has("page_debut") && !lt.isNull("page_debut")) ltOut.put("page_debut", lt.optInt("page_debut"))
            if (lt.has("page_fin") && !lt.isNull("page_fin")) ltOut.put("page_fin", lt.optInt("page_fin"))
            optStringOrNull(lt, "colonne_depart")?.let { ltOut.put("colonne_depart", it) }
            ltOut.put("continuite_detectee", lt.optBoolean("continuite_detectee", false))
            ltOut.put("needs_review", lt.optBoolean("needs_review", false))
            out.put("layout_trace", ltOut)
        }

        return out.toString()
    }

    fun isRefrainStrophe(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        val firstLine = trimmed.lineSequence().first().trim()
        if (refrainPrefixRegex.containsMatchIn(firstLine)) return true
        return trimmed.startsWith(":") && trimmed.endsWith(":")
    }

    fun stripLeadingStropheNumber(numero: Int, text: String): String {
        val pattern = Regex("^$numero\\s*[-–.)]\\s*")
        return text.trimStart().replaceFirst(pattern, "")
    }

    fun formatColumnLabel(col: String): String = when (col.trim().lowercase()) {
        "centre", "center" -> "Centre"
        "gauche", "left" -> "Gauche"
        "droite", "right" -> "Droite"
        else -> col.trim().replaceFirstChar { it.uppercase() }
    }

    private fun parseStringOrArray(obj: JSONObject, key: String): List<String> {
        if (!obj.has(key) || obj.isNull(key)) return emptyList()
        val arr = obj.optJSONArray(key)
        if (arr != null) {
            return buildList {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i, "").trim()
                    if (value.isNotEmpty() && !value.equals("null", ignoreCase = true)) {
                        add(value)
                    }
                }
            }
        }
        val single = optStringOrNull(obj, key)
        return if (single != null) listOf(single) else emptyList()
    }

    private fun optStringOrNull(obj: JSONObject, key: String): String? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val value = obj.optString(key, "").trim()
        return value.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }
}

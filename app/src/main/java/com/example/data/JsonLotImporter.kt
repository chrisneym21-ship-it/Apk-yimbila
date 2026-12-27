package com.example.data

import com.example.data.local.CategorieEntity
import com.example.data.local.ContenuEntity
import com.example.data.local.LivreEntity
import com.example.domain.HymnAnnotationsCodec
import com.example.domain.TextNormalizer
import org.json.JSONArray
import org.json.JSONObject

data class ParsedJsonLot(
    val livre: LivreEntity,
    val categories: List<CategorieEntity>,
    val contenus: List<ContenuEntity>,
)

object JsonLotImporter {
    private val defaultYimbilaSections = listOf(
        Triple("I", 1, "Nzitusu a Nzambi Se ye Mwana ye Mpeve yanlongo, nkembo ye matondo"),
        Triple("II", 2, "Mbutukulu a Yesu"),
        Triple("III", 3, "Nzungu, mfwilu ye mfulukulu"),
        Triple("IV", 4, "Nsamununu ye lubokolo lua bankwa masumu"),
        Triple("V", 5, "Ndamunu a Yesu ye Ndwanunu"),
        Triple("VI", 6, "Kukiyekula"),
        Triple("VII", 7, "Minu ye vuvu"),
        Triple("VIII", 8, "Ngunda za ku zulu"),
        Triple("IX", 9, "Mvutukulu a Yesu"),
        Triple("X", 10, "Lusambulu"),
    )

    const val NMK_EDITION_DATE = "n° 1–947 • 15 sections • Éd. structurée v3"
    const val CDC_EDITION_DATE = "n° 1–138 • Éd. annotée"

    private val romanRegex = Regex("^([IVXLC]+)\\.\\s*(.+)$")
    private val titreHeaderRegex = Regex("^TITRE\\s*([IVXLC]+)\\s*[:\\-\\.]?\\s*(.+)$", RegexOption.IGNORE_CASE)
    private val leadingNumberPrefixRegex = Regex("^\\d+\\s*[-–.]\\s*")
    private val firstDigitsRegex = Regex("\\d+")

    fun parseLotJson(
        jsonString: String,
        forcedLivreId: String? = null,
        forcedLivreTitre: String? = null,
    ): ParsedJsonLot {
        val root = JSONObject(jsonString)
        return when {
            root.has("fondement_doctrinal") && root.has("parties") -> parseTextesFondamentauxEecJson(root)
            root.has("statuts") && root.has("reglement_interieur") && root.has("reglement_financier") ->
                parseTextesFondamentauxEucJson(root)
            root.has("document") && root.has("articles") -> parseReglementJson(root)
            else -> parseCantiquesOrItemsJson(root, forcedLivreId, forcedLivreTitre)
        }
    }

    private fun parseTextesFondamentauxEecJson(root: JSONObject): ParsedJsonLot {
        val doc = root.getJSONObject("document")
        val livreId = "eec-textes-fondamentaux-2011"
        val titre = optStringSafe(doc, "titre")
            .ifBlank { "Les Textes Fondamentaux de l'Église Évangélique du Congo" }
        val organisation = optStringSafe(doc, "organisation")
            .ifBlank { "Église Évangélique du Congo (E.E.C.)" }
        val edition = optStringSafe(doc, "edition")
            .ifBlank { "Synode Extraordinaire du 20 au 23 janvier 2011" }
        val adresse = optStringSafe(doc, "adresse")
        val avantPropos = optStringSafe(doc, "avant_propos")
        val noteQualite = optStringSafe(doc, "note_qualite_extraction")
        val tags = "EEC, Statuts, Doctrine, Éthique, Discipline, Finances, Personnel, Règlement"

        val categories = mutableListOf<CategorieEntity>()
        val contenus = mutableListOf<ContenuEntity>()
        val seenIds = mutableSetOf<String>()

        // Part I: Fondement Doctrinal
        val fondement = root.getJSONObject("fondement_doctrinal")
        val docPartId = optStringSafe(fondement, "id").ifBlank { "I" }
        val docPartTitre = optStringSafe(fondement, "titre").ifBlank { "FONDEMENT DOCTRINAL" }
        val docCatId = "${livreId}_part_1"
        categories.add(
            CategorieEntity(
                id = docCatId,
                livreId = livreId,
                numeroRomain = docPartId,
                ordre = 1,
                titre = docPartTitre,
            )
        )
        val sectionsArr = fondement.optJSONArray("sections") ?: JSONArray()
        for (i in 0 until sectionsArr.length()) {
            val sec = sectionsArr.getJSONObject(i)
            val secRoman = optStringSafe(sec, "numero").ifBlank { (i + 1).toString() }
            val secTitre = optStringSafe(sec, "titre").ifBlank { "Section $secRoman" }
            val pages = formatPageRange(sec.optInt("page_debut", 0), sec.optInt("page_fin", 0))
            val texte = optStringSafe(sec, "contenu")
            val label = "Section $secRoman (Doctrine)"
            val displayTitle = cleanHeadingPrefix(secTitre)
            val hierarchie = "$docPartTitre > $secRoman. $secTitre"
            val id = uniqueId("eec-tf-doc-${i + 1}", seenIds, i)
            val normalise = TextNormalizer.normalize(
                "${i + 1} $secRoman $label $docPartTitre $secTitre $tags $texte"
            )
            contenus.add(
                ContenuEntity(
                    id = id,
                    livreId = livreId,
                    categorieId = docCatId,
                    numero = i + 1,
                    titre = displayTitle,
                    auteur = null,
                    pages = pages,
                    texte = texte,
                    tags = tags,
                    estFavori = false,
                    estNoteIncomplete = false,
                    texteNormalise = normalise,
                    kind = "article",
                    label = label,
                    hierarchie = hierarchie,
                    chapitre = "",
                    section = "",
                    noteOrigine = null,
                )
            )
        }

        // Parts II..VI: Statuts, RI, Éthique & Discipline, Règlement Financier, Statut du Personnel
        var statutsPreambule = ""
        val partiesArr = root.optJSONArray("parties") ?: JSONArray()
        for (pIdx in 0 until partiesArr.length()) {
            val party = partiesArr.getJSONObject(pIdx)
            val partyId = optStringSafe(party, "id").ifBlank { (pIdx + 2).toString() }
            val partyOrdre = romanToInt(partyId).takeIf { it > 0 } ?: (pIdx + 2)
            val partyTitre = optStringSafe(party, "titre").ifBlank { "Partie $partyId" }
            val partyShort = shortEecPartyName(partyId)
            val catId = "${livreId}_part_$partyOrdre"
            categories.add(
                CategorieEntity(
                    id = catId,
                    livreId = livreId,
                    numeroRomain = partyId,
                    ordre = partyOrdre,
                    titre = partyTitre,
                )
            )

            val pPreambule = optStringSafe(party, "preambule")
            if (pPreambule.isNotBlank() && statutsPreambule.isBlank()) {
                statutsPreambule = pPreambule
            }

            val articlesArr = party.optJSONArray("articles") ?: JSONArray()
            for (aIdx in 0 until articlesArr.length()) {
                val art = articlesArr.getJSONObject(aIdx)
                val numero = art.optInt("numero", aIdx + 1)
                val ref = optStringSafe(art, "reference").ifBlank { "Article $numero" }
                val label = "$ref ($partyShort)"
                val rawTitre = optStringSafe(art, "titre")
                val sousSection = optStringSafe(art, "sous_section")
                val pages = formatPageRange(art.optInt("page_debut", 0), art.optInt("page_fin", 0))
                val texte = optStringSafe(art, "texte")
                val hierarchie = listOf(
                    "Partie $partyId : $partyTitre",
                    rawTitre,
                    sousSection,
                ).filter { it.isNotBlank() }.joinToString(" > ")

                val displayTitle = when {
                    sousSection.isNotBlank() -> cleanHeadingPrefix(sousSection)
                    rawTitre.isNotBlank() -> cleanHeadingPrefix(rawTitre)
                    else -> ref
                }

                val noteOrigine = if (partyId.equals("V", ignoreCase = true) && numero == 45) {
                    "Document source (Synode 2011, p. 110) : l'article 45 du Règlement Financier contient un passage corrompu/tronqué dans le PDF d'origine. Le texte exact a été conservé."
                } else {
                    null
                }

                val id = uniqueId("eec-tf-${partyId.lowercase()}-art-$numero", seenIds, aIdx)
                val normalise = TextNormalizer.normalize(
                    "$numero $ref $partyId $partyTitre $partyShort $rawTitre $sousSection $tags $texte"
                )
                contenus.add(
                    ContenuEntity(
                        id = id,
                        livreId = livreId,
                        categorieId = catId,
                        numero = numero,
                        titre = displayTitle,
                        auteur = null,
                        pages = pages,
                        texte = texte,
                        tags = tags,
                        estFavori = false,
                        estNoteIncomplete = false,
                        texteNormalise = normalise,
                        kind = "article",
                        label = label,
                        hierarchie = hierarchie,
                        chapitre = rawTitre,
                        section = sousSection,
                        noteOrigine = noteOrigine,
                    )
                )
            }
        }

        val fullPreambule = listOfNotNull(
            avantPropos.takeIf { it.isNotBlank() }?.let { "AVANT-PROPOS\n\n$it" },
            statutsPreambule.takeIf { it.isNotBlank() }?.let { "PRÉAMBULE DES STATUTS\n\n$it" },
        ).joinToString("\n\n—\n\n")

        val livre = LivreEntity(
            id = livreId,
            titre = titre,
            sousTitre = organisation,
            type = "reglement",
            langue = "Français",
            editeur = if (adresse.isNotBlank()) "$edition • $adresse" else edition,
            nombreTotalAttendu = contenus.size,
            estActif = true,
            tags = tags,
            preambule = fullPreambule,
            mentionFinale = noteQualite,
            editionDate = "Synode Janvier 2011",
        )

        return ParsedJsonLot(
            livre = livre,
            categories = categories.sortedBy { it.ordre },
            contenus = contenus,
        )
    }

    private fun parseTextesFondamentauxEucJson(root: JSONObject): ParsedJsonLot {
        val doc = root.getJSONObject("document")
        val livreId = "eec-euc-textes-fondamentaux-2015"
        val titre = optStringSafe(doc, "titre").ifBlank { "Textes Fondamentaux des EUC" }
        val organisation = optStringSafe(doc, "organisation")
            .ifBlank { "Association des Éclaireurs Unionistes du Congo (EUC)" }
        val edition = optStringSafe(doc, "date_edition").ifBlank { "Août 2015" }
        val recepisse = optStringSafe(doc, "recepisse")
        val siege = optStringSafe(doc, "siege_social")
        val adoption = optStringSafe(doc, "adoption")
        val totalAttendu = doc.optInt("nombre_total_articles", 252)
        val editionDisplay = "Madzia • $edition"
        val tags = "EEC, JEEC, EUC, Éclaireurs, Scoutisme, Jeunesse, Statuts, Finances, Règlement"

        val partsSpec = listOf(
            EucPartSpec("statuts", "I", 1, "STATUTS", "Statuts"),
            EucPartSpec("reglement_interieur", "II", 2, "RÈGLEMENT INTÉRIEUR", "RI"),
            EucPartSpec("reglement_financier", "III", 3, "RÈGLEMENT FINANCIER", "Finances"),
        )

        val preambleBlocks = mutableListOf<String>()
        val categories = mutableListOf<CategorieEntity>()
        val contenus = mutableListOf<ContenuEntity>()

        for (spec in partsSpec) {
            val partObj = root.optJSONObject(spec.jsonKey) ?: continue
            val catId = "${livreId}_part_${spec.ordre}"
            categories.add(
                CategorieEntity(
                    id = catId,
                    livreId = livreId,
                    numeroRomain = spec.roman,
                    ordre = spec.ordre,
                    titre = spec.titre,
                )
            )
            val partPreambule = optStringSafe(partObj, "preambule")
            if (partPreambule.isNotBlank()) {
                preambleBlocks.add("PRÉAMBULE — ${spec.titre}\n\n$partPreambule")
            }

            val articlesArr = partObj.optJSONArray("articles") ?: JSONArray()
            for (i in 0 until articlesArr.length()) {
                val obj = articlesArr.getJSONObject(i)
                val numStr = optStringSafe(obj, "numero").ifBlank { (i + 1).toString() }
                val numInt = firstDigitsRegex.find(numStr)?.value?.toIntOrNull() ?: (i + 1)
                val rawTitreSec = optStringSafe(obj, "titre_section")
                val rawChap = optStringSafe(obj, "chapitre")
                val rawSousSec = optStringSafe(obj, "sous_section")
                val contenuTexte = optStringSafe(obj, "contenu")
                val rawNote = optStringSafe(obj, "note")

                val label = "Article $numStr (${spec.shortLabel})"
                val sectionCombined = listOf(rawChap, rawSousSec)
                    .filter { it.isNotBlank() }
                    .joinToString(" › ")
                val hierarchie = listOf(
                    "${spec.roman}. ${spec.titre}",
                    rawTitreSec,
                    rawChap,
                    rawSousSec,
                ).filter { it.isNotBlank() }.joinToString(" > ")

                val displayTitle = when {
                    rawSousSec.isNotBlank() -> cleanHeadingPrefix(rawSousSec)
                    rawChap.isNotBlank() -> cleanHeadingPrefix(rawChap)
                    rawTitreSec.isNotBlank() -> cleanHeadingPrefix(rawTitreSec)
                    else -> "Article $numStr"
                }

                val noteOrigine = rawNote.takeIf { it.isNotBlank() }?.let {
                    "Document d'origine EUC (Madzia 2015) : $it. Le texte officiel a été conservé tel quel."
                }

                val normalise = TextNormalizer.normalize(
                    "$numStr $numInt $label ${spec.titre} ${spec.shortLabel} $rawTitreSec $rawChap $rawSousSec $tags $contenuTexte"
                )

                // Occurrence-based PK so duplicate original articles (Statuts 54, RI 85-94) and "63 bis" are never overwritten
                contenus.add(
                    ContenuEntity(
                        id = "euc-${spec.jsonKey}-idx-$i",
                        livreId = livreId,
                        categorieId = catId,
                        numero = numInt,
                        titre = displayTitle,
                        auteur = null,
                        pages = "",
                        texte = contenuTexte,
                        tags = tags,
                        estFavori = false,
                        estNoteIncomplete = false,
                        texteNormalise = normalise,
                        kind = "article",
                        label = label,
                        hierarchie = hierarchie,
                        chapitre = rawTitreSec,
                        section = sectionCombined,
                        noteOrigine = noteOrigine,
                    )
                )
            }
        }

        val mentionFinale = listOfNotNull(
            adoption.takeIf { it.isNotBlank() },
            recepisse.takeIf { it.isNotBlank() },
            siege.takeIf { it.isNotBlank() }?.let { "Siège social : $it" },
            "Numérotation d'origine conservée : Statuts (doublon 54, manquant 59) • Règlement Intérieur (ajout 63 bis, doublons 85 à 94).",
        ).joinToString("\n")

        val livre = LivreEntity(
            id = livreId,
            titre = titre,
            sousTitre = organisation,
            type = "reglement",
            langue = "Français",
            editeur = listOfNotNull(
                editionDisplay,
                recepisse.takeIf { it.isNotBlank() },
            ).joinToString(" • "),
            nombreTotalAttendu = totalAttendu,
            estActif = true,
            tags = tags,
            preambule = preambleBlocks.joinToString("\n\n—\n\n"),
            mentionFinale = mentionFinale,
            editionDate = editionDisplay,
        )

        return ParsedJsonLot(
            livre = livre,
            categories = categories.sortedBy { it.ordre },
            contenus = contenus,
        )
    }

    private fun parseReglementJson(root: JSONObject): ParsedJsonLot {
        val doc = root.getJSONObject("document")
        val titre = optStringSafe(doc, "titre").ifBlank { "Règlement Intérieur" }
        val normalized = TextNormalizer.normalize(titre)
        val isEcodi = normalized.contains("ecodi") || normalized.contains("ecole de dimanche")
        val isJeec = !isEcodi && (normalized.contains("jeec") || normalized.contains("jeunesse de l eglise evangelique"))
        val isCbe = !isEcodi && !isJeec && (normalized.contains("cbe") || normalized.contains("cercle biblique"))
        val livreId = optStringSafe(doc, "id").ifBlank {
            when {
                isEcodi -> "eec-ecodi-reglement-2016"
                isJeec -> "eec-jeec-reglement-2008"
                isCbe -> "eec-cbe-reglement-2010"
                else -> normalized.replace(" ", "_").take(36)
            }
        }
        val organisation = optStringSafe(doc, "organisation").ifBlank { "Église Évangélique du Congo" }
        val edition = optStringSafe(doc, "edition")
            .ifBlank { optStringSafe(doc, "date_edition") }
            .ifBlank { "Édition locale" }
        val lieuAdoption = optStringSafe(doc, "lieu_adoption")
        val revision = optStringSafe(doc, "revision_et_adoption")
            .ifBlank { optStringSafe(doc, "historique") }
        val totalArticles = doc.optInt("nombre_total_articles", root.getJSONArray("articles").length())
        val preambule = optStringSafe(root, "preambule")
        val mentionFinale = optStringSafe(root, "mention_finale").ifBlank {
            buildCbeOrFallbackMention(doc)
        }
        val tags = when {
            isEcodi -> "EEC, JEEC, ECODI, Jeunesse"
            isJeec -> "EEC, JEEC, Jeunesse, CBE, ECODI, EUC"
            isCbe -> "EEC, JEEC, CBE, Cercle Biblique, Jeunesse"
            else -> "EEC, Règlement"
        }
        val editionDisplay = when {
            isCbe -> "Nkayi 2001 • Éd. $edition"
            lieuAdoption.isNotBlank() && !edition.contains(lieuAdoption, ignoreCase = true) ->
                "$lieuAdoption • $edition"
            else -> edition
        }

        val livre = LivreEntity(
            id = livreId,
            titre = titre,
            sousTitre = organisation,
            type = "reglement",
            langue = "Français",
            editeur = if (revision.isNotBlank()) "$editionDisplay • $revision" else editionDisplay,
            nombreTotalAttendu = totalArticles,
            estActif = true,
            tags = tags,
            preambule = preambule,
            mentionFinale = mentionFinale,
            editionDate = editionDisplay,
        )

        val articlesArr = root.getJSONArray("articles")
        val categoriesMap = linkedMapOf<String, CategorieEntity>()
        val contenus = mutableListOf<ContenuEntity>()
        val seenIds = mutableSetOf<String>()

        for (i in 0 until articlesArr.length()) {
            val obj = articlesArr.getJSONObject(i)
            val numero = obj.optInt("numero", i + 1)
            val label = optStringSafe(obj, "label").ifBlank { "Article $numero" }
            val rawTitre = optStringSafe(obj, "titre")
                .ifBlank { optStringSafe(obj, "titre_section") }
            val chapitre = optStringSafe(obj, "chapitre")
            val section = optStringSafe(obj, "section")
                .ifBlank { optStringSafe(obj, "sous_section") }
            val contenuTexte = optStringSafe(obj, "contenu")

            val match = titreHeaderRegex.matchEntire(rawTitre)
            val roman = match?.groupValues?.get(1)?.uppercase() ?: "I"
            val titreLabel = match?.groupValues?.get(2)?.trim() ?: rawTitre.ifBlank { "Dispositions" }
            val ordre = romanToInt(roman).takeIf { it > 0 } ?: (categoriesMap.size + 1)
            val catId = "${livreId}_titre_$ordre"

            val category = categoriesMap.getOrPut(roman) {
                CategorieEntity(
                    id = catId,
                    livreId = livreId,
                    numeroRomain = roman,
                    ordre = ordre,
                    titre = titreLabel,
                )
            }

            val hierarchyList = listOfNotNull(
                rawTitre.takeIf { it.isNotBlank() },
                chapitre.takeIf { it.isNotBlank() },
                section.takeIf { it.isNotBlank() },
            )
            val hierarchie = hierarchyList.joinToString(" > ")

            // Display title: prefer section or chapter short title, falling back to label
            val displayTitle = when {
                section.isNotBlank() -> cleanHeadingPrefix(section)
                chapitre.isNotBlank() -> cleanHeadingPrefix(chapitre)
                else -> cleanHeadingPrefix(rawTitre).ifBlank { label }
            }

            val noteOrigine = if (isEcodi && (numero == 121 || numero == 123)) {
                "Texte d'origine AD 2016 : l'article 123 détaille une répartition de 2 500 F (300 + 1 100 + 550 + 550) alors que l'article 121 mentionne 2 200 F pour le moniteur. Le texte officiel a été conservé tel quel."
            } else {
                null
            }

            val baseId = when {
                isEcodi -> "ecodi-art-$numero"
                isJeec -> "jeec-art-$numero"
                isCbe -> "cbe-art-$numero"
                else -> "${livreId}_art_$numero"
            }
            val normalise = TextNormalizer.normalize(
                "$numero $label $rawTitre $chapitre $section $tags $contenuTexte"
            )

            contenus.add(
                ContenuEntity(
                    id = uniqueId(baseId, seenIds, i),
                    livreId = livreId,
                    categorieId = category.id,
                    numero = numero,
                    titre = displayTitle,
                    auteur = null,
                    pages = "",
                    texte = contenuTexte,
                    tags = tags,
                    estFavori = false,
                    estNoteIncomplete = false,
                    texteNormalise = normalise,
                    kind = "article",
                    label = label,
                    hierarchie = hierarchie,
                    chapitre = chapitre,
                    section = section,
                    noteOrigine = noteOrigine,
                )
            )
        }

        return ParsedJsonLot(
            livre = livre,
            categories = categoriesMap.values.sortedBy { it.ordre },
            contenus = contenus,
        )
    }

    private fun buildCbeOrFallbackMention(doc: JSONObject): String {
        val citation = optStringSafe(doc, "citation_finale")
        val adoption = optStringSafe(doc, "date_adoption")
        val signataire = optStringSafe(doc, "signataire")
        val absentsArr = doc.optJSONArray("numeros_absents_original")
        val absentsNote = if (absentsArr != null && absentsArr.length() > 0) {
            val nums = (0 until absentsArr.length()).joinToString(", ") { absentsArr.get(it).toString() }
            "Note d'origine : numéros absents dans le document source ($nums)."
        } else {
            ""
        }
        val adoptionLine = listOf(adoption, signataire).filter { it.isNotBlank() }.joinToString(" — ")
        return listOf(citation, adoptionLine, absentsNote).filter { it.isNotBlank() }.joinToString("\n")
    }

    private fun shortEecPartyName(partyId: String): String = when (partyId.uppercase()) {
        "I" -> "Doctrine"
        "II" -> "Statuts"
        "III" -> "RI"
        "IV" -> "Éthique"
        "V" -> "Finances"
        "VI" -> "Personnel"
        else -> "Partie $partyId"
    }

    private fun formatPageRange(start: Int, end: Int): String = when {
        start <= 0 && end <= 0 -> ""
        end <= 0 || start == end -> start.toString()
        else -> "$start-$end"
    }

    private fun optStringSafe(obj: JSONObject, key: String): String {
        if (!obj.has(key) || obj.isNull(key)) return ""
        return obj.optString(key, "").trim()
    }

    private fun uniqueId(baseId: String, seenIds: MutableSet<String>, index: Int): String {
        if (seenIds.add(baseId)) return baseId
        val alt = "${baseId}_dup_$index"
        seenIds.add(alt)
        return alt
    }

    private data class EucPartSpec(
        val jsonKey: String,
        val roman: String,
        val ordre: Int,
        val titre: String,
        val shortLabel: String,
    )

    private fun parseCantiquesOrItemsJson(
        root: JSONObject,
        forcedLivreId: String? = null,
        forcedLivreTitre: String? = null,
    ): ParsedJsonLot {
        val itemsPreview = root.optJSONArray("cantiques")
        val looksLikeNmkSchema = itemsPreview != null && itemsPreview.length() > 0 &&
            itemsPreview.optJSONObject(0)?.has("numero_ou_titre") == true
        val livreTitre = forcedLivreTitre?.takeIf { it.isNotBlank() }
            ?: optStringSafe(root, "livre").ifBlank {
                if (looksLikeNmkSchema) "Nkunga mia Kintwadi" else "Nouveau recueil"
            }
        val normalizedBookTitle = TextNormalizer.normalize(livreTitre)
        val isYimbila = normalizedBookTitle == "yimbila mu kembisa nzambi"
        val isNmk = normalizedBookTitle == "nkunga mia kintwadi"
        val isCdc = normalizedBookTitle == "cantique des chants"
        val livreId = forcedLivreId?.takeIf { it.isNotBlank() }
            ?: optStringSafe(root, "id").ifBlank {
                when {
                    isYimbila -> "yimbila_eec"
                    isNmk -> "nkunga_mia_kintwadi"
                    isCdc -> "cantique_des_chants"
                    else -> normalizedBookTitle.replace(" ", "_").take(32).ifBlank { "livre_import" }
                }
            }
        val sousTitre = optStringSafe(root, "sous_titre").ifBlank {
            when (livreId) {
                "yimbila_eec", "nkunga_mia_kintwadi" -> "Église Évangélique du Congo"
                "cantique_des_chants" -> "Recueil multilingue"
                else -> "Bibliothèque locale"
            }
        }
        val type = optStringSafe(root, "type").ifBlank { "cantique" }
        val langue = optStringSafe(root, "langue").ifBlank {
            when (livreId) {
                "cantique_des_chants" -> "Français / Kikongo / Lingala"
                else -> "Kikongo"
            }
        }
        val editeur = buildString {
            val editionsArr = root.optJSONArray("editions")
            if (editionsArr != null && editionsArr.length() > 0) {
                if (livreId == "yimbila_eec") append("EEC • ")
                append("Éditions ")
                append((0 until editionsArr.length()).joinToString(" / ") { editionsArr.getString(it) })
            } else if (livreId == "nkunga_mia_kintwadi") {
                append("Recueil Kikongo (n° 1–947, 947 cantiques)")
            } else if (livreId == "cantique_des_chants") {
                append("Recueil de chants (n° 1–138, 138 cantiques)")
            } else {
                append(optStringSafe(root, "editeur").ifBlank { "Édition locale" })
            }
        }
        val totalAttendu = root.optInt(
            "total_attendu",
            when (livreId) {
                "yimbila_eec" -> 210
                "nkunga_mia_kintwadi" -> 947
                "cantique_des_chants" -> 138
                else -> 0
            },
        )
        val bookTags = when (livreId) {
            "yimbila_eec" -> "EEC, Kikongo, Cantiques"
            "nkunga_mia_kintwadi" -> "EEC, Kikongo, Cantiques, Nkunga, Kintwadi"
            "cantique_des_chants" -> "Cantiques, Louange, Français, Kikongo, Lingala, Swahili, Chants"
            else -> optStringSafe(root, "tags")
        }
        val editionDate = when (livreId) {
            "yimbila_eec" -> "Nov. 2006 / Mars 2008"
            "nkunga_mia_kintwadi" -> NMK_EDITION_DATE
            "cantique_des_chants" -> CDC_EDITION_DATE
            else -> ""
        }
        val mentionFinale = optStringSafe(root, "mention_finale")

        val livre = LivreEntity(
            id = livreId,
            titre = livreTitre,
            sousTitre = sousTitre,
            type = type,
            langue = langue,
            editeur = editeur,
            nombreTotalAttendu = totalAttendu,
            estActif = true,
            tags = bookTags,
            mentionFinale = mentionFinale,
            editionDate = editionDate,
        )

        val categoriesMap = linkedMapOf<String, CategorieEntity>()
        if (livreId == "yimbila_eec") {
            for ((roman, ordre, title) in defaultYimbilaSections) {
                val catId = "${livreId}_cat_$ordre"
                categoriesMap[roman] = CategorieEntity(
                    id = catId,
                    livreId = livreId,
                    numeroRomain = roman,
                    ordre = ordre,
                    titre = title,
                )
            }
        }

        val itemsArray: JSONArray = root.optJSONArray("cantiques")
            ?: root.optJSONArray("items")
            ?: root.optJSONArray("contenus")
            ?: JSONArray()

        val contenus = mutableListOf<ContenuEntity>()
        for (i in 0 until itemsArray.length()) {
            val obj = itemsArray.getJSONObject(i)
            val rawId = optStringSafe(obj, "id")
            val rawNumTitle = optStringSafe(obj, "numero_ou_titre")
            val numero = when {
                obj.has("numero") && !obj.isNull("numero") -> obj.optInt("numero", i + 1)
                obj.has("number") && !obj.isNull("number") -> obj.optInt("number", i + 1)
                rawId.isNotBlank() -> firstDigitsRegex.find(rawId)?.value?.toIntOrNull() ?: (i + 1)
                rawNumTitle.isNotBlank() -> firstDigitsRegex.find(rawNumTitle)?.value?.toIntOrNull() ?: (i + 1)
                else -> i + 1
            }
            val titre = optStringSafe(obj, "titre")
                .ifBlank { optStringSafe(obj, "title") }
                .ifBlank { rawNumTitle.replace(leadingNumberPrefixRegex, "") }
                .trim()
            val auteur = if (obj.isNull("auteur")) null else optStringSafe(obj, "auteur").ifBlank { null }
            val refrain = optStringSafe(obj, "refrain")
            val positionRefrain = optStringSafe(obj, "position_refrain")
            val rawTexte = optStringSafe(obj, "texte")
                .ifBlank { optStringSafe(obj, "body") }
                .ifBlank { joinStrophesText(obj.optJSONArray("strophes")) }
                .trim()
            val texte = if (refrain.isNotBlank() && !rawTexte.contains(refrain)) {
                when (positionRefrain) {
                    "en_tete" -> {
                        val strophesJoined = joinStrophesText(obj.optJSONArray("strophes")).ifBlank { rawTexte }
                        "Refrain :\n$refrain\n\n$strophesJoined"
                    }
                    "variable", "aucun" -> rawTexte
                    else -> {
                        val strophesJoined = joinStrophesWithRefrain(obj.optJSONArray("strophes"), refrain)
                        strophesJoined.ifBlank { "$rawTexte\n\nRefrain :\n$refrain" }
                    }
                }
            } else {
                rawTexte
            }
            val incomplete = obj.optBoolean("incomplete", false)
            val kind = optStringSafe(obj, "kind").ifBlank { if (type == "reglement") "article" else "cantique" }
            val label = optStringSafe(obj, "label")
            val defaultCategory = when (livreId) {
                "cantique_des_chants" -> "I. Chants et cantiques"
                "nkunga_mia_kintwadi" -> nmkSectionForNumber(numero)
                else -> "I. Nzitusu a Nzambi Se ye Mwana ye Mpeve yanlongo, nkembo ye matondo"
            }
            val rawCat = optStringSafe(obj, "categorie").ifBlank { defaultCategory }

            val catMatch = romanRegex.matchEntire(rawCat)
            val roman = catMatch?.groupValues?.get(1) ?: "I"
            val fullCatTitle = catMatch?.groupValues?.get(2)?.trim() ?: rawCat
            val majorTitle = fullCatTitle.substringBefore(" — ").trim().ifBlank { fullCatTitle }
            val subTheme = fullCatTitle.substringAfter(" — ", "").trim()

            val existingCat = categoriesMap[roman]
            val category = if (existingCat != null) {
                if (majorTitle.isNotBlank() && existingCat.titre != majorTitle && livreId != "yimbila_eec") {
                    existingCat.copy(titre = majorTitle).also { categoriesMap[roman] = it }
                } else {
                    existingCat
                }
            } else {
                val newOrdre = romanToInt(roman).takeIf { it > 0 } ?: (categoriesMap.size + 1)
                CategorieEntity(
                    id = "${livreId}_cat_$newOrdre",
                    livreId = livreId,
                    numeroRomain = roman,
                    ordre = newOrdre,
                    titre = majorTitle,
                ).also { categoriesMap[roman] = it }
            }

            val pagesArr = obj.optJSONArray("pages")
            val layoutTrace = obj.optJSONObject("layout_trace")
            val pages = when {
                pagesArr != null && pagesArr.length() > 0 ->
                    (0 until pagesArr.length()).joinToString(", ") { pagesArr.getInt(it).toString() }
                layoutTrace != null ->
                    formatPageRange(layoutTrace.optInt("page_debut", 0), layoutTrace.optInt("page_fin", 0))
                else -> optStringSafe(obj, "pages")
            }

            val noteGauche = optStringSafe(obj, "notes_gauche")
            val refDroite = optStringSafe(obj, "references_droite")
            val refsBibArr = obj.optJSONArray("references_bibliques")
            val refsBibliques = if (refsBibArr != null && refsBibArr.length() > 0) {
                (0 until refsBibArr.length())
                    .mapNotNull { idx -> refsBibArr.optString(idx, "").trim().takeIf { it.isNotEmpty() } }
                    .joinToString(", ")
            } else {
                ""
            }
            val hymnNoteOrigine = listOfNotNull(
                noteGauche.takeIf { it.isNotBlank() }?.let { "Ton : $it" },
                refDroite.takeIf { it.isNotBlank() }?.let { "Réf. : $it" },
                refsBibliques.takeIf { it.isNotBlank() }?.let { "Textes bibliques : $it" },
            ).joinToString(" • ").ifBlank { null }

            val tagsArr = obj.optJSONArray("tags")
            val tags = if (tagsArr != null && tagsArr.length() > 0) {
                (0 until tagsArr.length()).joinToString(", ") { tagsArr.getString(it) }
            } else {
                optStringSafe(obj, "tags").ifBlank { bookTags }
            }

            val hierarchie = listOf(
                "$roman. $majorTitle",
                subTheme,
            ).filter { it.isNotBlank() }.joinToString(" > ")

            val annotationsJson = HymnAnnotationsCodec.buildSerializedJson(obj)
            val renvoisText = buildList {
                val arr = obj.optJSONArray("renvois_melodies")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val v = arr.optString(i).trim()
                        if (v.isNotEmpty() && v != "null") add(v)
                    }
                } else {
                    val s = optStringSafe(obj, "renvois_melodies")
                    if (s.isNotBlank()) add(s)
                }
            }.joinToString(" ")
            val extraSearchMeta = buildList {
                if (renvoisText.isNotBlank()) add(renvoisText)
                if (obj.optBoolean("reunion_jeunesse", false)) add("J jeunesse")
                optStringSafe(obj, "sous_titre_liturgique").takeIf { it.isNotBlank() }?.let { add(it) }
                optStringSafe(obj, "notes_musicales_alt").takeIf { it.isNotBlank() }?.let { add(it) }
                optStringSafe(obj, "amen_final").takeIf { it.isNotBlank() }?.let { add(it) }
                optStringSafe(obj, "note_verification").takeIf { it.isNotBlank() }?.let { add(it) }
            }.joinToString(" ")
            val normalise = TextNormalizer.normalize(
                "$numero $label $rawNumTitle $titre ${auteur.orEmpty()} $majorTitle $subTheme $tags $noteGauche $refDroite $refsBibliques $refrain $extraSearchMeta $texte"
            )

            // Preserve stable "${livreId}_$numero" PK when source id is purely numeric (avoids duplicating existing rows)
            val entityId = if (rawId.isBlank() || rawId.all { it.isDigit() }) {
                "${livreId}_$numero"
            } else {
                rawId
            }

            contenus.add(
                ContenuEntity(
                    id = entityId,
                    livreId = livreId,
                    categorieId = category.id,
                    numero = numero,
                    titre = titre,
                    auteur = auteur,
                    pages = pages,
                    texte = texte,
                    tags = tags,
                    estFavori = false,
                    estNoteIncomplete = incomplete,
                    texteNormalise = normalise,
                    kind = kind,
                    label = label,
                    hierarchie = hierarchie,
                    chapitre = subTheme,
                    noteOrigine = hymnNoteOrigine,
                    annotationsJson = annotationsJson,
                )
            )
        }

        return ParsedJsonLot(
            livre = livre,
            categories = categoriesMap.values.sortedBy { it.ordre },
            contenus = contenus,
        )
    }

    private fun joinStrophesText(strophesArr: JSONArray?): String {
        if (strophesArr == null || strophesArr.length() == 0) return ""
        val blocks = mutableListOf<String>()
        for (idx in 0 until strophesArr.length()) {
            val strophe = strophesArr.optJSONObject(idx) ?: continue
            val text = optStringSafe(strophe, "texte")
            if (text.isNotBlank()) blocks.add(text)
        }
        return blocks.joinToString("\n\n")
    }

    private fun joinStrophesWithRefrain(strophesArr: JSONArray?, refrain: String): String {
        if (strophesArr == null || strophesArr.length() == 0) return ""
        val blocks = mutableListOf<String>()
        for (idx in 0 until strophesArr.length()) {
            val strophe = strophesArr.optJSONObject(idx) ?: continue
            val text = optStringSafe(strophe, "texte")
            if (text.isNotBlank()) blocks.add(text)
            if (idx == 0 && refrain.isNotBlank()) {
                blocks.add("Refrain :\n$refrain")
            }
        }
        return blocks.joinToString("\n\n")
    }

    private fun nmkSectionForNumber(numero: Int): String = when (numero) {
        in 1..28 -> "I. KUNDA"
        in 29..64 -> "II. NZAMBI TATA"
        in 65..291 -> "III. NZAMBI MWANA"
        in 292..309 -> "IV. NZAMBI MPEVE ANLONGO"
        in 310..361 -> "V. LUBOKOLO LUA BASUMUKI"
        in 362..381 -> "VI. NTAMBUDULU A MASUMU YE MPILULU A NTIMA"
        in 382..417 -> "VII. MINU YE VUVU"
        in 418..567 -> "VIII. BAKLISTO"
        in 568..775 -> "IX. DIBUNDU"
        in 776..826 -> "X. LUSAMBULU"
        in 827..874 -> "XI. BANA YE BALEKE"
        in 875..893 -> "XII. CHOEUR"
        in 894..909 -> "XIII. NKUNGA MIA MPOVA"
        in 910..936 -> "XIV. SPIRITUALS"
        in 937..947 -> "XV. ZIMVUTULU"
        else -> "I. KUNDA"
    }

    private fun cleanHeadingPrefix(raw: String): String {
        val afterColon = raw.substringAfter(":", raw).trim()
        val lower = afterColon.lowercase().replaceFirstChar { it.uppercase() }
        return lower
            .replace("Eec", "EEC")
            .replace("Ecodi", "ECODI")
            .replace("Jeec", "JEEC")
            .replace("Bned", "BNED")
            .replace("Bced", "BCED")
            .replace("Bped", "BPED")
            .replace("Cbe", "CBE")
            .replace("Euc", "EUC")
            .replace("Spj", "SPJ")
    }

    private fun romanToInt(roman: String): Int {
        val values = mapOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50, 'C' to 100)
        var result = 0
        var prev = 0
        for (ch in roman.uppercase().reversed()) {
            val value = values[ch] ?: return 0
            if (value < prev) result -= value else result += value
            prev = value
        }
        return result
    }

    const val SCHEMA_EXAMPLE: String = """{
  "livre": "Yimbila mu Kembisa Nzambi",
  "id": "yimbila_eec",
  "type": "cantique",
  "langue": "Kikongo",
  "cantiques": [ ... ]
}

// Ou format Règlement / Document EEC :
{
  "document": { "titre": "...", "edition": "..." },
  "preambule": "...",
  "articles": [
    { "numero": 1, "label": "Article 1",
      "titre": "TITRE I : ...", "chapitre": "...",
      "section": null, "contenu": "..." }
  ],
  "mention_finale": "..."
}"""
}

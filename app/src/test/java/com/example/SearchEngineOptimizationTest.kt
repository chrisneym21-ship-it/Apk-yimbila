package com.example

import com.example.data.local.ContenuAvecMeta
import com.example.domain.HymnSearchEngine
import com.example.domain.HymnalSearchIndex
import com.example.domain.MatchTier
import com.example.domain.TextNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchEngineOptimizationTest {

    private fun sampleItem(
        id: String,
        livreId: String = "nkunga_mia_kintwadi",
        numero: Int,
        titre: String,
        texte: String = "",
        auteur: String? = null,
    ): ContenuAvecMeta = ContenuAvecMeta(
        id = id,
        livreId = livreId,
        livreTitre = if (livreId == "nkunga_mia_kintwadi") "Nkunga mia Kintwadi" else "Yimbila",
        livreType = "cantique",
        livreTags = "",
        livrePreambule = "",
        livreMentionFinale = "",
        categorieId = "cat_1",
        categorieRomain = "I",
        categorieTitre = "Louange",
        numero = numero,
        titre = titre,
        auteur = auteur,
        pages = "",
        texte = texte,
        tags = "",
        estFavori = false,
        estNoteIncomplete = false,
        texteNormalise = TextNormalizer.normalize(texte),
        kind = "cantique",
        label = "",
        hierarchie = "",
        chapitre = "",
        section = "",
        noteOrigine = null,
    )

    private val dataset = listOf(
        sampleItem("nmk_1", numero = 1, titre = "Mvulusi Yesu", texte = "Mvulusi wiza kua beto"),
        sampleItem("nmk_2", numero = 2, titre = "Mvulusi eto", texte = "Kembo kua Nzambi"),
        sampleItem("nmk_3", numero = 3, titre = "Mvulusi ampwena", texte = "Tuzitisanga"),
        sampleItem("nmk_4", numero = 4, titre = "Yesu Mvulusi", texte = "Se ntete"),
        sampleItem("nmk_5", numero = 5, titre = "Beno nionso", texte = "Ngeye Mvulusi eto"),
        sampleItem("nmk_6", numero = 6, titre = "Yikan'aklisto, do !", texte = "Yikan'aklisto bampangi"),
        sampleItem("nmk_23", numero = 23, titre = "Mvulusi zola", texte = "Zola kwa Nzambi"),
        sampleItem("nmk_65", numero = 65, titre = "Mvulusi nkunga", texte = "Nkunga mia kintwadi"),
        sampleItem("nmk_66", numero = 66, titre = "Mvulusi kiese", texte = "Kiese mu Yesu"),
        sampleItem("nmk_67", numero = 67, titre = "Mvulusi ntima", texte = "Ntima mieto"),
        sampleItem("yim_23", livreId = "yimbila_eec", numero = 23, titre = "Seigneur, écoute", texte = "Prière"),
    )

    @Test
    fun exactTitlePrefixBeatsWordPrefixAndBodyAndSortsAlphabetically() {
        val index = HymnalSearchIndex.build(dataset)
        val outcome = index.search("Mvul")

        val firstSeven = outcome.results.take(7)
        assertTrue(firstSeven.all { it.matchTier == MatchTier.TITLE_PREFIX })
        assertEquals(
            listOf(
                "Mvulusi ampwena",
                "Mvulusi eto",
                "Mvulusi kiese",
                "Mvulusi nkunga",
                "Mvulusi ntima",
                "Mvulusi Yesu",
                "Mvulusi zola",
            ),
            firstSeven.map { it.contenu.titre },
        )

        val wordPrefix = outcome.results.first { it.contenu.id == "nmk_4" }
        assertEquals(MatchTier.TITLE_WORD_PREFIX, wordPrefix.matchTier)

        val bodyMatch = outcome.results.first { it.contenu.id == "nmk_5" }
        assertEquals(MatchTier.BODY_MATCH, bodyMatch.matchTier)
    }

    @Test
    fun autocompleteIsCappedAtFiveAlphabeticalTitles() {
        val index = HymnalSearchIndex.build(dataset)
        val outcome = index.search("Mvul")

        assertEquals(5, outcome.autocompleteTitles.size)
        assertEquals(
            listOf(
                "Mvulusi ampwena",
                "Mvulusi eto",
                "Mvulusi kiese",
                "Mvulusi nkunga",
                "Mvulusi ntima",
            ),
            outcome.autocompleteTitles.map { it.titre },
        )
    }

    @Test
    fun kikongoElisionMatchesWithoutApostropheAndHighlightsPrefix() {
        val index = HymnalSearchIndex.build(dataset)
        val outcome = index.search("yikanaklisto")

        assertEquals("nmk_6", outcome.results.first().contenu.id)
        assertEquals(MatchTier.TITLE_PREFIX, outcome.results.first().matchTier)

        val ranges = HymnSearchEngine.findPrefixHighlightRanges("Yikan'aklisto, do !", "yikanak")
        assertTrue(ranges.isNotEmpty())
        val highlighted = "Yikan'aklisto, do !".substring(ranges.first().first, ranges.first().last + 1)
        assertEquals("Yikan'ak", highlighted)
    }

    @Test
    fun typoTranspositionSuggestsDidYouMeanAndFuzzyResults() {
        val index = HymnalSearchIndex.build(dataset)
        val outcome = index.search("muvlusi")

        assertTrue(
            "Expected Mvulusi suggestion in ${outcome.didYouMeanSuggestions}",
            outcome.didYouMeanSuggestions.any { it.equals("Mvulusi", ignoreCase = true) },
        )
        assertTrue(outcome.results.any { it.matchTier == MatchTier.FUZZY_CLOSE })
    }

    @Test
    fun quickJumpHandlesBothNumbersAndTitlePrefixes() {
        val index = HymnalSearchIndex.build(dataset)

        val numericOutcome = HymnSearchEngine.findQuickJumpSmart(index, "23", preferredLivreId = "yimbila_eec")
        assertEquals("yim_23", numericOutcome.results.first().contenu.id)
        assertEquals(MatchTier.NUMBER_EXACT, numericOutcome.results.first().matchTier)

        val scopedOutcome = index.search("NMK 23")
        assertEquals("nmk_23", scopedOutcome.results.first().contenu.id)
        assertEquals(MatchTier.NUMBER_EXACT, scopedOutcome.results.first().matchTier)

        val titleOutcome = HymnSearchEngine.findQuickJumpSmart(index, "Seign", preferredLivreId = "nkunga_mia_kintwadi")
        assertEquals("yim_23", titleOutcome.results.first().contenu.id)
        assertEquals(MatchTier.TITLE_PREFIX, titleOutcome.results.first().matchTier)
    }
}

package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ContenuAvecMeta
import com.example.data.local.PreferencesRepository
import com.example.data.local.ThemeMode
import com.example.domain.HymnalSearchIndex
import com.example.domain.SearchSortOrder
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.ReadingFont
import com.example.ui.theme.ThemeSlot
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeCacheAndFilterTest {

    @Test
    fun themeCache_restoresSavedAppearanceSynchronously() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val prefsRepo = PreferencesRepository(context)
        val nonDefaultPreset = AppThemePreset.entries.first { it != AppThemePreset.SANCTUAIRE }

        val nonDefaultFont = ReadingFont.entries.first { it != ReadingFont.LORA }

        prefsRepo.setThemeMode(ThemeMode.DARK)
        prefsRepo.setTabTheme(ThemeSlot.HOME, nonDefaultPreset)
        prefsRepo.setReadingFont(nonDefaultFont)
        prefsRepo.setActiveLivreId("nkunga_mia_kintwadi")

        val freshRepo = PreferencesRepository(context)
        val cached = freshRepo.readCachedPreferencesSync()

        assertEquals(ThemeMode.DARK, cached.themeMode)
        assertEquals(nonDefaultPreset, cached.themeFor(ThemeSlot.HOME))
        assertEquals(nonDefaultFont, cached.readingFont)
        assertEquals("nkunga_mia_kintwadi", cached.activeLivreId)
    }

    @Test
    fun allHymnalsIndex_findsMatchesAcrossMultipleHymnalsOnly() {
        val items = listOf(
            fakeContenu(id = "y_1", livreId = "yimbila_eec", livreType = "cantique", numero = 1, titre = "Lumière divine"),
            fakeContenu(id = "n_2", livreId = "nkunga_mia_kintwadi", livreType = "cantique", numero = 2, titre = "Lumière éternelle"),
            fakeContenu(id = "r_1", livreId = "reglement_eec", livreType = "reglement", numero = 1, titre = "Lumière des statuts"),
        )
        val onlyHymnals = items.filter { it.livreType == "cantique" }
        val index = HymnalSearchIndex.build(onlyHymnals)

        val outcome = index.search(rawQuery = "lumiere", sortOrder = SearchSortOrder.RELEVANCE)
        val ids = outcome.results.map { it.contenu.id }.toSet()

        assertEquals(2, outcome.results.size)
        assertTrue("y_1" in ids)
        assertTrue("n_2" in ids)
        assertTrue("r_1" !in ids)
    }

    private fun fakeContenu(
        id: String,
        livreId: String,
        livreType: String,
        numero: Int,
        titre: String,
    ) = ContenuAvecMeta(
        id = id,
        livreId = livreId,
        categorieId = "${livreId}_cat_1",
        numero = numero,
        titre = titre,
        texte = titre,
        auteur = "",
        pages = "",
        tags = "",
        estFavori = false,
        estNoteIncomplete = false,
        texteNormalise = titre.lowercase(),
        livreTitre = livreId,
        livreType = livreType,
        livreTags = "",
        livrePreambule = "",
        livreMentionFinale = "",
        categorieTitre = "Catégorie",
        categorieRomain = "I",
        kind = if (livreType == "reglement") "article" else "cantique",
        label = "",
        hierarchie = "",
        chapitre = "",
        section = "",
        noteOrigine = "",
        annotationsJson = "",
    )
}

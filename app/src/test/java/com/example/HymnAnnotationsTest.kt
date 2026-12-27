package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.JsonLotImporter
import com.example.domain.HymnAnnotationsCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HymnAnnotationsTest {

    @Test
    fun `actual nkunga_mia_kintwadi asset preserves all 947 hymns and all json annotations`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawJson = context.assets.open("data/nkunga_mia_kintwadi.json").bufferedReader().use { it.readText() }
        val parsed = JsonLotImporter.parseLotJson(rawJson)

        assertEquals("nkunga_mia_kintwadi", parsed.livre.id)
        assertEquals(947, parsed.contenus.size)
        assertEquals(15, parsed.categories.size)
        assertEquals(JsonLotImporter.NMK_EDITION_DATE, parsed.livre.editionDate)

        val byNum = parsed.contenus.associateBy { it.numero }

        // Stable primary keys
        assertEquals("nkunga_mia_kintwadi_1", byNum.getValue(1).id)
        assertEquals("nkunga_mia_kintwadi_947", byNum.getValue(947).id)

        // All 15 sections mapped accurately
        assertEquals("nkunga_mia_kintwadi_cat_1", byNum.getValue(1).categorieId)
        assertEquals("nkunga_mia_kintwadi_cat_3", byNum.getValue(67).categorieId)
        assertEquals("nkunga_mia_kintwadi_cat_13", byNum.getValue(905).categorieId)
        assertEquals("nkunga_mia_kintwadi_cat_15", byNum.getValue(947).categorieId)

        // Verify hymn #65, #66, #67 annotations (printed page 47 blank in provided PDF -> kept as-is with needs_review)
        listOf(65, 66, 67).forEach { num ->
            val hymn = byNum.getValue(num)
            assertFalse("needs_review must not set estNoteIncomplete", hymn.estNoteIncomplete)
            val ann = HymnAnnotationsCodec.parse(hymn.annotationsJson)
            assertNotNull(ann)
            ann!!
            assertEquals(47, ann.layoutTrace?.pageDebut)
            assertEquals(47, ann.layoutTrace?.pageFin)
            assertEquals("centre", ann.layoutTrace?.colonneDepart)
            assertEquals(false, ann.layoutTrace?.continuiteDetectee)
            assertEquals(true, ann.layoutTrace?.needsReview)
            assertFalse(ann.noteVerification.isNullOrBlank())
        }
        val ann67 = HymnAnnotationsCodec.parse(byNum.getValue(67).annotationsJson)!!
        assertEquals("67", ann67.sourceId)
        assertEquals("67- Se ntelama yayimbila", ann67.numeroOuTitre)
        assertEquals("Si(si)", ann67.notesGauche)
        assertEquals("SS. 251", ann67.referencesDroite)
        assertEquals(listOf(1, 2, 3, 4, 5), ann67.strophes.map { it.numero })

        // Verify hymn #905 annotations (biblical references, 9 interleaved verses, page continuity 355-356)
        val hymn905 = byNum.getValue(905)
        val ann905 = HymnAnnotationsCodec.parse(hymn905.annotationsJson)
        assertNotNull(ann905)
        ann905!!
        assertTrue(ann905.referencesBibliques.contains("Matai 11: 28"))
        assertTrue(ann905.referencesBibliques.contains("I Petelo 2:9"))
        assertEquals(9, ann905.versetsIntercales.size)
        assertEquals(355, ann905.layoutTrace?.pageDebut)
        assertEquals(356, ann905.layoutTrace?.pageFin)
        assertEquals(true, ann905.layoutTrace?.continuiteDetectee)
        assertEquals(false, ann905.layoutTrace?.needsReview)

        // Verify corrected chants structure and metadata
        val ann1 = HymnAnnotationsCodec.parse(byNum.getValue(1).annotationsJson)!!
        assertEquals("SoP. 10", ann1.referencesDroite)
        assertEquals("K. Aldén.", byNum.getValue(1).auteur)
        assertEquals(3, ann1.strophes.size)

        val ann2 = HymnAnnotationsCodec.parse(byNum.getValue(2).annotationsJson)!!
        assertEquals(1, ann2.strophes.size)
        assertEquals("BCH. 1(1)", ann2.referencesDroite)
        assertEquals("H. Ross-Phillips.", byNum.getValue(2).auteur)
        assertEquals("Amen.", ann2.amenFinal)
        assertEquals(listOf("649"), ann2.renvoisMelodies)

        val ann3 = HymnAnnotationsCodec.parse(byNum.getValue(3).annotationsJson)!!
        assertEquals(listOf(1, 2, 3, 4, 5, 6), ann3.strophes.map { it.numero })
        assertEquals("D (s)", ann3.notesGauche)
        assertEquals("BCH. 44(1)", ann3.referencesDroite)

        val ann5 = HymnAnnotationsCodec.parse(byNum.getValue(5).annotationsJson)!!
        assertEquals(listOf(1, 2, 3), ann5.strophes.map { it.numero })

        val ann9 = HymnAnnotationsCodec.parse(byNum.getValue(9).annotationsJson)!!
        assertEquals(listOf(1, 2, 3, 4), ann9.strophes.map { it.numero })
        assertTrue(ann9.strophes[0].texte.contains("Aleluya ! Amen !"))

        val ann12 = HymnAnnotationsCodec.parse(byNum.getValue(12).annotationsJson)!!
        assertEquals("12- O Nzambi Mpungu, bu tuyindulanga", ann12.numeroOuTitre)
        assertEquals(6, ann12.strophes.size)
        assertFalse(ann12.refrain.isNullOrBlank())

        val ann15 = HymnAnnotationsCodec.parse(byNum.getValue(15).annotationsJson)!!
        assertEquals("D(di)", ann15.notesGauche)
        assertEquals("SAHB. 331", ann15.referencesDroite)
        assertEquals("R. H. C. Graham.", byNum.getValue(15).auteur)
        assertEquals(5, ann15.strophes.size)
        assertFalse(ann15.refrain.isNullOrBlank())
        assertEquals(27, ann15.layoutTrace?.pageDebut)
        assertEquals(27, ann15.layoutTrace?.pageFin)
        assertFalse(ann15.strophes.any { it.texte.contains("Oko kwa") })

        val ann16 = HymnAnnotationsCodec.parse(byNum.getValue(16).annotationsJson)!!
        assertEquals("16- Oko kwa Ngeye Tata, nkembo", ann16.numeroOuTitre)
        assertTrue(ann16.strophes[0].texte.startsWith("Oko kwa Ngeye Tata"))

        val ann24 = HymnAnnotationsCodec.parse(byNum.getValue(24).annotationsJson)!!
        assertEquals(4, ann24.strophes.size)
        assertEquals("Amen.", ann24.amenFinal)
        assertEquals(listOf("622", "809"), ann24.renvoisMelodies)

        val ann29 = HymnAnnotationsCodec.parse(byNum.getValue(29).annotationsJson)!!
        assertEquals(4, ann29.strophes.size)
        assertFalse(ann29.refrain.isNullOrBlank())
        assertEquals("S(si)", ann29.notesGauche)

        val ann30 = HymnAnnotationsCodec.parse(byNum.getValue(30).annotationsJson)!!
        assertEquals(3, ann30.strophes.size)
        assertEquals(listOf("635"), ann30.renvoisMelodies)

        val ann910 = HymnAnnotationsCodec.parse(byNum.getValue(910).annotationsJson)!!
        assertEquals("en_tete", ann910.positionRefrain)
        assertTrue(ann910.refrain.orEmpty().contains("Solo :"))
        assertTrue(ann910.refrain.orEmpty().contains("Ch."))

        val ann947 = HymnAnnotationsCodec.parse(byNum.getValue(947).annotationsJson)!!
        assertEquals(listOf("296", "640–658", "836", "838", "839", "868"), ann947.renvoisMelodies)

        // Verify global annotation counts across the whole hymnal match the PDF-verified dataset
        val allAnnotations = parsed.contenus.mapNotNull { HymnAnnotationsCodec.parse(it.annotationsJson) }
        assertEquals(947, allAnnotations.size)
        assertEquals(947, allAnnotations.count { !it.notesGauche.isNullOrBlank() })
        assertEquals(871, allAnnotations.count { !it.referencesDroite.isNullOrBlank() })
        assertEquals(931, parsed.contenus.count { !it.auteur.isNullOrBlank() })
        assertEquals(2, allAnnotations.count { it.referencesBibliques.isNotEmpty() })
        assertEquals(239, allAnnotations.count { it.layoutTrace?.continuiteDetectee == true })
        assertEquals(3, allAnnotations.count { it.layoutTrace?.needsReview == true })
        assertEquals(413, allAnnotations.count { !it.refrain.isNullOrBlank() })
        assertEquals(21, allAnnotations.count { it.positionRefrain == "en_tete" })
        assertEquals(21, allAnnotations.count { it.positionRefrain == "apres_strophe_1" })
        assertEquals(12, allAnnotations.count { it.positionRefrain == "variable" })
        assertEquals(294, allAnnotations.count { it.renvoisMelodies.isNotEmpty() })
        assertEquals(337, allAnnotations.count { it.reunionJeunesse })
        assertEquals(12, allAnnotations.count { !it.sousTitreLiturgique.isNullOrBlank() })
        assertEquals(5, allAnnotations.count { !it.notesMusicalesAlt.isNullOrBlank() })
        assertEquals(2, allAnnotations.count { !it.ligneChantSolfa.isNullOrBlank() })
        assertEquals(90, allAnnotations.count { !it.amenFinal.isNullOrBlank() })
        assertEquals(1, allAnnotations.count { it.versetsIntercales.isNotEmpty() })
        assertEquals(7, allAnnotations.count { !it.noteVerification.isNullOrBlank() })
    }

    @Test
    fun `actual cantique_des_chants asset preserves all 138 hymns refrains and annotations`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawJson = context.assets.open("data/cantique_des_chants.json").bufferedReader().use { it.readText() }
        val parsed = JsonLotImporter.parseLotJson(
            jsonString = rawJson,
            forcedLivreId = "cantique_des_chants",
            forcedLivreTitre = "Cantique des chants",
        )

        assertEquals("cantique_des_chants", parsed.livre.id)
        assertEquals("Cantique des chants", parsed.livre.titre)
        assertEquals(JsonLotImporter.CDC_EDITION_DATE, parsed.livre.editionDate)
        assertEquals(138, parsed.contenus.size)

        val byNum = parsed.contenus.associateBy { it.numero }
        assertEquals("cantique_des_chants_1", byNum.getValue(1).id)
        assertEquals("cantique_des_chants_138", byNum.getValue(138).id)

        val ann1 = HymnAnnotationsCodec.parse(byNum.getValue(1).annotationsJson)!!
        assertEquals("1- A DIEU SOIT LA GLOIRE", ann1.numeroOuTitre)
        assertTrue(ann1.refrain.orEmpty().startsWith("Gloire à Dieu"))
        assertEquals(2, ann1.strophes.size)
        assertEquals(
            "A dieu soit la gloire",
            HymnAnnotationsCodec.stripLeadingStropheNumber(1, ann1.strophes[0].texte).take(21),
        )
        assertTrue(byNum.getValue(1).texte.contains("Gloire à Dieu"))

        val allAnnotations = parsed.contenus.mapNotNull { HymnAnnotationsCodec.parse(it.annotationsJson) }
        assertEquals(138, allAnnotations.size)
        assertEquals(121, allAnnotations.count { !it.refrain.isNullOrBlank() })
        assertEquals(3, allAnnotations.count { it.layoutTrace?.continuiteDetectee == true })
        assertEquals(4, allAnnotations.count { it.layoutTrace?.needsReview == true })
        assertTrue(HymnAnnotationsCodec.isRefrainStrophe("Refain: Sop: yavé nzambi"))
        assertTrue(HymnAnnotationsCodec.isRefrainStrophe("Refrai : si tua solua"))
    }

    @Test
    fun `isRefrainStrophe detects standard refrain markers`() {
        assertTrue(HymnAnnotationsCodec.isRefrainStrophe("Ref. Nkembo kwa Nzambi"))
        assertTrue(HymnAnnotationsCodec.isRefrainStrophe("REFRAIN\nAlléluia"))
        assertTrue(HymnAnnotationsCodec.isRefrainStrophe("R. Yesu Mvuluzi"))
        assertTrue(HymnAnnotationsCodec.isRefrainStrophe(":Nkembo kwa Se:"))
        assertFalse(HymnAnnotationsCodec.isRefrainStrophe("Nlongo! Nlongo! Nzambi ya Tulendo"))
    }
}

package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.HymnalRepository
import com.example.data.backup.BACKUP_FORMAT_DOCUMENT
import com.example.data.backup.BACKUP_FORMAT_FULL
import com.example.data.backup.BACKUP_MAX_FILE_BYTES
import com.example.data.backup.BACKUP_SCHEMA_VERSION
import com.example.data.backup.BackupCategorieDto
import com.example.data.backup.BackupContenuDto
import com.example.data.backup.BackupCounts
import com.example.data.backup.BackupDataCodec
import com.example.data.backup.BackupIndexInfo
import com.example.data.backup.BackupListeCulteDto
import com.example.data.backup.BackupListeCulteItemDto
import com.example.data.backup.BackupLivreDto
import com.example.data.backup.BackupLogEntry
import com.example.data.backup.BackupPackage
import com.example.data.backup.BackupPreferencesDto
import com.example.data.backup.BackupSnapshotInfo
import com.example.data.backup.BackupValidationResult
import com.example.data.backup.RestoreMode
import com.example.data.local.CategorieEntity
import com.example.data.local.ContenuEntity
import com.example.data.local.HymnalDatabase
import com.example.data.local.ListeCulteEntity
import com.example.data.local.ListeCulteItemEntity
import com.example.data.local.LivreEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupSystemTest {

    private lateinit var context: Context
    private lateinit var db: HymnalDatabase
    private lateinit var repository: HymnalRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, HymnalDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = HymnalRepository(context, db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `sauvegarde complete aller-retour JSON conserve toutes les donnees`() {
        val pkg = BackupPackage(
            format = BACKUP_FORMAT_FULL,
            schemaVersion = BACKUP_SCHEMA_VERSION,
            appVersion = "1.0",
            exportedAt = 1735260000000L,
            source = "manual",
            customLivres = listOf(
                BackupLivreDto(
                    id = "custom_recueil_1",
                    titre = "Chants de l'Espoir",
                    sousTitre = "Edition locale",
                    type = "recueil",
                    langue = "fr",
                    editeur = "Paroisse Centrale",
                    nombreTotalAttendu = 1,
                    estActif = true,
                    tags = "custom,paroisse",
                    preambule = "Preambule",
                    mentionFinale = "Amen",
                    editionDate = "2026"
                )
            ),
            customCategories = listOf(
                BackupCategorieDto(
                    id = "cat_1",
                    livreId = "custom_recueil_1",
                    numeroRomain = "I",
                    ordre = 1,
                    titre = "Louange"
                )
            ),
            customContenus = listOf(
                BackupContenuDto(
                    id = "contenu_1",
                    livreId = "custom_recueil_1",
                    categorieId = "cat_1",
                    numero = 1,
                    titre = "Gloire a Dieu",
                    auteur = "Auteur Test",
                    pages = "1",
                    texte = "1. Chantons ensemble.",
                    tags = "louange",
                    estFavori = true,
                    estNoteIncomplete = false,
                    texteNormalise = "gloire a dieu chantons ensemble",
                    kind = "cantique",
                    label = "1",
                    hierarchie = "I. Louange",
                    chapitre = "Louange",
                    section = "",
                    noteOrigine = "Source locale",
                    annotationsJson = """{"tonalite":"D(s)","sourceRef":"MM. 10"}"""
                )
            ),
            bundledOverrides = listOf(
                BackupContenuDto(
                    id = "yimbila_eec_1",
                    livreId = "yimbila_eec",
                    categorieId = "yimbila_cat_1",
                    numero = 1,
                    titre = "Cantique modifie",
                    auteur = "Compositeur",
                    pages = "10",
                    texte = "Texte corrige hors-ligne",
                    tags = "modifie",
                    estFavori = false,
                    estNoteIncomplete = false,
                    texteNormalise = "cantique modifie texte corrige hors ligne",
                    annotationsJson = """{"tonalite":"F(d)"}"""
                )
            ),
            favoriteIds = listOf("contenu_1", "yimbila_eec_1"),
            worshipLists = listOf(
                BackupListeCulteDto(
                    id = 42L,
                    nom = "Culte du dimanche",
                    dateLabel = "27 decembre 2026",
                    description = "Service du matin",
                    createdAt = 1735250000000L
                )
            ),
            worshipListItems = listOf(
                BackupListeCulteItemDto(
                    listeId = 42L,
                    contenuId = "contenu_1",
                    ordre = 0,
                    note = "Entree"
                )
            ),
            preferences = BackupPreferencesDto(
                themeMode = "DARK",
                readingFont = "SERIF",
                tabThemesEncoded = "0:CLASSIC",
                fontSizeSp = 21f,
                keepScreenOn = false,
                activeLivreId = "custom_recueil_1",
                recentContenuIds = listOf("contenu_1"),
                lastReadByLivre = mapOf("custom_recueil_1" to "contenu_1")
            )
        )

        val encoded = BackupDataCodec.encodePackage(pkg, pretty = true)
        val result = BackupDataCodec.validateAndDecode(encoded)

        assertTrue(result is BackupValidationResult.Valid)
        val decoded = (result as BackupValidationResult.Valid).backupPackage
        assertFalse(decoded.isSingleDocument)
        assertEquals(BACKUP_FORMAT_FULL, decoded.format)
        assertEquals(1, decoded.customLivres.size)
        assertEquals(1, decoded.customCategories.size)
        assertEquals(1, decoded.customContenus.size)
        assertEquals("""{"tonalite":"D(s)","sourceRef":"MM. 10"}""", decoded.customContenus.first().annotationsJson)
        assertEquals(1, decoded.bundledOverrides.size)
        assertEquals(listOf("contenu_1", "yimbila_eec_1"), decoded.favoriteIds)
        assertEquals(1, decoded.worshipLists.size)
        assertEquals(1735250000000L, decoded.worshipLists.first().createdAt)
        assertEquals(1, decoded.worshipListItems.size)
        assertEquals("Entree", decoded.worshipListItems.first().note)
        assertNotNull(decoded.preferences)
        assertEquals("DARK", decoded.preferences?.themeMode)
        assertEquals("SERIF", decoded.preferences?.readingFont)
        assertEquals(21f, decoded.preferences?.fontSizeSp)
        assertFalse(decoded.preferences!!.keepScreenOn)
        assertEquals(mapOf("custom_recueil_1" to "contenu_1"), decoded.preferences.lastReadByLivre)
    }

    @Test
    fun `document unique omet les sections reservees aux sauvegardes completes`() {
        val docPkg = BackupPackage(
            format = BACKUP_FORMAT_DOCUMENT,
            schemaVersion = BACKUP_SCHEMA_VERSION,
            customLivres = listOf(
                BackupLivreDto(
                    id = "custom_article_1",
                    titre = "Meditation matinale",
                    sousTitre = "",
                    type = "article",
                    langue = "fr",
                    editeur = "Auteur",
                    nombreTotalAttendu = 1,
                    tags = "custom"
                )
            ),
            bundledOverrides = listOf(
                BackupContenuDto(
                    id = "ignored_override",
                    livreId = "yimbila_eec",
                    categorieId = "cat",
                    numero = 1,
                    titre = "Ignore",
                    pages = "",
                    texte = "",
                    tags = "",
                    texteNormalise = ""
                )
            ),
            favoriteIds = listOf("ignored_fav"),
            worshipLists = listOf(
                BackupListeCulteDto(id = 1L, nom = "Ignoree", dateLabel = "01/01")
            ),
            worshipListItems = listOf(
                BackupListeCulteItemDto(listeId = 1L, contenuId = "ignored", ordre = 0)
            ),
            preferences = BackupPreferencesDto(themeMode = "DARK")
        )

        val encoded = BackupDataCodec.encodePackage(docPkg)
        assertFalse(encoded.contains("\"bundledOverrides\":"))
        assertFalse(encoded.contains("\"favoriteIds\":"))
        assertFalse(encoded.contains("\"worshipLists\":"))
        assertFalse(encoded.contains("\"worshipListItems\":"))
        assertFalse(encoded.contains("\"preferences\":"))

        val result = BackupDataCodec.validateAndDecode(encoded)
        assertTrue(result is BackupValidationResult.Valid)
        val decoded = (result as BackupValidationResult.Valid).backupPackage
        assertTrue(decoded.isSingleDocument)
        assertTrue(decoded.bundledOverrides.isEmpty())
        assertTrue(decoded.favoriteIds.isEmpty())
        assertTrue(decoded.worshipLists.isEmpty())
        assertTrue(decoded.worshipListItems.isEmpty())
        assertNull(decoded.preferences)
    }

    @Test
    fun `validation rejette les fichiers invalides ou trop volumineux`() {
        assertTrue(BackupDataCodec.validateAndDecode("") is BackupValidationResult.Invalid)
        assertTrue(BackupDataCodec.validateAndDecode("{json corrompu") is BackupValidationResult.Invalid)
        assertTrue(
            BackupDataCodec.validateAndDecode(
                "{}",
                declaredSizeBytes = BACKUP_MAX_FILE_BYTES + 1
            ) is BackupValidationResult.Invalid
        )
        assertTrue(
            BackupDataCodec.validateAndDecode(
                """{"format":"autre_format","schemaVersion":1}"""
            ) is BackupValidationResult.Invalid
        )
        assertTrue(
            BackupDataCodec.validateAndDecode(
                """{"format":"yimbila_backup","schemaVersion":99}"""
            ) is BackupValidationResult.Invalid
        )
        assertTrue(
            BackupDataCodec.validateAndDecode(
                """{"format":"yimbila_backup"}"""
            ) is BackupValidationResult.Invalid
        )
        assertTrue(
            BackupDataCodec.validateAndDecode(
                """{"format":"yimbila_document","schemaVersion":1,"customLivres":[]}"""
            ) is BackupValidationResult.Invalid
        )
    }

    @Test
    fun `rotation des instantanes conserve 10 sauvegardes et 2 pre-restaurations`() {
        val active = BackupSnapshotInfo(
            documentUriString = "content://active",
            fileName = "sauvegarde_active.json",
            lastModifiedMs = 1L,
            sizeBytes = 100L,
            isActive = true
        )
        val regulars = (1..13).map { index ->
            BackupSnapshotInfo(
                documentUriString = "content://reg_$index",
                fileName = "yimbila_backup_2026-12-${index.toString().padStart(2, '0')}_120000.json",
                lastModifiedMs = index * 1000L,
                sizeBytes = 100L,
                isPreRestore = false,
                isActive = false
            )
        }
        val preRestores = (1..4).map { index ->
            BackupSnapshotInfo(
                documentUriString = "content://pre_$index",
                fileName = "yimbila_pre_restore_2026-12-${index.toString().padStart(2, '0')}_120000.json",
                lastModifiedMs = index * 1000L,
                sizeBytes = 100L,
                isPreRestore = true,
                isActive = false
            )
        }
        val unrelated = BackupSnapshotInfo(
            documentUriString = "content://other",
            fileName = "notes.json",
            lastModifiedMs = 1L,
            sizeBytes = 10L
        )

        val toDelete = BackupDataCodec.selectSnapshotsToDelete(
            snapshots = listOf(active, unrelated) + regulars + preRestores,
            maxRegular = 10,
            maxPreRestore = 2
        )
        val deletedNames = toDelete.map { it.fileName }.toSet()

        assertEquals(5, toDelete.size)
        assertFalse(deletedNames.contains("sauvegarde_active.json"))
        assertFalse(deletedNames.contains("notes.json"))
        assertTrue(deletedNames.contains("yimbila_backup_2026-12-01_120000.json"))
        assertTrue(deletedNames.contains("yimbila_backup_2026-12-02_120000.json"))
        assertTrue(deletedNames.contains("yimbila_backup_2026-12-03_120000.json"))
        assertTrue(deletedNames.contains("yimbila_pre_restore_2026-12-01_120000.json"))
        assertTrue(deletedNames.contains("yimbila_pre_restore_2026-12-02_120000.json"))
    }

    @Test
    fun `restauration REPLACE preserve le recueil integre et remplace les donnees perso`() = runBlocking {
        seedInitialDatabase()

        val incoming = BackupPackage(
            format = BACKUP_FORMAT_FULL,
            schemaVersion = BACKUP_SCHEMA_VERSION,
            customLivres = listOf(
                BackupLivreDto(
                    id = "custom_b",
                    titre = "Ouvrage B",
                    sousTitre = "",
                    type = "recueil",
                    langue = "fr",
                    editeur = "Eglise B",
                    nombreTotalAttendu = 1,
                    tags = "custom"
                )
            ),
            customCategories = listOf(
                BackupCategorieDto(
                    id = "cat_b",
                    livreId = "custom_b",
                    numeroRomain = "I",
                    ordre = 1,
                    titre = "Adoration"
                )
            ),
            customContenus = listOf(
                BackupContenuDto(
                    id = "contenu_b1",
                    livreId = "custom_b",
                    categorieId = "cat_b",
                    numero = 1,
                    titre = "Cantique B1",
                    pages = "1",
                    texte = "Texte B1",
                    tags = "",
                    texteNormalise = "cantique b1 texte b1"
                )
            ),
            favoriteIds = listOf("contenu_b1"),
            worshipLists = listOf(
                BackupListeCulteDto(id = 7L, nom = "Veillee", dateLabel = "31/12/2026")
            ),
            worshipListItems = listOf(
                BackupListeCulteItemDto(listeId = 7L, contenuId = "contenu_b1", ordre = 0, note = "Final")
            )
        )

        val (result, modifiedIds) = repository.restoreBackup(
            pkg = incoming,
            mode = RestoreMode.REPLACE,
            currentModifiedBundledIds = setOf("yimbila_eec_1"),
            safetyBackupCreated = true,
            safetyBackupName = "yimbila_pre_restore_test.json"
        )

        assertEquals(RestoreMode.REPLACE, result.mode)
        assertTrue(result.safetyBackupCreated)
        assertTrue(modifiedIds.isEmpty())

        val livres = db.livreDao().getAllLivres().map { it.id }.toSet()
        assertTrue("Le recueil integre doit rester intact", livres.contains("yimbila_eec"))
        assertFalse("L'ancien ouvrage perso absent doit etre supprime", livres.contains("custom_a"))
        assertTrue("Le nouvel ouvrage perso doit etre importe", livres.contains("custom_b"))

        val favorites = db.contenuDao().getFavoriteIds().toSet()
        assertEquals(setOf("contenu_b1"), favorites)

        val lists = db.listeCulteDao().getAllListes()
        assertEquals(1, lists.size)
        assertEquals("Veillee", lists.first().nom)
    }

    @Test
    fun `restauration MERGE conserve les ouvrages et fusionne favoris et listes`() = runBlocking {
        seedInitialDatabase()

        val incoming = BackupPackage(
            format = BACKUP_FORMAT_FULL,
            schemaVersion = BACKUP_SCHEMA_VERSION,
            customLivres = listOf(
                BackupLivreDto(
                    id = "custom_b",
                    titre = "Ouvrage B",
                    sousTitre = "",
                    type = "article",
                    langue = "fr",
                    editeur = "Auteur B",
                    nombreTotalAttendu = 1,
                    tags = "custom"
                )
            ),
            customCategories = listOf(
                BackupCategorieDto(
                    id = "cat_b",
                    livreId = "custom_b",
                    numeroRomain = "I",
                    ordre = 1,
                    titre = "Notes"
                )
            ),
            customContenus = listOf(
                BackupContenuDto(
                    id = "contenu_b1",
                    livreId = "custom_b",
                    categorieId = "cat_b",
                    numero = 1,
                    titre = "Article B1",
                    pages = "1",
                    texte = "Texte article",
                    tags = "",
                    texteNormalise = "article b1 texte article"
                )
            ),
            favoriteIds = listOf("contenu_b1"),
            worshipLists = listOf(
                BackupListeCulteDto(id = 10L, nom = "Culte A", dateLabel = "25/12/2026"),
                BackupListeCulteDto(id = 11L, nom = "Culte B", dateLabel = "28/12/2026")
            ),
            worshipListItems = listOf(
                BackupListeCulteItemDto(listeId = 10L, contenuId = "contenu_a1", ordre = 0),
                BackupListeCulteItemDto(listeId = 10L, contenuId = "contenu_b1", ordre = 1),
                BackupListeCulteItemDto(listeId = 11L, contenuId = "contenu_b1", ordre = 0)
            )
        )

        val (_, _) = repository.restoreBackup(
            pkg = incoming,
            mode = RestoreMode.MERGE,
            currentModifiedBundledIds = emptySet()
        )

        val livres = db.livreDao().getAllLivres().map { it.id }.toSet()
        assertEquals(setOf("yimbila_eec", "custom_a", "custom_b"), livres)

        val favorites = db.contenuDao().getFavoriteIds().toSet()
        assertEquals(setOf("yimbila_eec_1", "contenu_a1", "contenu_b1"), favorites)

        val lists = db.listeCulteDao().getAllListes()
        assertEquals(2, lists.size)
        val culteA = lists.first { it.nom == "Culte A" }
        val culteAItems = db.listeCulteDao().getAllItems().filter { it.listeId == culteA.id }
        assertEquals(2, culteAItems.size)
    }

    @Test
    fun `import document unique fusionne toujours et ignore les listes`() = runBlocking {
        seedInitialDatabase()

        val singleDoc = BackupPackage(
            format = BACKUP_FORMAT_DOCUMENT,
            schemaVersion = BACKUP_SCHEMA_VERSION,
            customLivres = listOf(
                BackupLivreDto(
                    id = "custom_doc",
                    titre = "Article seul",
                    sousTitre = "",
                    type = "article",
                    langue = "fr",
                    editeur = "Moi",
                    nombreTotalAttendu = 1,
                    tags = "custom"
                )
            ),
            worshipLists = listOf(
                BackupListeCulteDto(id = 99L, nom = "Ne doit pas etre creee", dateLabel = "01/01/2027")
            )
        )

        val (result, _) = repository.restoreBackup(
            pkg = singleDoc,
            mode = RestoreMode.REPLACE,
            currentModifiedBundledIds = emptySet()
        )

        assertTrue(result.isSingleDocument)
        assertEquals(RestoreMode.MERGE, result.mode)

        val livres = db.livreDao().getAllLivres().map { it.id }.toSet()
        assertTrue(livres.contains("yimbila_eec"))
        assertTrue(livres.contains("custom_a"))
        assertTrue(livres.contains("custom_doc"))

        val lists = db.listeCulteDao().getAllListes()
        assertEquals(1, lists.size)
        assertEquals("Culte A", lists.first().nom)
    }

    @Test
    fun `utilitaires de nommage et journalisation fonctionnent`() {
        assertEquals("chants_de_l_espoir", BackupDataCodec.slugify("Chants de l'Espoir !"))
        assertEquals(
            "recueil_chants_de_paix.json",
            BackupDataCodec.buildDocumentExportFileName("recueil", "Chants de Paix")
        )

        val indexJson = BackupDataCodec.encodeIndex(
            BackupIndexInfo(
                updatedAt = 1735260000000L,
                folderName = "Yimbila",
                schemaVersion = BACKUP_SCHEMA_VERSION,
                activeBackupFile = "sauvegarde_active.json",
                counts = BackupCounts(
                    customDocumentsCount = 2,
                    entriesCount = 15,
                    bundledOverridesCount = 1,
                    favoritesCount = 4,
                    worshipListsCount = 3,
                    worshipListItemsCount = 8
                ),
                historyCount = 5,
                exportedDocumentsCount = 2
            )
        )
        assertTrue(indexJson.contains("sauvegarde_active.json"))

        val logs = listOf(
            BackupLogEntry(timestampMs = 100L, action = "manual", success = true, detail = "Sauvegarde reussie"),
            BackupLogEntry(timestampMs = 200L, action = "auto", success = true, detail = "Mise a jour")
        )
        val decodedLogs = BackupDataCodec.decodeLogEntries(BackupDataCodec.encodeLogEntries(logs))
        assertEquals(logs, decodedLogs)
        assertTrue(BackupDataCodec.decodeLogEntries(null).isEmpty())
        assertTrue(BackupDataCodec.decodeLogEntries("invalide").isEmpty())
    }

    private suspend fun seedInitialDatabase() {
        db.livreDao().insert(
            LivreEntity(
                id = "yimbila_eec",
                titre = "Yimbila",
                sousTitre = "Recueil integre",
                type = "recueil",
                langue = "fr",
                editeur = "EEC",
                nombreTotalAttendu = 1,
                tags = "integre"
            )
        )
        db.livreDao().insert(
            LivreEntity(
                id = "custom_a",
                titre = "Ouvrage A",
                sousTitre = "",
                type = "recueil",
                langue = "fr",
                editeur = "Eglise A",
                nombreTotalAttendu = 1,
                tags = "custom"
            )
        )
        db.categorieDao().insertAll(
            listOf(
                CategorieEntity(
                    id = "yimbila_cat_1",
                    livreId = "yimbila_eec",
                    numeroRomain = "I",
                    ordre = 1,
                    titre = "Louange"
                ),
                CategorieEntity(
                    id = "cat_a",
                    livreId = "custom_a",
                    numeroRomain = "I",
                    ordre = 1,
                    titre = "Priere"
                )
            )
        )
        db.contenuDao().insertAll(
            listOf(
                ContenuEntity(
                    id = "yimbila_eec_1",
                    livreId = "yimbila_eec",
                    categorieId = "yimbila_cat_1",
                    numero = 1,
                    titre = "Cantique 1",
                    auteur = "Auteur",
                    pages = "1",
                    texte = "Texte original",
                    tags = "",
                    estFavori = true,
                    texteNormalise = "cantique 1 texte original"
                ),
                ContenuEntity(
                    id = "contenu_a1",
                    livreId = "custom_a",
                    categorieId = "cat_a",
                    numero = 1,
                    titre = "Cantique A1",
                    auteur = "Auteur A",
                    pages = "1",
                    texte = "Texte A1",
                    tags = "",
                    estFavori = true,
                    texteNormalise = "cantique a1 texte a1"
                )
            )
        )
        val listeId = db.listeCulteDao().insertListe(
            ListeCulteEntity(
                nom = "Culte A",
                dateLabel = "25/12/2026",
                description = "Noel"
            )
        )
        db.listeCulteDao().insertItem(
            ListeCulteItemEntity(
                listeId = listeId,
                contenuId = "contenu_a1",
                ordre = 0,
                note = "Ouverture"
            )
        )
        // Verifier que les Flow de base sont prets
        assertEquals(2, db.livreDao().observeAllLivres().first().size)
    }
}

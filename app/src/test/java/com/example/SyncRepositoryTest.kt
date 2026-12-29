package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CategorieEntity
import com.example.data.local.ContenuEntity
import com.example.data.local.HymnalDatabase
import com.example.data.local.ListeCulteEntity
import com.example.data.local.ListeCulteItemEntity
import com.example.data.local.LivreEntity
import com.example.data.sync.SyncApiService
import com.example.data.sync.SyncChangeDto
import com.example.data.sync.SyncImageResolver
import com.example.data.sync.SyncRepository
import com.example.data.sync.SyncResponseDto
import com.example.data.sync.SyncResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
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
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SyncRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: HymnalDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, HymnalDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    private suspend fun seedSampleHymn(isFavorite: Boolean = false): Long {
        db.livreDao().insertIgnore(
            LivreEntity(
                id = "yimbila_eec",
                titre = "Yimbila mu Kembisa Nzambi",
                sousTitre = "Recueil EEC",
                type = "cantique",
                langue = "Kikongo",
                editeur = "EEC",
                nombreTotalAttendu = 210,
                estActif = true,
            )
        )
        db.categorieDao().insertIgnore(
            CategorieEntity(
                id = "yimbila_eec_cat_1",
                livreId = "yimbila_eec",
                numeroRomain = "I",
                ordre = 1,
                titre = "Louange",
            )
        )
        db.contenuDao().insertIgnore(
            ContenuEntity(
                id = "yimbila_eec_1",
                livreId = "yimbila_eec",
                categorieId = "yimbila_eec_cat_1",
                numero = 1,
                titre = "Titre initial",
                auteur = "Auteur local",
                pages = "p. 1",
                texte = "Paroles initiales",
                tags = "louange",
                estFavori = isFavorite,
                estNoteIncomplete = false,
                texteNormalise = "1 titre initial paroles initiales",
                kind = "cantique",
                label = "Cantique n° 1",
            )
        )
        val listeId = db.listeCulteDao().insertListe(
            ListeCulteEntity(nom = "Culte du Dimanche", dateLabel = "Dimanche")
        )
        db.listeCulteDao().insertItem(
            ListeCulteItemEntity(
                listeId = listeId,
                contenuId = "yimbila_eec_1",
                ordre = 1,
                note = "Entrée",
            )
        )
        return listeId
    }

    @Test
    fun upsertOnFavoriteHymnKeepsEstFavoriTrueAndPreservesMissingFields() = runTest {
        seedSampleHymn(isFavorite = true)

        val api = FakeSyncApiService { _, _, _ ->
            Response.success(
                SyncResponseDto(
                    version = 1,
                    changes = listOf(
                        SyncChangeDto(
                            sequence = "2633",
                            entity = "contenus",
                            id = "yimbila_eec_1",
                            changedAt = "2026-12-28T08:00:00.000Z",
                            operation = "upsert",
                            data = mapOf(
                                "id" to "yimbila_eec_1",
                                "titre" to "Titre mis à jour",
                                "texte" to "Nouvelles paroles lumineuses",
                            ),
                        )
                    ),
                    hasMore = false,
                    until = "2026-12-28T08:00:00.000Z",
                    nextCursor = "2026-12-28T08:00:00.000Z~2633",
                )
            )
        }

        val repo = SyncRepository(db, api)
        val result = repo.synchronize()

        assertTrue(result is SyncResult.Success)
        val updated = db.contenuDao().getById("yimbila_eec_1")
        assertNotNull(updated)
        assertTrue(updated!!.estFavori)
        assertEquals("Titre mis à jour", updated.titre)
        assertEquals("Nouvelles paroles lumineuses", updated.texte)
        // Champ absent conservé
        assertEquals("Auteur local", updated.auteur)
        assertEquals("p. 1", updated.pages)
        assertFalse(updated.estArchive)
        // texteNormalise recalculé
        assertTrue(updated.texteNormalise.contains("lumineuses"))
    }

    @Test
    fun upsertOnHymnInWorshipListDoesNotDeleteListItem() = runTest {
        val listeId = seedSampleHymn(isFavorite = true)

        val api = FakeSyncApiService { _, _, _ ->
            Response.success(
                SyncResponseDto(
                    version = 1,
                    changes = listOf(
                        SyncChangeDto(
                            sequence = "2634",
                            entity = "contenus",
                            id = "yimbila_eec_1",
                            changedAt = "2026-12-28T08:05:00.000Z",
                            operation = "upsert",
                            data = mapOf(
                                "id" to "yimbila_eec_1",
                                "livreId" to "yimbila_eec",
                                "categorieId" to "yimbila_eec_cat_1",
                                "titre" to "Titre synchronisé",
                            ),
                        )
                    ),
                    hasMore = false,
                    nextCursor = "2026-12-28T08:05:00.000Z~2634",
                )
            )
        }

        val repo = SyncRepository(db, api)
        repo.synchronize()

        val items = db.listeCulteDao().observeItemsForListe(listeId).first()
        assertEquals(1, items.size)
        assertEquals("yimbila_eec_1", items.first().contenuId)
        assertEquals("Titre synchronisé", items.first().titre)
        assertFalse(items.first().estArchive)
    }

    @Test
    fun deleteArchivesHymnWithoutRemovingItAndWorshipListStillContainsIt() = runTest {
        val listeId = seedSampleHymn(isFavorite = true)

        val api = FakeSyncApiService { _, _, _ ->
            Response.success(
                SyncResponseDto(
                    version = 1,
                    changes = listOf(
                        SyncChangeDto(
                            sequence = "2635",
                            entity = "contenus",
                            id = "yimbila_eec_1",
                            changedAt = "2026-12-28T08:10:00.000Z",
                            operation = "delete",
                            data = null,
                        )
                    ),
                    hasMore = false,
                    nextCursor = "2026-12-28T08:10:00.000Z~2635",
                )
            )
        }

        val repo = SyncRepository(db, api)
        repo.synchronize()

        val raw = db.contenuDao().getById("yimbila_eec_1")
        assertNotNull(raw)
        assertTrue(raw!!.estArchive)
        assertTrue(raw.estFavori)

        // Exclu des requêtes d'affichage et de favoris
        val visibleGlobal = db.contenuDao().observeAllContenusGlobal().first()
        assertTrue(visibleGlobal.isEmpty())
        val visibleFavs = db.contenuDao().observeFavorites().first()
        assertTrue(visibleFavs.isEmpty())

        // Toujours présent dans la liste de culte avec le flag archivé
        val listItems = db.listeCulteDao().observeItemsForListe(listeId).first()
        assertEquals(1, listItems.size)
        assertEquals("yimbila_eec_1", listItems.first().contenuId)
        assertTrue(listItems.first().estArchive)
    }

    @Test
    fun cursorIsNotSavedIfTransactionFails() = runTest {
        seedSampleHymn(isFavorite = false)
        val repo = SyncRepository(db, FakeSyncApiService { _, _, _ -> error("non utilisé") })
        val initialCursor = repo.getCursor()
        assertEquals(SyncRepository.INITIAL_CURSOR, initialCursor)

        var threw = false
        try {
            repo.applyPageInTransaction(
                changes = listOf(
                    SyncChangeDto(
                        sequence = "2636",
                        entity = "contenus",
                        id = "yimbila_eec_1",
                        operation = "upsert",
                        data = mapOf("id" to "yimbila_eec_1", "titre" to "Ne doit pas être validé"),
                    )
                ),
                nextCursor = "2026-12-28T09:00:00.000Z~2636",
                beforeCommitHook = { throw IllegalStateException("Échec simulé") },
            )
        } catch (_: IllegalStateException) {
            threw = true
        }

        assertTrue(threw)
        assertEquals(SyncRepository.INITIAL_CURSOR, repo.getCursor())
        assertEquals("Titre initial", db.contenuDao().getById("yimbila_eec_1")?.titre)
    }

    @Test
    fun http400ReturnsBadRequestAndKeepsExistingCursor() = runTest {
        val api = FakeSyncApiService { _, _, _ ->
            Response.error(
                400,
                """{"error":"invalid cursor"}""".toResponseBody("application/json".toMediaType()),
            )
        }
        val repo = SyncRepository(db, api)
        val res = repo.synchronize()

        assertTrue(res is SyncResult.BadRequest)
        assertEquals(SyncRepository.INITIAL_CURSOR, repo.getCursor())
    }

    @Test
    fun annonceUpsertPreservesReadStateAndImageResolverHandlesBothFormats() = runTest {
        val repo = SyncRepository(
            db,
            FakeSyncApiService { _, _, _ ->
                Response.success(
                    SyncResponseDto(
                        version = 1,
                        changes = listOf(
                            SyncChangeDto(
                                sequence = "2640",
                                entity = "annonces",
                                id = "ann_1",
                                changedAt = "2026-12-28T10:00:00.000Z",
                                operation = "upsert",
                                data = mapOf(
                                    "id" to "ann_1",
                                    "titre" to "Concert",
                                    "texte" to "Dimanche à 15h",
                                    "image_path" to "images/concert.jpg",
                                ),
                            )
                        ),
                        hasMore = false,
                        nextCursor = "2026-12-28T10:00:00.000Z~2640",
                    )
                )
            }
        )
        repo.synchronize()
        db.annonceDao().markAsRead("ann_1")

        // Deuxième mise à jour de la même annonce : estLue doit rester true
        repo.applyPageInTransaction(
            changes = listOf(
                SyncChangeDto(
                    sequence = "2641",
                    entity = "annonces",
                    id = "ann_1",
                    changedAt = "2026-12-28T10:05:00.000Z",
                    operation = "upsert",
                    data = mapOf(
                        "id" to "ann_1",
                        "titre" to "Concert (horaire confirmé)",
                        "texte" to "Dimanche à 15h30",
                    ),
                )
            ),
            nextCursor = "2026-12-28T10:05:00.000Z~2641",
        )

        val annonce = db.annonceDao().getById("ann_1")
        assertNotNull(annonce)
        assertTrue(annonce!!.estLue)
        assertEquals("Concert (horaire confirmé)", annonce.titre)
        assertEquals("images/concert.jpg", annonce.imagePath)

        assertEquals(
            "https://cdn.example.org/banner.png",
            SyncImageResolver.resolve("https://cdn.example.org/banner.png", "https://base.example"),
        )
        assertEquals(
            "https://base.example/images/concert.jpg",
            SyncImageResolver.resolve("/images/concert.jpg", "https://base.example/"),
        )
        assertNull(SyncImageResolver.resolve("   ", "https://base.example"))
    }

    @Test
    fun migration3To4PreservesFavoritesAndWorshipLists() = runTest {
        val dbName = "migration_3_4_test.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        dbFile.delete()

        // Création manuelle du schéma Room version 3
        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        sqlite.execSQL(
            """
            CREATE TABLE livres (
                id TEXT NOT NULL PRIMARY KEY,
                titre TEXT NOT NULL,
                sousTitre TEXT NOT NULL,
                type TEXT NOT NULL,
                langue TEXT NOT NULL,
                editeur TEXT NOT NULL,
                nombreTotalAttendu INTEGER NOT NULL,
                estActif INTEGER NOT NULL,
                tags TEXT NOT NULL,
                preambule TEXT NOT NULL,
                mentionFinale TEXT NOT NULL,
                editionDate TEXT NOT NULL
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            CREATE TABLE categories (
                id TEXT NOT NULL PRIMARY KEY,
                livreId TEXT NOT NULL,
                numeroRomain TEXT NOT NULL,
                ordre INTEGER NOT NULL,
                titre TEXT NOT NULL,
                FOREIGN KEY(livreId) REFERENCES livres(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        sqlite.execSQL("CREATE INDEX index_categories_livreId ON categories(livreId)")
        sqlite.execSQL(
            """
            CREATE TABLE contenus (
                id TEXT NOT NULL PRIMARY KEY,
                livreId TEXT NOT NULL,
                categorieId TEXT NOT NULL,
                numero INTEGER NOT NULL,
                titre TEXT NOT NULL,
                auteur TEXT,
                pages TEXT NOT NULL,
                texte TEXT NOT NULL,
                tags TEXT NOT NULL,
                estFavori INTEGER NOT NULL,
                estNoteIncomplete INTEGER NOT NULL,
                texteNormalise TEXT NOT NULL,
                kind TEXT NOT NULL,
                label TEXT NOT NULL,
                hierarchie TEXT NOT NULL,
                chapitre TEXT NOT NULL,
                section TEXT NOT NULL,
                noteOrigine TEXT,
                annotationsJson TEXT,
                FOREIGN KEY(livreId) REFERENCES livres(id) ON DELETE CASCADE,
                FOREIGN KEY(categorieId) REFERENCES categories(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        sqlite.execSQL("CREATE INDEX index_contenus_livreId ON contenus(livreId)")
        sqlite.execSQL("CREATE INDEX index_contenus_categorieId ON contenus(categorieId)")
        sqlite.execSQL("CREATE INDEX index_contenus_numero ON contenus(numero)")
        sqlite.execSQL(
            """
            CREATE TABLE listes_culte (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                nom TEXT NOT NULL,
                dateLabel TEXT NOT NULL,
                description TEXT NOT NULL,
                createdAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            CREATE TABLE liste_culte_items (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                listeId INTEGER NOT NULL,
                contenuId TEXT NOT NULL,
                ordre INTEGER NOT NULL,
                note TEXT NOT NULL,
                FOREIGN KEY(listeId) REFERENCES listes_culte(id) ON DELETE CASCADE,
                FOREIGN KEY(contenuId) REFERENCES contenus(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        sqlite.execSQL("CREATE INDEX index_liste_culte_items_listeId ON liste_culte_items(listeId)")
        sqlite.execSQL("CREATE INDEX index_liste_culte_items_contenuId ON liste_culte_items(contenuId)")

        sqlite.execSQL(
            "INSERT INTO livres VALUES ('yimbila_eec', 'Yimbila', 'EEC', 'cantique', 'Kikongo', 'EEC', 210, 1, '', '', '', '')"
        )
        sqlite.execSQL(
            "INSERT INTO categories VALUES ('yimbila_eec_cat_1', 'yimbila_eec', 'I', 1, 'Louange')"
        )
        sqlite.execSQL(
            "INSERT INTO contenus VALUES ('yimbila_eec_1', 'yimbila_eec', 'yimbila_eec_cat_1', 1, 'Cantique 1', 'Auteur', 'p. 1', 'Paroles', '', 1, 0, '1 cantique 1', 'cantique', 'Cantique n° 1', '', '', '', NULL, NULL)"
        )
        sqlite.execSQL(
            "INSERT INTO listes_culte VALUES (1, 'Culte Spécial', 'Dimanche', 'Test', 1700000000000)"
        )
        sqlite.execSQL(
            "INSERT INTO liste_culte_items VALUES (1, 1, 'yimbila_eec_1', 1, 'Entrée')"
        )
        sqlite.version = 3
        sqlite.close()

        val migrated = Room.databaseBuilder(context, HymnalDatabase::class.java, dbName)
            .addMigrations(HymnalDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()

        try {
            val favorites = migrated.contenuDao().observeFavorites().first()
            assertEquals(1, favorites.size)
            assertEquals("yimbila_eec_1", favorites.first().id)
            assertFalse(favorites.first().estArchive)

            val listes = migrated.listeCulteDao().observeAllListes().first()
            assertEquals(1, listes.size)
            assertEquals("Culte Spécial", listes.first().nom)

            val items = migrated.listeCulteDao().observeItemsForListe(1L).first()
            assertEquals(1, items.size)
            assertEquals("yimbila_eec_1", items.first().contenuId)
            assertFalse(items.first().estArchive)

            assertTrue(migrated.annonceDao().observeAll().first().isEmpty())
            assertNull(migrated.syncStateDao().getValue(SyncRepository.KEY_CURSOR))
        } finally {
            migrated.close()
            dbFile.delete()
        }
    }

    private class FakeSyncApiService(
        private val handler: suspend (cursor: String, limit: Int, until: String?) -> Response<SyncResponseDto>,
    ) : SyncApiService {
        override suspend fun fetchChanges(
            cursor: String,
            limit: Int,
            until: String?,
        ): Response<SyncResponseDto> = handler(cursor, limit, until)
    }
}

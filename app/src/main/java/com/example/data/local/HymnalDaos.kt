package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LivreDao {
    @Query(
        """
        SELECT l.*, COUNT(c.id) AS nombreContenus
        FROM livres l
        LEFT JOIN contenus c ON c.livreId = l.id
        GROUP BY l.id
        ORDER BY CASE WHEN l.type = 'cantique' THEN 0 WHEN l.type = 'bible' THEN 1 WHEN l.type = 'reglement' THEN 2 ELSE 3 END,
                 l.estActif DESC, l.titre ASC
        """
    )
    fun observeAllLivres(): Flow<List<LivreAvecNombre>>

    @Query("SELECT COUNT(*) FROM livres")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM livres WHERE id = :id")
    suspend fun exists(id: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(livre: LivreEntity)

    @Query(
        """
        UPDATE livres
        SET editeur = :editeur,
            nombreTotalAttendu = :nombreTotalAttendu,
            mentionFinale = :mentionFinale,
            editionDate = :editionDate
        WHERE id = :id
        """
    )
    suspend fun updateMetadata(
        id: String,
        editeur: String,
        nombreTotalAttendu: Int,
        mentionFinale: String,
        editionDate: String,
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(livre: LivreEntity)

    @Query("SELECT * FROM livres WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): LivreEntity?

    @Update
    suspend fun update(livre: LivreEntity)

    @Query("DELETE FROM livres WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM livres ORDER BY titre ASC")
    suspend fun getAllLivres(): List<LivreEntity>

    @Query("DELETE FROM livres WHERE id IN (:ids)")
    suspend fun deleteLivresByIds(ids: List<String>)
}

@Dao
interface CategorieDao {
    @Query(
        """
        SELECT cat.*, COUNT(c.id) AS nombreContenus
        FROM categories cat
        LEFT JOIN contenus c ON c.categorieId = cat.id
        WHERE cat.livreId = :livreId
        GROUP BY cat.id
        ORDER BY cat.ordre ASC
        """
    )
    fun observeCategoriesForLivre(livreId: String): Flow<List<CategorieAvecNombre>>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CategorieEntity?

    @Query("UPDATE categories SET titre = :titre WHERE id = :id")
    suspend fun updateTitle(id: String, titre: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(categories: List<CategorieEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(categorie: CategorieEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategorieEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(categorie: CategorieEntity)

    @Query("SELECT * FROM categories WHERE livreId = :livreId ORDER BY ordre ASC")
    suspend fun getForLivre(livreId: String): List<CategorieEntity>

    @Query("DELETE FROM categories WHERE livreId = :livreId")
    suspend fun deleteForLivre(livreId: String)

    @Query("SELECT * FROM categories WHERE livreId IN (:livreIds) ORDER BY livreId ASC, ordre ASC")
    suspend fun getCategoriesForLivres(livreIds: List<String>): List<CategorieEntity>
}

@Dao
interface ContenuDao {
    @Query(
        """
        SELECT c.id, c.livreId, l.titre AS livreTitre, l.type AS livreType, l.tags AS livreTags,
               l.preambule AS livrePreambule, l.mentionFinale AS livreMentionFinale,
               c.categorieId, cat.numeroRomain AS categorieRomain, cat.titre AS categorieTitre,
               c.numero, c.titre, c.auteur, c.pages, c.texte, c.tags,
               c.estFavori, c.estNoteIncomplete, c.texteNormalise,
               c.kind, c.label, c.hierarchie, c.chapitre, c.section, c.noteOrigine, c.annotationsJson
        FROM contenus c
        INNER JOIN livres l ON l.id = c.livreId
        INNER JOIN categories cat ON cat.id = c.categorieId
        WHERE c.livreId = :livreId
        ORDER BY c.numero ASC
        """
    )
    fun observeContenusForLivre(livreId: String): Flow<List<ContenuAvecMeta>>

    @Query(
        """
        SELECT c.id, c.livreId, l.titre AS livreTitre, l.type AS livreType, l.tags AS livreTags,
               l.preambule AS livrePreambule, l.mentionFinale AS livreMentionFinale,
               c.categorieId, cat.numeroRomain AS categorieRomain, cat.titre AS categorieTitre,
               c.numero, c.titre, c.auteur, c.pages, c.texte, c.tags,
               c.estFavori, c.estNoteIncomplete, c.texteNormalise,
               c.kind, c.label, c.hierarchie, c.chapitre, c.section, c.noteOrigine, c.annotationsJson
        FROM contenus c
        INNER JOIN livres l ON l.id = c.livreId
        INNER JOIN categories cat ON cat.id = c.categorieId
        ORDER BY CASE WHEN l.type = 'cantique' THEN 0 WHEN l.type = 'reglement' THEN 1 ELSE 2 END,
                 c.numero ASC
        """
    )
    fun observeAllContenusGlobal(): Flow<List<ContenuAvecMeta>>

    @Query(
        """
        SELECT c.id, c.livreId, l.titre AS livreTitre, l.type AS livreType, l.tags AS livreTags,
               l.preambule AS livrePreambule, l.mentionFinale AS livreMentionFinale,
               c.categorieId, cat.numeroRomain AS categorieRomain, cat.titre AS categorieTitre,
               c.numero, c.titre, c.auteur, c.pages, c.texte, c.tags,
               c.estFavori, c.estNoteIncomplete, c.texteNormalise,
               c.kind, c.label, c.hierarchie, c.chapitre, c.section, c.noteOrigine, c.annotationsJson
        FROM contenus c
        INNER JOIN livres l ON l.id = c.livreId
        INNER JOIN categories cat ON cat.id = c.categorieId
        WHERE c.estFavori = 1
        ORDER BY l.type ASC, c.numero ASC
        """
    )
    fun observeFavorites(): Flow<List<ContenuAvecMeta>>

    @Query(
        """
        SELECT c.id, c.livreId, l.titre AS livreTitre, l.type AS livreType, l.tags AS livreTags,
               l.preambule AS livrePreambule, l.mentionFinale AS livreMentionFinale,
               c.categorieId, cat.numeroRomain AS categorieRomain, cat.titre AS categorieTitre,
               c.numero, c.titre, c.auteur, c.pages, c.texte, c.tags,
               c.estFavori, c.estNoteIncomplete, c.texteNormalise,
               c.kind, c.label, c.hierarchie, c.chapitre, c.section, c.noteOrigine, c.annotationsJson
        FROM contenus c
        INNER JOIN livres l ON l.id = c.livreId
        INNER JOIN categories cat ON cat.id = c.categorieId
        WHERE c.id = :id
        LIMIT 1
        """
    )
    fun observeContenuById(id: String): Flow<ContenuAvecMeta?>

    @Query("SELECT COUNT(*) FROM contenus WHERE livreId = :livreId")
    suspend fun countForLivre(livreId: String): Int

    @Query("SELECT estFavori FROM contenus WHERE id = :id LIMIT 1")
    suspend fun isFavorite(id: String): Boolean?

    @Query("UPDATE contenus SET estFavori = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: String, isFavorite: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(contenus: List<ContenuEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(contenus: List<ContenuEntity>): List<Long>

    @Update
    suspend fun updateAll(contenus: List<ContenuEntity>)

    @Transaction
    suspend fun upsertAllPreservingCascade(contenus: List<ContenuEntity>) {
        val rowIds = insertAllIgnore(contenus)
        val toUpdate = contenus.filterIndexed { index, _ -> rowIds[index] == -1L }
        if (toUpdate.isNotEmpty()) {
            updateAll(toUpdate)
        }
    }

    @Query("SELECT * FROM contenus WHERE livreId = :livreId ORDER BY numero ASC")
    suspend fun getForLivre(livreId: String): List<ContenuEntity>

    @Query("DELETE FROM contenus WHERE livreId = :livreId")
    suspend fun deleteForLivre(livreId: String)

    @Query("DELETE FROM contenus WHERE livreId = :livreId AND id NOT IN (:keepIds)")
    suspend fun deleteForLivreNotIn(livreId: String, keepIds: List<String>)

    @Query("SELECT id FROM contenus WHERE estFavori = 1")
    suspend fun getFavoriteIds(): List<String>

    @Query("SELECT * FROM contenus WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<ContenuEntity>

    @Query("SELECT * FROM contenus WHERE livreId IN (:livreIds) ORDER BY livreId ASC, numero ASC")
    suspend fun getForLivres(livreIds: List<String>): List<ContenuEntity>

    @Query("UPDATE contenus SET estFavori = 0 WHERE estFavori = 1")
    suspend fun clearAllFavorites()

    @Query("UPDATE contenus SET estFavori = 1 WHERE id IN (:ids)")
    suspend fun setFavorites(ids: List<String>)
}

@Dao
interface ListeCulteDao {
    @Query(
        """
        SELECT l.*, COUNT(i.id) AS nombreItems
        FROM listes_culte l
        LEFT JOIN liste_culte_items i ON i.listeId = l.id
        GROUP BY l.id
        ORDER BY l.createdAt DESC
        """
    )
    fun observeAllListes(): Flow<List<ListeCulteAvecNombre>>

    @Query("SELECT COUNT(*) FROM listes_culte")
    suspend fun count(): Int

    @Query(
        """
        SELECT i.id AS itemId, i.listeId, i.contenuId, i.ordre, i.note,
               c.numero, c.titre, c.auteur, cat.numeroRomain AS categorieRomain,
               c.kind, c.label, c.livreId, l.titre AS livreTitre
        FROM liste_culte_items i
        INNER JOIN contenus c ON c.id = i.contenuId
        INNER JOIN categories cat ON cat.id = c.categorieId
        INNER JOIN livres l ON l.id = c.livreId
        WHERE i.listeId = :listeId
        ORDER BY i.ordre ASC, i.id ASC
        """
    )
    fun observeItemsForListe(listeId: Long): Flow<List<ListeCulteItemDetail>>

    @Query(
        """
        SELECT i.id AS itemId, i.listeId, i.contenuId, i.ordre, i.note,
               c.numero, c.titre, c.auteur, cat.numeroRomain AS categorieRomain,
               c.kind, c.label, c.livreId, l.titre AS livreTitre
        FROM liste_culte_items i
        INNER JOIN contenus c ON c.id = i.contenuId
        INNER JOIN categories cat ON cat.id = c.categorieId
        INNER JOIN livres l ON l.id = c.livreId
        ORDER BY i.listeId ASC, i.ordre ASC, i.id ASC
        """
    )
    fun observeAllItemsDetailed(): Flow<List<ListeCulteItemDetail>>

    @Query("SELECT COALESCE(MAX(ordre), 0) FROM liste_culte_items WHERE listeId = :listeId")
    suspend fun maxOrdre(listeId: Long): Int

    @Insert
    suspend fun insertListe(liste: ListeCulteEntity): Long

    @Insert
    suspend fun insertItem(item: ListeCulteItemEntity): Long

    @Insert
    suspend fun insertItems(items: List<ListeCulteItemEntity>)

    @Query("DELETE FROM liste_culte_items WHERE id = :itemId")
    suspend fun deleteItem(itemId: Long)

    @Query("DELETE FROM listes_culte WHERE id = :listeId")
    suspend fun deleteListe(listeId: Long)

    @Query("UPDATE liste_culte_items SET ordre = :newOrdre WHERE id = :itemId")
    suspend fun updateItemOrdre(itemId: Long, newOrdre: Int)

    @Query("SELECT * FROM listes_culte ORDER BY createdAt ASC, id ASC")
    suspend fun getAllListes(): List<ListeCulteEntity>

    @Query("SELECT * FROM liste_culte_items ORDER BY listeId ASC, ordre ASC, id ASC")
    suspend fun getAllItems(): List<ListeCulteItemEntity>

    @Query("DELETE FROM listes_culte")
    suspend fun deleteAllListes()
}

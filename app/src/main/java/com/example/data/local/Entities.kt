package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "livres")
data class LivreEntity(
    @PrimaryKey val id: String,
    val titre: String,
    val sousTitre: String,
    val type: String, // "cantique", "reglement", "article", "bible"
    val langue: String,
    val editeur: String,
    val nombreTotalAttendu: Int,
    val estActif: Boolean = true,
    val tags: String = "",
    val preambule: String = "",
    val mentionFinale: String = "",
    val editionDate: String = "",
    val estArchive: Boolean = false,
)

@Entity(
    tableName = "categories",
    foreignKeys = [
        ForeignKey(
            entity = LivreEntity::class,
            parentColumns = ["id"],
            childColumns = ["livreId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("livreId")],
)
data class CategorieEntity(
    @PrimaryKey val id: String,
    val livreId: String,
    val numeroRomain: String,
    val ordre: Int,
    val titre: String,
    val estArchive: Boolean = false,
)

@Entity(
    tableName = "contenus",
    foreignKeys = [
        ForeignKey(
            entity = LivreEntity::class,
            parentColumns = ["id"],
            childColumns = ["livreId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CategorieEntity::class,
            parentColumns = ["id"],
            childColumns = ["categorieId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("livreId"), Index("categorieId"), Index("numero")],
)
data class ContenuEntity(
    @PrimaryKey val id: String,
    val livreId: String,
    val categorieId: String,
    val numero: Int,
    val titre: String,
    val auteur: String?,
    val pages: String,
    val texte: String,
    val tags: String,
    val estFavori: Boolean = false,
    val estNoteIncomplete: Boolean = false,
    val texteNormalise: String,
    val kind: String = "cantique", // "cantique", "article"
    val label: String = "",
    val hierarchie: String = "",
    val chapitre: String = "",
    val section: String = "",
    val noteOrigine: String? = null,
    val annotationsJson: String? = null,
    val estArchive: Boolean = false,
)

@Entity(tableName = "listes_culte")
data class ListeCulteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nom: String,
    val dateLabel: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "liste_culte_items",
    foreignKeys = [
        ForeignKey(
            entity = ListeCulteEntity::class,
            parentColumns = ["id"],
            childColumns = ["listeId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ContenuEntity::class,
            parentColumns = ["id"],
            childColumns = ["contenuId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("listeId"), Index("contenuId")],
)
data class ListeCulteItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listeId: Long,
    val contenuId: String,
    val ordre: Int,
    val note: String = "",
)

@Entity(tableName = "annonces")
data class AnnonceEntity(
    @PrimaryKey val id: String,
    val titre: String,
    val texte: String,
    val imagePath: String? = null,
    val changedAt: String,
    val estLue: Boolean = false,
)

@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey val cle: String,
    val valeur: String,
)

data class ContenuAvecMeta(
    val id: String,
    val livreId: String,
    val livreTitre: String,
    val livreType: String,
    val livreTags: String,
    val livrePreambule: String,
    val livreMentionFinale: String,
    val categorieId: String,
    val categorieRomain: String,
    val categorieTitre: String,
    val numero: Int,
    val titre: String,
    val auteur: String?,
    val pages: String,
    val texte: String,
    val tags: String,
    val estFavori: Boolean,
    val estNoteIncomplete: Boolean,
    val texteNormalise: String,
    val kind: String,
    val label: String,
    val hierarchie: String,
    val chapitre: String,
    val section: String,
    val noteOrigine: String?,
    val annotationsJson: String? = null,
    val estArchive: Boolean = false,
) {
    val isArticle: Boolean get() = kind == "article" || livreType == "reglement" || livreType == "article"
    val isBible: Boolean get() = kind == "verset" || livreType == "bible"
    val isCustomArticleDoc: Boolean get() = livreType == "article"
    val isHymn: Boolean get() = !isArticle && !isBible
    val displayLabel: String
        get() = label.ifBlank {
            when {
                isBible -> if (chapitre.isNotBlank()) "$chapitre:$numero" else "Verset $numero"
                livreType == "article" -> "Section $numero"
                isArticle -> "Article $numero"
                else -> "Cantique n° $numero"
            }
        }
    val shortDocBadge: String
        get() = when {
            livreId == "nkunga_mia_kintwadi" -> "NMK"
            livreId == "yimbila_eec" -> "YIMBILA"
            livreId == "cantique_des_chants" -> "CDC"
            livreId.contains("jeec", ignoreCase = true) -> "JEEC"
            livreId.contains("ecodi", ignoreCase = true) -> "ECODI"
            livreId.contains("cbe", ignoreCase = true) -> "CBE"
            livreId.contains("euc", ignoreCase = true) -> "EUC"
            livreId.contains("textes-fondamentaux", ignoreCase = true) -> "EEC TF"
            isBible -> "BIBLE"
            livreType == "article" -> "ARTICLE"
            isArticle -> "RÈGL."
            else -> livreTitre.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }.ifBlank { categorieRomain }
        }
    val docEditionLabel: String
        get() = when {
            livreId == "nkunga_mia_kintwadi" -> "Nkunga mia Kintwadi • Sec. $categorieRomain"
            livreId == "yimbila_eec" -> "Yimbila • Sec. $categorieRomain"
            livreId == "cantique_des_chants" -> "Cantique des chants • n° $numero"
            livreId.contains("jeec", ignoreCase = true) -> "JEEC • Juillet 2008"
            livreId.contains("ecodi", ignoreCase = true) -> "ECODI • AD 2016"
            livreId.contains("cbe", ignoreCase = true) -> "CBE • Nkayi 2001 (Éd. 2010)"
            livreId.contains("euc", ignoreCase = true) -> "EUC • Madzia 2015"
            livreId.contains("textes-fondamentaux", ignoreCase = true) -> "EEC • Synode 2011"
            isBible -> "$livreTitre • ${chapitre.ifBlank { "Ch. $categorieRomain" }}"
            livreType == "article" -> livreTitre
            isArticle -> "Règlement EEC"
            else -> "$livreTitre • Sec. $categorieRomain"
        }
}

data class CategorieAvecNombre(
    val id: String,
    val livreId: String,
    val numeroRomain: String,
    val ordre: Int,
    val titre: String,
    val estArchive: Boolean = false,
    @ColumnInfo(name = "nombreContenus") val nombreContenus: Int,
)

data class LivreAvecNombre(
    val id: String,
    val titre: String,
    val sousTitre: String,
    val type: String,
    val langue: String,
    val editeur: String,
    val nombreTotalAttendu: Int,
    val estActif: Boolean,
    val tags: String,
    val preambule: String,
    val mentionFinale: String,
    val editionDate: String,
    val estArchive: Boolean = false,
    @ColumnInfo(name = "nombreContenus") val nombreContenus: Int,
) {
    val isCustom: Boolean
        get() = tags.split(",").any { it.trim().equals("custom", ignoreCase = true) }

    val displayTags: List<String>
        get() = tags.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals("custom", ignoreCase = true) }

    val unitLabel: String
        get() = when (type) {
            "reglement" -> "articles"
            "bible" -> "versets"
            "article" -> "sections"
            else -> "cantiques"
        }

    val shortBadge: String
        get() = when {
            id == "nkunga_mia_kintwadi" -> "NMK"
            id == "yimbila_eec" -> "Yimbila"
            id == "cantique_des_chants" -> "CDC"
            id.contains("jeec", ignoreCase = true) -> "JEEC"
            id.contains("ecodi", ignoreCase = true) -> "ECODI"
            id.contains("cbe", ignoreCase = true) -> "CBE"
            id.contains("euc", ignoreCase = true) -> "EUC"
            id.contains("textes-fondamentaux", ignoreCase = true) -> "EEC TF"
            else -> titre.substringBefore("(").trim().take(12)
        }
}

data class ListeCulteAvecNombre(
    val id: Long,
    val nom: String,
    val dateLabel: String,
    val description: String,
    val createdAt: Long,
    @ColumnInfo(name = "nombreItems") val nombreItems: Int,
)

data class ListeCulteItemDetail(
    val itemId: Long,
    val listeId: Long,
    val contenuId: String,
    val ordre: Int,
    val note: String,
    val numero: Int,
    val titre: String,
    val auteur: String?,
    val categorieRomain: String,
    val kind: String = "cantique",
    val label: String = "",
    val livreId: String = "",
    val livreTitre: String = "",
    val estArchive: Boolean = false,
) {
    val shortSourceBadge: String
        get() = when {
            livreId == "nkunga_mia_kintwadi" -> "NMK"
            livreId == "yimbila_eec" -> "Yimbila"
            livreId == "cantique_des_chants" -> "CDC"
            livreTitre.isNotBlank() -> livreTitre.substringBefore("(").trim().take(10)
            else -> "Recueil"
        }
}

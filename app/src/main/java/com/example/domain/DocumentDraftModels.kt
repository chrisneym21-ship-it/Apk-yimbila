package com.example.domain

enum class DocumentTemplateType(
    val dbType: String,
    val label: String,
    val subtitle: String,
    val unitPlural: String,
    val defaultSectionName: String,
    val defaultLang: String,
) {
    RECUEIL(
        dbType = "cantique",
        label = "Recueil",
        subtitle = "Cantiques, couplets et refrains",
        unitPlural = "cantiques",
        defaultSectionName = "I. Louange et adoration",
        defaultLang = "Kikongo",
    ),
    REGLEMENT(
        dbType = "reglement",
        label = "Règlement",
        subtitle = "Titres, chapitres et articles",
        unitPlural = "articles",
        defaultSectionName = "TITRE I. Dispositions générales",
        defaultLang = "Français",
    ),
    BIBLE(
        dbType = "bible",
        label = "Texte biblique",
        subtitle = "Livre, chapitres et versets",
        unitPlural = "versets",
        defaultSectionName = "Chapitre 1",
        defaultLang = "Français",
    ),
    ARTICLE(
        dbType = "article",
        label = "Article",
        subtitle = "Étude, méditation ou note",
        unitPlural = "sections",
        defaultSectionName = "Corps de l'article",
        defaultLang = "Français",
    ),
    ;

    companion object {
        fun fromDbType(dbType: String): DocumentTemplateType =
            entries.firstOrNull { it.dbType == dbType } ?: RECUEIL
    }
}

data class CustomEntryDraft(
    val localId: String,
    val existingContenuId: String? = null,
    val numero: String = "1",
    val titre: String = "",
    val section: String = "",
    val sousSection: String = "", // chapitre (règlement) or numéro de chapitre (bible)
    val auteur: String = "",
    val texte: String = "",
    val note: String = "",
)

data class CustomDocumentDraft(
    val existingLivreId: String? = null,
    val templateType: DocumentTemplateType = DocumentTemplateType.RECUEIL,
    val titre: String = "",
    val sousTitre: String = "",
    val langue: String = templateType.defaultLang,
    val editeur: String = "",
    val editionDate: String = "",
    val tags: String = "",
    val preambule: String = "",
    val mentionFinale: String = "",
    val entries: List<CustomEntryDraft> = emptyList(),
)

package com.example.domain

import com.example.data.local.ContenuAvecMeta

sealed class LyricBlock {
    data class Verse(val number: String?, val lines: List<String>) : LyricBlock()
    data class Refrain(val lines: List<String>) : LyricBlock()
    data class ScriptureRef(val text: String) : LyricBlock()
}

object LyricsParser {
    private val verseHeaderRegex = Regex("^(\\d+)\\.\\s*(.*)$")
    private val scriptureRegex = Regex("^[A-Za-zÀ-ÿ\\s]+\\d+\\s*:\\s*\\d+(?:\\s*-\\s*\\d+)?$")

    fun parse(rawText: String): List<LyricBlock> {
        val blocks = mutableListOf<LyricBlock>()
        val stanzas = rawText.trim().split(Regex("\\n\\s*\\n+"))

        for (stanza in stanzas) {
            val lines = stanza.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue

            var currentVerseNum: String? = null
            var currentLines = mutableListOf<String>()
            var inRefrain = false

            fun flush() {
                if (currentLines.isEmpty()) return
                if (inRefrain) {
                    blocks.add(LyricBlock.Refrain(currentLines.toList()))
                } else {
                    blocks.add(LyricBlock.Verse(currentVerseNum, currentLines.toList()))
                }
                currentLines = mutableListOf()
                currentVerseNum = null
                inRefrain = false
            }

            for (idx in lines.indices) {
                val line = lines[idx]

                if (idx == lines.lastIndex && scriptureRegex.matches(line)) {
                    flush()
                    blocks.add(LyricBlock.ScriptureRef(line))
                    continue
                }

                val verseMatch = verseHeaderRegex.matchEntire(line)
                if (verseMatch != null) {
                    flush()
                    currentVerseNum = verseMatch.groupValues[1]
                    val rest = verseMatch.groupValues[2].trim()
                    if (rest.isNotEmpty()) {
                        if (rest.startsWith(":")) {
                            flush()
                            inRefrain = true
                            val cleaned = cleanRepeatMarkers(rest)
                            if (cleaned.isNotEmpty()) currentLines.add(cleaned)
                            if (rest.endsWith(":") && rest.length > 1) flush()
                        } else {
                            currentLines.add(rest)
                        }
                    }
                    continue
                }

                val startsWithColon = line.startsWith(":")
                val endsWithColon = line.endsWith(":") && !line.endsWith("vo:") && !line.endsWith("matondo:") && !line.endsWith("tuta:") && !line.endsWith("Nzitusu:")

                if (startsWithColon && !inRefrain) {
                    flush()
                    inRefrain = true
                    val cleaned = cleanRepeatMarkers(line)
                    if (cleaned.isNotEmpty()) currentLines.add(cleaned)
                    if (line.drop(1).trimEnd().endsWith(":")) {
                        flush()
                    }
                } else if (inRefrain) {
                    val cleaned = cleanRepeatMarkers(line)
                    if (cleaned.isNotEmpty()) currentLines.add(cleaned)
                    if (endsWithColon || line.endsWith(":!")) {
                        flush()
                    }
                } else {
                    currentLines.add(line)
                }
            }
            flush()
        }

        return blocks
    }

    private fun cleanRepeatMarkers(line: String): String {
        return line.trim()
            .removePrefix(":")
            .removeSuffix(":")
            .trim()
    }

    fun formatForShare(contenu: ContenuAvecMeta): String {
        if (contenu.isArticle) {
            return buildString {
                append(contenu.displayLabel)
                if (contenu.titre.isNotBlank() && contenu.titre != contenu.displayLabel) {
                    append(" — ${contenu.titre}")
                }
                append("\n")
                append("${contenu.livreTitre}\n")
                if (contenu.hierarchie.isNotBlank()) {
                    append("${contenu.hierarchie}\n")
                }
                append("────────────────\n\n")
                append(contenu.texte.trim())
                if (!contenu.noteOrigine.isNullOrBlank()) {
                    append("\n\n(Note : ${contenu.noteOrigine})")
                }
                if (contenu.livreMentionFinale.isNotBlank()) {
                    append("\n\n${contenu.livreMentionFinale}")
                }
                append("\n\n— Partagé depuis Yimbila (EEC)")
            }
        }
        val annotations = HymnAnnotationsCodec.parse(contenu.annotationsJson)
        return buildString {
            append("${contenu.numero}. ${contenu.titre}\n")
            annotations?.sousTitreLiturgique?.takeIf { it.isNotBlank() }?.let {
                append("$it\n")
            }
            if (!contenu.auteur.isNullOrBlank()) {
                append("Auteur : ${contenu.auteur}\n")
            }
            val metaParts = buildList {
                annotations?.notesGauche?.takeIf { it.isNotBlank() }?.let { add("Ton : $it") }
                annotations?.notesMusicalesAlt?.takeIf { it.isNotBlank() }?.let { add("2e ton : $it") }
                annotations?.referencesDroite?.takeIf { it.isNotBlank() }?.let { add("Réf. : $it") }
                if (annotations?.reunionJeunesse == true) add("Réunion de jeunesse (J.)")
            }
            if (metaParts.isNotEmpty()) {
                append("${metaParts.joinToString(" • ")}\n")
            }
            append("${contenu.livreTitre} • Section ${contenu.categorieRomain}\n")
            append("────────────────\n\n")
            annotations?.ligneChantSolfa?.takeIf { it.isNotBlank() }?.let {
                append("Tonic Sol-fa : $it\n\n")
            }
            val lyricsTrimmed = contenu.texte.trim()
            append(lyricsTrimmed)
            annotations?.amenFinal?.takeIf { it.isNotBlank() }?.let { amen ->
                val cleanAmen = amen.trimEnd('.')
                if (!lyricsTrimmed.endsWith(amen, ignoreCase = true) &&
                    !lyricsTrimmed.endsWith(cleanAmen, ignoreCase = true)
                ) {
                    append("\n\n$amen")
                }
            }
            if (annotations != null && annotations.referencesBibliques.isNotEmpty()) {
                append("\n\nTextes bibliques : ${annotations.referencesBibliques.joinToString(", ")}")
            } else if (!contenu.noteOrigine.isNullOrBlank()) {
                append("\n\n(${contenu.noteOrigine})")
            }
            if (annotations != null && annotations.renvoisMelodies.isNotEmpty()) {
                append("\n\nRenvois mélodiques : ${annotations.renvoisMelodies.joinToString(", ")}")
            }
            annotations?.noteVerification?.takeIf { it.isNotBlank() }?.let {
                append("\n\n(Note : $it)")
            }
            if (contenu.estNoteIncomplete) {
                append("\n\n(Note : texte partiel dans l'extrait scanné p. ${contenu.pages})")
            }
            append("\n\n— Partagé depuis Yimbila (EEC)")
        }
    }
}

package com.example.domain

import com.example.data.local.ContenuAvecMeta
import kotlin.math.abs

enum class MatchTier(val rank: Int) {
    NUMBER_EXACT(0),
    TITLE_PREFIX(1),
    TITLE_WORD_PREFIX(2),
    TITLE_CONTAINS(3),
    AUTHOR_OR_THEME(4),
    BODY_MATCH(5),
    FUZZY_CLOSE(6),
    ;
}

data class SmartSearchOutcome(
    val results: List<HymnSearchResult> = emptyList(),
    val autocompleteTitles: List<ContenuAvecMeta> = emptyList(),
    val didYouMeanSuggestions: List<String> = emptyList(),
)

data class IndexedEntry(
    val contenu: ContenuAvecMeta,
    val numberStr: String,
    val labelNorm: String,
    val titleNorm: String,
    val titleCompact: String,
    val titlePhonetic: String,
    val titleWords: List<String>,
    val titleWordCompacts: List<String>,
    val titleWordPhonetics: List<String>,
    val authorNorm: String,
    val categoryNorm: String,
    val hierarchyNorm: String,
    val tagsNorm: String,
    val bodyNorm: String,
)

private data class LexiconTerm(
    val displayWord: String,
    val norm: String,
    val compact: String,
    val phonetic: String,
    val weight: Int,
)

/**
 * Precomputed per-scope search index eliminating per-keystroke normalization
 * while delivering deterministic prefix-first A→Z ordering, instant title
 * autocomplete, and Kikongo/French Damerau-Levenshtein "Vouliez-vous dire…" suggestions.
 */
class HymnalSearchIndex private constructor(
    val size: Int,
    private val titleSortedEntries: List<IndexedEntry>,
    private val byNumber: Map<Int, List<IndexedEntry>>,
    private val titleLexicon: List<LexiconTerm>,
) {
    val allItems: List<ContenuAvecMeta> by lazy { titleSortedEntries.map { it.contenu } }

    fun search(
        rawQuery: String,
        sortOrder: SearchSortOrder = SearchSortOrder.RELEVANCE,
    ): SmartSearchOutcome {
        val query = rawQuery.trim()
        if (query.isEmpty()) {
            val base = titleSortedEntries
                .sortedWith(compareBy<IndexedEntry> { bookOrderRank(it.contenu.livreType) }.thenBy { it.contenu.numero })
                .map { HymnSearchResult(contenu = it.contenu, score = 0) }
            return SmartSearchOutcome(results = base)
        }

        val normQuery = TextNormalizer.normalize(query)
        val compactQuery = TextNormalizer.compact(query)
        val phoneticQuery = TextNormalizer.phoneticKey(query)
        val scopedMatch = scopedNumberRegex.matchEntire(query)
        val scopedPrefix = scopedMatch?.groupValues?.get(1)?.lowercase()
        val articleMatch = articlePrefixRegex.matchEntire(query)
        val numericPart = scopedMatch?.groupValues?.get(2)
            ?: articleMatch?.groupValues?.get(1)
            ?: query.filter { it.isDigit() }
        val isPureNumber = scopedMatch == null &&
            articleMatch == null &&
            query.all { it.isDigit() || it == '#' || it == ' ' } &&
            numericPart.isNotEmpty()
        val isArticleQuery = articleMatch != null || scopedPrefix?.startsWith("art") == true
        val queryTokens = normQuery.split(" ").filter { it.isNotEmpty() }

        // 1. Scoped number query (e.g. "NMK 23", "EEC 45")
        if (scopedPrefix != null && !scopedPrefix.startsWith("art")) {
            val num = numericPart.toIntOrNull()
            val hits = titleSortedEntries.mapNotNull { entry ->
                if (!matchesScope(entry.contenu, scopedPrefix)) return@mapNotNull null
                when {
                    entry.numberStr == numericPart -> HymnSearchResult(entry.contenu, 1300, entry.contenu.displayLabel, matchTier = MatchTier.NUMBER_EXACT)
                    entry.numberStr.startsWith(numericPart) -> HymnSearchResult(entry.contenu, 820 - (entry.numberStr.length - numericPart.length) * 10, entry.contenu.displayLabel, matchTier = MatchTier.NUMBER_EXACT)
                    else -> null
                }
            }.sortedWith(compareByDescending<HymnSearchResult> { it.score }.thenBy { it.contenu.numero })
            val auto = if (num != null) byNumber[num]?.filter { matchesScope(it.contenu, scopedPrefix) }?.map { it.contenu }?.take(5).orEmpty() else emptyList()
            return SmartSearchOutcome(results = hits, autocompleteTitles = auto)
        }

        // 2. Article number query (e.g. "Art. 12")
        if (isArticleQuery) {
            val hits = titleSortedEntries.mapNotNull { entry ->
                if (!entry.contenu.isArticle) return@mapNotNull null
                when {
                    entry.numberStr == numericPart -> HymnSearchResult(entry.contenu, 1200, entry.contenu.displayLabel, matchTier = MatchTier.NUMBER_EXACT)
                    entry.numberStr.startsWith(numericPart) -> HymnSearchResult(entry.contenu, 760 - (entry.numberStr.length - numericPart.length) * 10, entry.contenu.displayLabel, matchTier = MatchTier.NUMBER_EXACT)
                    else -> null
                }
            }.sortedWith(compareByDescending<HymnSearchResult> { it.score }.thenBy { it.contenu.numero })
            return SmartSearchOutcome(results = hits, autocompleteTitles = hits.take(5).map { it.contenu })
        }

        // 3. Pure numeric query (e.g. "65", "#23")
        if (isPureNumber) {
            val hits = titleSortedEntries.mapNotNull { entry ->
                when {
                    entry.numberStr == numericPart -> HymnSearchResult(entry.contenu, 1000, if (entry.contenu.isArticle) entry.contenu.displayLabel else "Numéro exact", matchTier = MatchTier.NUMBER_EXACT)
                    entry.numberStr.startsWith(numericPart) -> HymnSearchResult(entry.contenu, 780 - (entry.numberStr.length - numericPart.length) * 10, if (entry.contenu.isArticle) entry.contenu.displayLabel else "Numéro", matchTier = MatchTier.NUMBER_EXACT)
                    entry.numberStr.contains(numericPart) -> HymnSearchResult(entry.contenu, 520, if (entry.contenu.isArticle) entry.contenu.displayLabel else "Numéro", matchTier = MatchTier.NUMBER_EXACT)
                    else -> null
                }
            }.sortedWith(compareByDescending<HymnSearchResult> { it.score }.thenBy { it.contenu.numero })
            return SmartSearchOutcome(results = hits, autocompleteTitles = hits.take(5).map { it.contenu })
        }

        // 4. Alphabetical / Title-first query
        val tier1TitlePrefix = mutableListOf<HymnSearchResult>()
        val tier2WordPrefix = mutableListOf<HymnSearchResult>()
        val tier3TitleContains = mutableListOf<HymnSearchResult>()
        val tier4AuthorTheme = mutableListOf<HymnSearchResult>()
        val tier5Body = mutableListOf<HymnSearchResult>()
        val tier6Fuzzy = mutableListOf<HymnSearchResult>()

        for (entry in titleSortedEntries) {
            val c = entry.contenu

            // Embedded exact number bonus
            if (numericPart.isNotEmpty() && entry.numberStr == numericPart) {
                tier1TitlePrefix.add(
                    HymnSearchResult(c, 1050, if (c.isArticle) c.displayLabel else "Numéro exact", matchTier = MatchTier.NUMBER_EXACT)
                )
                continue
            }

            // Tier 1: Exact title start (also handles elisions like "Yikanaklisto" -> "Yikan'aklisto")
            if (normQuery.isNotEmpty() && (entry.titleNorm.startsWith(normQuery) || (compactQuery.length >= 2 && entry.titleCompact.startsWith(compactQuery)))) {
                val exact = entry.titleNorm == normQuery || entry.titleCompact == compactQuery
                tier1TitlePrefix.add(
                    HymnSearchResult(
                        contenu = c,
                        score = if (exact) 980 else 900,
                        matchReason = "Titre",
                        matchTier = MatchTier.TITLE_PREFIX,
                    )
                )
                continue
            }

            // Tier 2: Start of any word in the title (e.g. "Yesu Mvulusi" for "mv")
            val wordPrefixHit = if (compactQuery.length >= 2) {
                entry.titleWords.any { it.startsWith(normQuery) } ||
                    entry.titleWordCompacts.any { it.startsWith(compactQuery) } ||
                    (queryTokens.size > 1 && queryTokens.all { tok -> entry.titleWords.any { it.startsWith(tok) } })
            } else {
                false
            }
            if (wordPrefixHit) {
                tier2WordPrefix.add(
                    HymnSearchResult(
                        contenu = c,
                        score = 760,
                        matchReason = "Titre",
                        matchTier = MatchTier.TITLE_WORD_PREFIX,
                    )
                )
                continue
            }

            // Tier 3: Substring anywhere inside title
            if (normQuery.length >= 2 && (entry.titleNorm.contains(normQuery) || entry.titleCompact.contains(compactQuery))) {
                tier3TitleContains.add(
                    HymnSearchResult(
                        contenu = c,
                        score = 620,
                        matchReason = "Titre",
                        matchTier = MatchTier.TITLE_CONTAINS,
                    )
                )
                continue
            }

            // Tier 4: Author, category, hierarchy, label or tags
            if (normQuery.length >= 2) {
                when {
                    entry.labelNorm == normQuery -> {
                        tier4AuthorTheme.add(HymnSearchResult(c, 580, c.displayLabel, matchTier = MatchTier.AUTHOR_OR_THEME))
                        continue
                    }
                    entry.authorNorm.isNotEmpty() && entry.authorNorm.contains(normQuery) -> {
                        tier4AuthorTheme.add(HymnSearchResult(c, 460, "Auteur", matchTier = MatchTier.AUTHOR_OR_THEME))
                        continue
                    }
                    entry.hierarchyNorm.isNotBlank() && entry.hierarchyNorm.contains(normQuery) -> {
                        tier4AuthorTheme.add(
                            HymnSearchResult(
                                c,
                                410,
                                if (c.isArticle) c.hierarchie.split(">").firstOrNull()?.trim()?.take(36) ?: "Sommaire" else "Section ${c.categorieRomain}",
                                matchTier = MatchTier.AUTHOR_OR_THEME,
                            )
                        )
                        continue
                    }
                    entry.categoryNorm.contains(normQuery) -> {
                        tier4AuthorTheme.add(HymnSearchResult(c, 370, "Thème ${c.categorieRomain}", matchTier = MatchTier.AUTHOR_OR_THEME))
                        continue
                    }
                }
            }

            // Tier 5: Exact phrase inside lyrics/body
            if (normQuery.length >= 2 && entry.bodyNorm.contains(normQuery)) {
                tier5Body.add(
                    HymnSearchResult(
                        contenu = c,
                        score = 310,
                        matchReason = if (c.isArticle) "Contenu" else "Paroles",
                        matchedSnippet = extractMatchingLine(c.texte, normQuery),
                        matchTier = MatchTier.BODY_MATCH,
                    )
                )
                continue
            }

            // Multi-word exact token match across title + body
            if (queryTokens.size > 1 && queryTokens.all { tok -> tok.length < 2 || entry.titleNorm.contains(tok) || entry.bodyNorm.contains(tok) || entry.authorNorm.contains(tok) }) {
                val snippetTok = queryTokens.firstOrNull { it.length >= 2 && entry.bodyNorm.contains(it) }
                tier5Body.add(
                    HymnSearchResult(
                        contenu = c,
                        score = 260,
                        matchReason = if (c.isArticle) "Contenu" else "Paroles",
                        matchedSnippet = snippetTok?.let { extractMatchingLine(c.texte, it) },
                        matchTier = MatchTier.BODY_MATCH,
                    )
                )
                continue
            }

            // Tier 6: Fuzzy close title match (Damerau-Levenshtein + Kikongo phonetic key)
            if (compactQuery.length >= 3) {
                val fuzzyTitleScore = computeFuzzyTitleScore(entry, compactQuery, phoneticQuery, queryTokens)
                if (fuzzyTitleScore > 0) {
                    tier6Fuzzy.add(
                        HymnSearchResult(
                            contenu = c,
                            score = fuzzyTitleScore,
                            matchReason = "Proche",
                            matchTier = MatchTier.FUZZY_CLOSE,
                        )
                    )
                }
            }
        }

        // Strict alphabetical chronology within title prefix & word prefix tiers!
        // Because titleSortedEntries is already sorted A→Z, tiers 1–3 preserve natural A→Z order.
        val combined = if (sortOrder == SearchSortOrder.NUMBER) {
            (tier1TitlePrefix + tier2WordPrefix + tier3TitleContains + tier4AuthorTheme + tier5Body + tier6Fuzzy)
                .sortedWith(compareBy<HymnSearchResult> { it.contenu.numero }.thenBy { bookOrderRank(it.contenu.livreType) })
        } else {
            val sortedT1 = tier1TitlePrefix.sortedWith(compareByDescending<HymnSearchResult> { it.score >= 980 }.thenBy { it.contenu.titre.lowercase() })
            val sortedT2 = tier2WordPrefix.sortedBy { it.contenu.titre.lowercase() }
            val sortedT3 = tier3TitleContains.sortedBy { it.contenu.titre.lowercase() }
            val sortedT4 = tier4AuthorTheme.sortedWith(compareByDescending<HymnSearchResult> { it.score }.thenBy { it.contenu.titre.lowercase() })
            val sortedT5 = tier5Body.sortedWith(compareByDescending<HymnSearchResult> { it.score }.thenBy { it.contenu.titre.lowercase() })
            val sortedT6 = tier6Fuzzy.sortedWith(compareByDescending<HymnSearchResult> { it.score }.thenBy { it.contenu.titre.lowercase() })
            sortedT1 + sortedT2 + sortedT3 + sortedT4 + sortedT5 + sortedT6
        }

        // Autocomplete: up to 5 distinct titles prioritizing exact prefix A→Z, then word prefix A→Z, then close titles
        val autocomplete = (tier1TitlePrefix + tier2WordPrefix + tier3TitleContains + tier6Fuzzy)
            .distinctBy { it.contenu.id }
            .take(5)
            .map { it.contenu }

        // "Vouliez-vous dire…": show only when query has no exact title prefix hits OR has very sparse results
        val exactTitleHits = tier1TitlePrefix.size + tier2WordPrefix.size
        val didYouMean = if (compactQuery.length >= 3 && exactTitleHits == 0) {
            computeDidYouMeanSuggestions(
                normQuery = normQuery,
                compactQuery = compactQuery,
                phoneticQuery = phoneticQuery,
                fuzzyResults = tier6Fuzzy,
            )
        } else {
            emptyList()
        }

        return SmartSearchOutcome(
            results = combined,
            autocompleteTitles = autocomplete,
            didYouMeanSuggestions = didYouMean,
        )
    }

    private fun computeFuzzyTitleScore(
        entry: IndexedEntry,
        compactQuery: String,
        phoneticQuery: String,
        queryTokens: List<String>,
    ): Int {
        // Check full-title prefix distance (for typos at start of title, e.g. "mvlusi" -> "mvulusi")
        if (entry.titleCompact.length >= 3) {
            val maxDist = if (compactQuery.length >= 6) 2 else 1
            val prefixSlice = entry.titleCompact.take(compactQuery.length.coerceAtMost(entry.titleCompact.length))
            val dist = TextNormalizer.damerauLevenshtein(compactQuery, prefixSlice, maxDist)
            if (dist <= maxDist) {
                return 220 - dist * 40
            }
            if (phoneticQuery.length >= 3) {
                val phSlice = entry.titlePhonetic.take(phoneticQuery.length.coerceAtMost(entry.titlePhonetic.length))
                if (phSlice == phoneticQuery) {
                    return 210
                }
            }
        }

        // Check single word inside title
        if (queryTokens.size == 1) {
            val tok = compactQuery
            val maxDist = if (tok.length >= 7) 2 else 1
            for (idx in entry.titleWordCompacts.indices) {
                val wc = entry.titleWordCompacts[idx]
                if (wc.length < 3 || abs(wc.length - tok.length) > maxDist) continue
                val dist = TextNormalizer.damerauLevenshtein(tok, wc, maxDist)
                if (dist <= maxDist) {
                    return 170 - dist * 35
                }
                if (phoneticQuery.length >= 3 && entry.titleWordPhonetics[idx] == phoneticQuery) {
                    return 165
                }
            }
        } else if (queryTokens.size > 1) {
            var matched = 0
            for (rawTok in queryTokens) {
                if (rawTok.length < 2) continue
                val tok = TextNormalizer.compact(rawTok)
                val maxDist = if (tok.length >= 6) 2 else 1
                val hit = entry.titleWordCompacts.any { wc ->
                    wc.startsWith(tok) || (wc.length >= 3 && TextNormalizer.damerauLevenshtein(tok, wc, maxDist) <= maxDist)
                }
                if (hit) matched++
            }
            if (matched >= queryTokens.size) {
                return 190
            }
        }
        return 0
    }

    private fun computeDidYouMeanSuggestions(
        normQuery: String,
        compactQuery: String,
        phoneticQuery: String,
        fuzzyResults: List<HymnSearchResult>,
    ): List<String> {
        val suggestions = linkedSetOf<String>()
        val maxDist = if (compactQuery.length >= 6) 2 else 1

        // 1. Best lexicon word matches (fast Kikongo/French vocabulary correction)
        val wordCandidates = titleLexicon.mapNotNull { term ->
            if (term.norm == normQuery || term.compact == compactQuery) return@mapNotNull null
            if (abs(term.compact.length - compactQuery.length) > maxDist) return@mapNotNull null
            val dist = TextNormalizer.damerauLevenshtein(compactQuery, term.compact, maxDist)
            val phMatch = phoneticQuery.length >= 3 && term.phonetic == phoneticQuery
            if (dist <= maxDist || phMatch) {
                val rankScore = (if (phMatch) 50 else 0) + (3 - dist) * 40 + term.weight.coerceAtMost(20) +
                    (if (term.compact.firstOrNull() == compactQuery.firstOrNull()) 15 else 0)
                term.displayWord to rankScore
            } else {
                null
            }
        }
            .sortedByDescending { it.second }
            .take(3)

        wordCandidates.forEach { suggestions.add(it.first) }

        // 2. Fallback to the closest matching title itself if lexicon gave fewer than 2 ideas
        if (suggestions.size < 2) {
            fuzzyResults.sortedByDescending { it.score }
                .take(3)
                .forEach { res ->
                    val shortTitle = res.contenu.titre.trim()
                    if (shortTitle.isNotBlank()) suggestions.add(shortTitle)
                }
        }

        return suggestions.take(3)
    }

    companion object {
        private val articlePrefixRegex = Regex("^(?:art(?:icle)?\\.?\\s*)(\\d+)$", RegexOption.IGNORE_CASE)
        private val scopedNumberRegex = Regex(
            "^(ecodi|jeec|cbe|euc|eec|nmk|nkunga|kintwadi|cdc|yimbila|cantique|cant|art(?:icle)?\\.?)\\s*(?:n[°o]?\\s*)?(\\d+)$",
            RegexOption.IGNORE_CASE,
        )

        val EMPTY = HymnalSearchIndex(
            size = 0,
            titleSortedEntries = emptyList(),
            byNumber = emptyMap(),
            titleLexicon = emptyList(),
        )

        fun build(items: List<ContenuAvecMeta>): HymnalSearchIndex {
            if (items.isEmpty()) return EMPTY

            val lexiconMap = mutableMapOf<String, MutablePair>()
            val entries = items.map { item ->
                val tNorm = TextNormalizer.normalize(item.titre)
                val tCompact = TextNormalizer.compact(item.titre)
                val tPhonetic = TextNormalizer.phoneticKey(item.titre)
                val tWords = tNorm.split(" ").filter { it.isNotEmpty() }
                val tWordCompacts = item.titre
                    .split(Regex("[\\s,.;:!?()]+"))
                    .map { TextNormalizer.compact(it) }
                    .filter { it.isNotEmpty() }
                val tWordPhonetics = tWordCompacts.map { TextNormalizer.phoneticKey(it) }

                // Populate lightweight title lexicon for "Vouliez-vous dire…"
                item.titre.split(Regex("[\\s,.;:!?()—–\"«»]+")).forEach { rawWord ->
                    val cleaned = rawWord.trim(' ', '\'', '’', '-', '°')
                    val wn = TextNormalizer.normalize(cleaned)
                    if (wn.length >= 3) {
                        val wc = TextNormalizer.compact(cleaned)
                        val existing = lexiconMap[wc]
                        if (existing == null) {
                            lexiconMap[wc] = MutablePair(cleaned, 2)
                        } else {
                            existing.weight += 2
                        }
                    }
                }

                IndexedEntry(
                    contenu = item,
                    numberStr = item.numero.toString(),
                    labelNorm = TextNormalizer.normalize(item.displayLabel),
                    titleNorm = tNorm,
                    titleCompact = tCompact,
                    titlePhonetic = tPhonetic,
                    titleWords = tWords,
                    titleWordCompacts = tWordCompacts,
                    titleWordPhonetics = tWordPhonetics,
                    authorNorm = TextNormalizer.normalize(item.auteur.orEmpty()),
                    categoryNorm = TextNormalizer.normalize("${item.categorieRomain} ${item.categorieTitre}"),
                    hierarchyNorm = TextNormalizer.normalize("${item.hierarchie} ${item.chapitre} ${item.section}"),
                    tagsNorm = TextNormalizer.normalize("${item.tags} ${item.livreTags} ${item.livreTitre}"),
                    bodyNorm = item.texteNormalise,
                )
            }

            // Sort once alphabetically by normalized title for blazing-fast A→Z prefix order
            val sortedByTitle = entries.sortedWith(
                compareBy<IndexedEntry> { it.titleNorm }
                    .thenBy { it.contenu.numero }
            )

            val byNum = sortedByTitle.groupBy { it.contenu.numero }
            val lexicon = lexiconMap.entries.map { (compact, pair) ->
                LexiconTerm(
                    displayWord = pair.display,
                    norm = TextNormalizer.normalize(pair.display),
                    compact = compact,
                    phonetic = TextNormalizer.phoneticKey(pair.display),
                    weight = pair.weight,
                )
            }

            return HymnalSearchIndex(
                size = entries.size,
                titleSortedEntries = sortedByTitle,
                byNumber = byNum,
                titleLexicon = lexicon,
            )
        }

        private data class MutablePair(val display: String, var weight: Int)

        private fun matchesScope(item: ContenuAvecMeta, scopedPrefix: String): Boolean = when {
            scopedPrefix == "ecodi" -> item.livreId.contains("ecodi", ignoreCase = true)
            scopedPrefix == "jeec" -> item.livreId.contains("jeec", ignoreCase = true)
            scopedPrefix == "cbe" -> item.livreId.contains("cbe", ignoreCase = true)
            scopedPrefix == "euc" -> item.livreId.contains("euc", ignoreCase = true)
            scopedPrefix == "eec" -> item.livreId == "eec-textes-fondamentaux-2011"
            scopedPrefix == "nmk" || scopedPrefix == "nkunga" || scopedPrefix == "kintwadi" ->
                item.livreId == "nkunga_mia_kintwadi"
            scopedPrefix == "cdc" -> item.livreId == "cantique_des_chants"
            scopedPrefix == "yimbila" -> item.livreId == "yimbila_eec"
            scopedPrefix.startsWith("cant") -> !item.isArticle
            else -> true
        }

        private fun bookOrderRank(type: String): Int = when (type) {
            "cantique" -> 0
            "bible" -> 1
            "reglement" -> 2
            else -> 3
        }

        private fun extractMatchingLine(texte: String, normalizedNeedle: String): String? {
            if (normalizedNeedle.isBlank()) return null
            return texte.lineSequence()
                .map { it.trim() }
                .firstOrNull { line ->
                    line.isNotBlank() && TextNormalizer.normalize(line).contains(normalizedNeedle)
                }
                ?.replace(Regex("^:+\\s*|\\s*:+$"), "")
                ?.take(96)
        }
    }
}

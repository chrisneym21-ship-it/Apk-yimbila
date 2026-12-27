package com.example.domain

import com.example.data.local.ContenuAvecMeta
import com.example.data.local.LivreAvecNombre

enum class SearchDisplayMode {
    GROUPED,
    MIXED,
}

enum class SearchSortOrder {
    RELEVANCE,
    NUMBER,
}

data class HymnSearchResult(
    val contenu: ContenuAvecMeta,
    val score: Int,
    val matchReason: String? = null,
    val matchedSnippet: String? = null,
    val matchTier: MatchTier = MatchTier.BODY_MATCH,
)

data class DocumentSearchGroup(
    val livre: LivreAvecNombre,
    val results: List<HymnSearchResult>,
)

data class SearchFacetSummary(
    val totalAll: Int = 0,
    val totalCantiques: Int = 0,
    val totalReglements: Int = 0,
    val countByLivreId: Map<String, Int> = emptyMap(),
)

object HymnSearchEngine {
    fun extractQueryTokens(rawQuery: String): List<String> {
        val norm = TextNormalizer.normalize(rawQuery.trim())
        if (norm.isBlank()) return emptyList()
        return norm.split(" ")
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinct()
    }

    /**
     * Full smart search returning alphabetical prefix-first results,
     * title autocomplete candidates, and typo suggestions.
     */
    fun searchSmart(
        items: List<ContenuAvecMeta>,
        rawQuery: String,
        sortOrder: SearchSortOrder = SearchSortOrder.RELEVANCE,
    ): SmartSearchOutcome {
        return HymnalSearchIndex.build(items).search(rawQuery, sortOrder)
    }

    /**
     * Scores all items matching [rawQuery] using the precomputed-style
     * alphabetical prefix-first ranking from [HymnalSearchIndex].
     */
    fun searchAll(
        items: List<ContenuAvecMeta>,
        rawQuery: String,
    ): List<HymnSearchResult> {
        return HymnalSearchIndex.build(items).search(rawQuery, SearchSortOrder.RELEVANCE).results
    }

    fun computeFacets(
        unfilteredQueryResults: List<HymnSearchResult>,
        livres: List<LivreAvecNombre>,
    ): SearchFacetSummary {
        val countByLivre = mutableMapOf<String, Int>()
        livres.forEach { countByLivre[it.id] = 0 }
        var cantiques = 0
        var reglements = 0

        for (res in unfilteredQueryResults) {
            val c = res.contenu
            countByLivre[c.livreId] = (countByLivre[c.livreId] ?: 0) + 1
            when (c.livreType) {
                "cantique" -> cantiques++
                "reglement" -> reglements++
            }
        }

        return SearchFacetSummary(
            totalAll = unfilteredQueryResults.size,
            totalCantiques = cantiques,
            totalReglements = reglements,
            countByLivreId = countByLivre,
        )
    }

    fun filterAndSort(
        unfilteredQueryResults: List<HymnSearchResult>,
        selectedLivreIds: Set<String>,
        sortOrder: SearchSortOrder,
        hasActiveQuery: Boolean,
    ): List<HymnSearchResult> {
        val filtered = if (selectedLivreIds.isEmpty()) {
            unfilteredQueryResults
        } else {
            unfilteredQueryResults.filter { it.contenu.livreId in selectedLivreIds }
        }

        return when {
            sortOrder == SearchSortOrder.NUMBER || !hasActiveQuery -> filtered.sortedWith(
                compareBy<HymnSearchResult> { bookOrderRank(it.contenu.livreType) }
                    .thenBy { it.contenu.numero }
                    .thenBy { it.contenu.livreTitre }
            )
            else -> filtered.sortedWith(
                compareBy<HymnSearchResult> { it.matchTier.rank }
                    .thenByDescending {
                        if (it.matchTier == MatchTier.TITLE_PREFIX ||
                            it.matchTier == MatchTier.TITLE_WORD_PREFIX ||
                            it.matchTier == MatchTier.TITLE_CONTAINS
                        ) {
                            if (it.score >= 980) 1 else 0
                        } else {
                            it.score
                        }
                    }
                    .thenBy { it.contenu.titre.lowercase() }
                    .thenBy { it.contenu.numero }
            )
        }
    }

    fun groupByLivre(
        results: List<HymnSearchResult>,
        livres: List<LivreAvecNombre>,
        sortOrder: SearchSortOrder,
        hasActiveQuery: Boolean,
    ): List<DocumentSearchGroup> {
        val grouped = results.groupBy { it.contenu.livreId }
        val orderedGroups = livres.mapNotNull { livre ->
            val items = grouped[livre.id] ?: return@mapNotNull null
            if (items.isEmpty()) return@mapNotNull null
            val sortedItems = if (sortOrder == SearchSortOrder.NUMBER || !hasActiveQuery) {
                items.sortedBy { it.contenu.numero }
            } else {
                filterAndSort(items, emptySet(), SearchSortOrder.RELEVANCE, hasActiveQuery = true)
            }
            DocumentSearchGroup(livre = livre, results = sortedItems)
        }

        return if (hasActiveQuery && sortOrder == SearchSortOrder.RELEVANCE) {
            orderedGroups.sortedWith(
                compareBy<DocumentSearchGroup> { grp -> grp.results.minOfOrNull { it.matchTier.rank } ?: Int.MAX_VALUE }
                    .thenByDescending { grp -> grp.results.maxOfOrNull { it.score } ?: 0 }
            )
        } else {
            orderedGroups
        }
    }

    fun findQuickJumpMatches(
        items: List<ContenuAvecMeta>,
        numero: Int,
        preferredLivreId: String?,
    ): List<ContenuAvecMeta> {
        return items.filter { it.numero == numero }
            .sortedWith(
                compareByDescending<ContenuAvecMeta> { it.livreId == preferredLivreId }
                    .thenBy { bookOrderRank(it.livreType) }
                    .thenBy { it.livreTitre }
            )
    }

    /**
     * Quick jump helper supporting both numeric references and title prefixes.
     */
    fun findQuickJumpSmart(
        index: HymnalSearchIndex,
        rawQuery: String,
        preferredLivreId: String?,
    ): SmartSearchOutcome {
        val outcome = index.search(rawQuery, SearchSortOrder.RELEVANCE)
        if (preferredLivreId.isNullOrBlank() || outcome.results.isEmpty()) return outcome
        val isPureDigits = rawQuery.trim().all { it.isDigit() || it == '#' || it == ' ' } &&
            rawQuery.any { it.isDigit() }
        val ordered = if (isPureDigits) {
            outcome.results.sortedWith(
                compareBy<HymnSearchResult> { it.matchTier.rank }
                    .thenByDescending { it.score }
                    .thenByDescending { it.contenu.livreId == preferredLivreId }
                    .thenBy { it.contenu.numero }
            )
        } else {
            outcome.results
        }
        return outcome.copy(results = ordered)
    }

    /**
     * Finds character ranges in [original] matching any token in [rawQuery] or
     * compact/elided prefix (e.g., "yikanak" inside "Yikan'aklisto, do !"),
     * ignoring diacritics and case.
     */
    fun findHighlightRanges(original: String, rawQuery: String): List<IntRange> {
        val query = rawQuery.trim()
        if (query.isBlank() || original.isBlank()) return emptyList()

        val prefixRange = findPrefixHighlightRanges(original, query)
        if (prefixRange.isNotEmpty()) return prefixRange

        val tokens = extractQueryTokens(query).ifEmpty {
            val digits = query.filter { it.isDigit() }
            if (digits.isNotEmpty()) listOf(digits) else emptyList()
        }
        if (tokens.isEmpty()) return emptyList()

        val normChars = StringBuilder(original.length)
        val mapToOrig = ArrayList<Int>(original.length)
        for (i in original.indices) {
            val chNorm = TextNormalizer.normalize(original[i].toString())
            for (nc in chNorm) {
                normChars.append(nc)
                mapToOrig.add(i)
            }
        }
        val normStr = normChars.toString()
        val ranges = mutableListOf<IntRange>()

        for (token in tokens) {
            var start = 0
            while (start < normStr.length) {
                val idx = normStr.indexOf(token, startIndex = start)
                if (idx < 0) break
                val endIdx = idx + token.length - 1
                if (idx in mapToOrig.indices && endIdx in mapToOrig.indices) {
                    ranges.add(mapToOrig[idx]..mapToOrig[endIdx])
                }
                start = idx + token.length
            }
        }
        return ranges.sortedBy { it.first }
    }

    /**
     * Highlights leading title prefix or word-start prefix, handling Kikongo
     * apostrophe elisions via compact index mapping.
     */
    fun findPrefixHighlightRanges(original: String, rawQuery: String): List<IntRange> {
        val query = rawQuery.trim()
        if (query.isBlank() || original.isBlank()) return emptyList()

        val compactNeedle = TextNormalizer.compact(query)
        if (compactNeedle.isEmpty()) return emptyList()

        val compactChars = StringBuilder(original.length)
        val mapToOrig = ArrayList<Int>(original.length)
        for (i in original.indices) {
            val c = TextNormalizer.compact(original[i].toString())
            for (ch in c) {
                compactChars.append(ch)
                mapToOrig.add(i)
            }
        }
        val compactStr = compactChars.toString()
        if (compactStr.startsWith(compactNeedle)) {
            val endIdx = (compactNeedle.length - 1).coerceAtMost(mapToOrig.lastIndex)
            return listOf(mapToOrig[0]..mapToOrig[endIdx])
        }

        // Check normalized word prefix
        val normQuery = TextNormalizer.normalize(query)
        if (normQuery.length >= 2) {
            val normChars = StringBuilder(original.length)
            val normMap = ArrayList<Int>(original.length)
            for (i in original.indices) {
                val chNorm = TextNormalizer.normalize(original[i].toString())
                for (nc in chNorm) {
                    normChars.append(nc)
                    normMap.add(i)
                }
            }
            val normStr = normChars.toString()
            val wordBoundaryIdx = run {
                var idx = normStr.indexOf(normQuery)
                while (idx >= 0) {
                    if (idx == 0 || normStr[idx - 1] == ' ') return@run idx
                    idx = normStr.indexOf(normQuery, startIndex = idx + 1)
                }
                -1
            }
            if (wordBoundaryIdx >= 0) {
                val endIdx = (wordBoundaryIdx + normQuery.length - 1).coerceAtMost(normMap.lastIndex)
                return listOf(normMap[wordBoundaryIdx]..normMap[endIdx])
            }
        }

        return emptyList()
    }

    private fun bookOrderRank(type: String): Int = when (type) {
        "cantique" -> 0
        "reglement" -> 1
        "bible" -> 2
        else -> 3
    }
}

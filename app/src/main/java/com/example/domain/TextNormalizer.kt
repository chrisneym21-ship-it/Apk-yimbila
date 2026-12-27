package com.example.domain

import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

object TextNormalizer {
    private val combiningMarks = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val nonAlnum = Regex("[^a-z0-9\\s]+")
    private val nonAlnumCompact = Regex("[^a-z0-9]+")
    private val whitespace = Regex("\\s+")
    private val repeatedChars = Regex("(.)\\1+")

    fun normalize(input: String): String {
        if (input.isEmpty()) return ""
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return decomposed
            .replace(combiningMarks, "")
            .lowercase(Locale.ROOT)
            .replace(nonAlnum, " ")
            .replace(whitespace, " ")
            .trim()
    }

    /**
     * Compact key removing spaces, apostrophes, and punctuation so
     * Kikongo elisions like "Yikan'aklisto" match "yikanaklisto".
     */
    fun compact(input: String): String {
        if (input.isEmpty()) return ""
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return decomposed
            .replace(combiningMarks, "")
            .lowercase(Locale.ROOT)
            .replace(nonAlnumCompact, "")
    }

    /**
     * Lightweight Kikongo / French phonetic skeleton used strictly for
     * typo suggestions ("Vouliez-vous dire…").
     */
    fun phoneticKey(input: String): String {
        val base = compact(input)
        if (base.isEmpty()) return ""
        val folded = base
            .replace("ph", "f")
            .replace("qu", "k")
            .replace('c', 'k')
            .replace('y', 'i')
            .replace('w', 'u')
            .replace('z', 's')
        return folded.replace(repeatedChars, "$1")
    }

    /**
     * Optimal String Alignment (Damerau-Levenshtein) distance with early exit
     * when minimum possible distance exceeds [maxDistance]. Handles insertions,
     * deletions, substitutions, and adjacent transpositions ("muvlusi" <-> "mvulusi").
     */
    fun damerauLevenshtein(a: String, b: String, maxDistance: Int = 2): Int {
        if (a == b) return 0
        if (abs(a.length - b.length) > maxDistance) return maxDistance + 1
        val lenA = a.length
        val lenB = b.length
        if (lenA == 0) return lenB
        if (lenB == 0) return lenA

        val dp = Array(lenA + 1) { IntArray(lenB + 1) }
        for (i in 0..lenA) dp[i][0] = i
        for (j in 0..lenB) dp[0][j] = j

        for (i in 1..lenA) {
            var rowMin = Int.MAX_VALUE
            for (j in 1..lenB) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var value = min(
                    min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                    dp[i - 1][j - 1] + cost,
                )
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    value = min(value, dp[i - 2][j - 2] + 1)
                }
                dp[i][j] = value
                if (value < rowMin) rowMin = value
            }
            if (rowMin > maxDistance) return maxDistance + 1
        }
        return dp[lenA][lenB]
    }
}

package com.shelfscout.domain.search

import com.shelfscout.recognition.text.TextNormalizer

/** Where a search suggestion came from. Declaration order is the priority when two sources offer the same text. */
enum class SuggestionSource { History, Wishlist, Found, Online }

data class Suggestion(val text: String, val source: SuggestionSource)

/**
 * Pure logic for the Discover suggestion dropdown: which suggestions match, how they rank, and how
 * duplicates and list length are limited. Has no Android dependencies so it can be unit tested on the JVM.
 */
object SuggestionMerger {
    const val MinQueryLength = 2
    const val MaxLocal = 6
    const val MaxOnline = 5

    private const val MinCorrectionLength = 4
    private const val MinCorrectionSimilarity = 0.65f

    /**
     * Dropdown rows for [query]: matching on-device suggestions first (ranked by match position, then by
     * source priority), then up to [MaxOnline] online suggestions. Text that appears twice (ignoring case
     * and accents) is shown once, under its highest-priority source. Empty when the query is too short.
     */
    fun merge(query: String, local: List<Suggestion>, online: List<Suggestion>): List<Suggestion> {
        val needle = TextNormalizer.normalize(query)
        if (needle.length < MinQueryLength) return emptyList()

        val ranked = local
            .mapNotNull { s ->
                val key = TextNormalizer.normalize(s.text)
                if (key.isNotEmpty() && key.contains(needle)) Triple(s, key, rank(key, needle)) else null
            }
            .sortedWith(compareBy<Triple<Suggestion, String, Int>>({ it.third }, { it.first.source.ordinal }))

        val seen = HashSet<String>()
        val result = ArrayList<Suggestion>()
        for ((suggestion, key, _) in ranked) {
            if (result.size == MaxLocal) break
            if (seen.add(key)) result.add(suggestion)
        }

        var onlineTaken = 0
        for (s in online) {
            if (onlineTaken == MaxOnline) break
            val key = TextNormalizer.normalize(s.text)
            if (key.isEmpty() || !seen.add(key)) continue
            result.add(s)
            onlineTaken++
        }
        return result
    }

    /** 0 = text starts with the query, 1 = a later word starts with it, 2 = query appears inside a word. */
    private fun rank(key: String, needle: String): Int = when {
        key.startsWith(needle) -> 0
        key.contains(" $needle") -> 1
        else -> 2
    }

    /**
     * A corrected spelling of [query] when some of its words are close to, but not among, the words in
     * [vocabulary] (titles and authors the user knows). Null when nothing needs correcting.
     */
    fun didYouMean(query: String, vocabulary: List<String>): String? {
        val words = TextNormalizer.normalize(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return null
        val known = vocabulary.flatMap { TextNormalizer.normalize(it).split(' ') }
            .filter { it.length >= 3 }
            .distinct()
        if (known.isEmpty()) return null

        var changed = false
        val corrected = words.map { word ->
            if (word.length < MinCorrectionLength || word in known) return@map word
            val best = known.maxByOrNull { TextNormalizer.wordSimilarity(word, it) } ?: return@map word
            if (TextNormalizer.wordSimilarity(word, best) >= MinCorrectionSimilarity) {
                changed = true
                best
            } else {
                word
            }
        }
        return if (changed) corrected.joinToString(" ") else null
    }

    /**
     * The character range of [text] that matches [query], ignoring case and accents, for highlighting.
     * Null when there is no match to show.
     */
    fun matchRange(text: String, query: String): IntRange? {
        val needle = fold(query.trim()).text
        if (needle.isEmpty()) return null
        val folded = fold(text)
        val start = folded.text.indexOf(needle)
        if (start < 0) return null
        return folded.origin[start]..folded.origin[start + needle.length - 1]
    }

    private class Folded(val text: String, val origin: IntArray)

    /** Lowercases and strips accents per character, remembering which original character each output char came from. */
    private fun fold(s: String): Folded {
        val out = StringBuilder()
        val origin = ArrayList<Int>()
        s.forEachIndexed { index, c ->
            val folded = java.text.Normalizer.normalize(c.toString(), java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "")
                .lowercase()
            for (fc in folded) {
                out.append(fc)
                origin.add(index)
            }
        }
        return Folded(out.toString(), origin.toIntArray())
    }
}

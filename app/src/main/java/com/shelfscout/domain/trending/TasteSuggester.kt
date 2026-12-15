package com.shelfscout.domain.trending

/**
 * Pure logic for "Suggested for you" on the Trending tab. Counts how often each genre or mood is opened,
 * and picks the most-opened one. No Android code, so it is unit tested on the JVM.
 *
 * Counts are stored as one text value, for example "Fantasy:3,Mystery:1".
 */
object TasteSuggester {

    /** Reads a stored value into taste name to count. Bad or empty entries are skipped. */
    fun parse(raw: String?): Map<String, Int> =
        raw.orEmpty().split(',').mapNotNull { part ->
            val name = part.substringBefore(':').trim()
            val count = part.substringAfter(':', "").trim().toIntOrNull()
            if (name.isEmpty() || count == null || count <= 0) null else name to count
        }.toMap()

    /** Writes counts back to the stored text format. */
    fun format(counts: Map<String, Int>): String =
        counts.entries.filter { it.value > 0 }.joinToString(",") { "${it.key}:${it.value}" }

    /** Returns the stored value with one more view of [name]. */
    fun bump(raw: String?, name: String): String {
        val counts = parse(raw).toMutableMap()
        counts[name] = (counts[name] ?: 0) + 1
        return format(counts)
    }

    /**
     * The taste opened most often. Only names in [order] count (so a removed taste is ignored).
     * Ties go to the one listed first in [order]. Returns null when nothing has been opened.
     */
    fun topTaste(counts: Map<String, Int>, order: List<String>): String? =
        counts.entries
            .filter { it.key in order && it.value > 0 }
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { order.indexOf(it.key) })
            .firstOrNull()?.key
}

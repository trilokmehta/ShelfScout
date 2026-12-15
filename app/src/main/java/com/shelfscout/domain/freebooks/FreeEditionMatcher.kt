package com.shelfscout.domain.freebooks

import com.shelfscout.recognition.text.TextNormalizer

/**
 * Decides whether a free text is the same book as a title the user is looking at. Titles must agree
 * closely and at least one author's surname must match. Uses the same text matching as the scanner.
 */
object FreeEditionMatcher {
    private const val MinTitleCoverage = 0.9f
    private const val MinAuthorSimilarity = 0.85f
    const val MinScore = 0.85f

    /** Best free edition for ([title], [authors]), or null when nothing is a confident match. */
    fun findBest(title: String, authors: List<String>, candidates: List<FreeBook>): FreeBook? =
        candidates
            .filter { it.hasText || it.externalUrl != null }
            .map { it to score(title, authors, it) }
            .filter { it.second >= MinScore }
            .maxByOrNull { it.second }
            ?.first

    fun score(title: String, authors: List<String>, candidate: FreeBook): Float {
        val wanted = normalizeTitle(title)
        val found = normalizeTitle(candidate.title)
        if (wanted.isEmpty() || found.isEmpty()) return 0f
        val titleScore = minOf(TextNormalizer.coverage(wanted, found), TextNormalizer.coverage(found, wanted))
        if (titleScore < MinTitleCoverage) return 0f
        val authorScore = if (authorMatches(authors, candidate.authors)) 1f else 0f
        return 0.6f * titleScore + 0.4f * authorScore
    }

    internal fun normalizeTitle(title: String): String =
        TextNormalizer.normalize(title.substringBefore(":").substringBefore(" - "))

    /** Surname of an author name, in "Surname, Given" or "Given Surname" form, normalized. */
    internal fun surname(name: String): String {
        val raw = if (name.contains(",")) name.substringBefore(",") else name.trim().split(Regex("\\s+")).lastOrNull().orEmpty()
        return TextNormalizer.normalize(raw)
    }

    private fun authorMatches(wanted: List<String>, found: List<String>): Boolean {
        val wantedNames = wanted.map(::surname).filter { it.isNotEmpty() }
        val foundNames = found.map(::surname).filter { it.isNotEmpty() }
        if (wantedNames.isEmpty() || foundNames.isEmpty()) return false
        return wantedNames.any { w -> foundNames.any { f -> TextNormalizer.wordSimilarity(w, f) >= MinAuthorSimilarity } }
    }
}

package com.shelfscout.recognition.text

object TextNormalizer {
    private val stopWords = setOf("the", "a", "an", "of", "and", "to", "in", "on", "for")

    fun normalize(text: String): String =
        java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")

    fun tokens(text: String, significantOnly: Boolean = true): List<String> =
        normalize(text).split(" ").filter { it.isNotEmpty() && (!significantOnly || (it.length >= 2 && it !in stopWords)) }

    /** 0..1 similarity of two single words. */
    fun wordSimilarity(a: String, b: String): Float {
        if (a == b) return 1f
        if (a.isEmpty() || b.isEmpty()) return 0f
        val dist = levenshtein(a, b)
        return 1f - dist.toFloat() / maxOf(a.length, b.length)
    }

    /**
     * Fraction (0..1, weighted by word length) of the words in [needle] that appear, allowing small
     * OCR typos, somewhere in [haystack].
     */
    fun coverage(needle: String, haystack: String): Float {
        val needleTokens = tokens(needle)
        if (needleTokens.isEmpty()) return 0f
        val hayTokens = tokens(haystack, significantOnly = false)
        if (hayTokens.isEmpty()) return 0f
        var total = 0f
        var hit = 0f
        for (t in needleTokens) {
            val w = t.length.toFloat()
            total += w
            val threshold = if (t.length <= 3) 1f else if (t.length <= 5) 0.8f else 0.75f
            val best = hayTokens.maxOf { wordSimilarity(t, it) }
            if (best >= threshold) hit += w * best
        }
        return if (total == 0f) 0f else hit / total
    }

    /** Kept for compatibility: symmetric similarity of two whole strings. */
    fun similarity(a: String, b: String): Float {
        val na = normalize(a)
        val nb = normalize(b)
        if (na.isEmpty() || nb.isEmpty()) return 0f
        if (na == nb) return 1f
        return maxOf(coverage(a, b), coverage(b, a)).coerceAtMost(0.99f)
    }

    private fun levenshtein(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(prev[j] + 1, curr[j - 1] + 1, prev[j - 1] + cost)
            }
            val tmp = prev; prev = curr; curr = tmp
        }
        return prev[b.length]
    }
}

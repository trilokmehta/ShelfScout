package com.shelfscout.recognition.match

import com.shelfscout.recognition.model.BookReference
import com.shelfscout.recognition.model.MatchLevel
import com.shelfscout.recognition.model.MatchResult
import com.shelfscout.recognition.model.TextBox
import com.shelfscout.recognition.text.TextNormalizer

class WishlistMatcher(
    private val books: List<BookReference>,
    private val normalizer: TextNormalizer = TextNormalizer
) {
    fun findMatches(textBoxes: List<TextBox>, candidates: List<BookReference> = books): List<MatchResult> {
        if (textBoxes.isEmpty()) return emptyList()
        val ocrText = textBoxes.joinToString(" ") { it.text }
        return candidates.mapNotNull { book ->
            val titleScore = normalizer.coverage(book.title, ocrText)
            if (titleScore < 0.6f) {
                if (!isbnMatches(book, ocrText)) return@mapNotNull null
            }
            val authorScore = book.authors.maxOfOrNull { normalizer.coverage(lastNames(it), ocrText) } ?: 0f
            val isbn = isbnMatches(book, ocrText)
            val confidence = when {
                isbn -> 100f
                else -> (titleScore * 85f + authorScore * 15f).coerceAtMost(99f)
            }
            val level = when {
                confidence >= STRONG -> MatchLevel.Strong
                confidence >= POSSIBLE -> MatchLevel.Possible
                else -> MatchLevel.None
            }
            if (level == MatchLevel.None) return@mapNotNull null
            val allTokens = normalizer.tokens(book.title)
            val titleTokens = allTokens.filter { it.length >= 4 }.ifEmpty { allTokens }
            val titleBoxes = textBoxes.filter { box ->
                val t = normalizer.tokens(box.text, significantOnly = false)
                titleTokens.any { tt -> t.any { normalizer.wordSimilarity(tt, it) >= 0.85f } }
            }
            val boxes = clusterAroundBest(titleBoxes)
            MatchResult(book.id, book.title, book.authors, confidence, level, boxes, "ocr")
        }.sortedByDescending { it.confidence }
    }

    /** Keeps the boxes near the largest one so unrelated text elsewhere in the frame is ignored. */
    private fun clusterAroundBest(boxes: List<TextBox>): List<TextBox> {
        if (boxes.size <= 1) return boxes
        val anchor = boxes.maxBy { (it.right - it.left) * (it.bottom - it.top) }
        val ax = (anchor.left + anchor.right) / 2
        val ay = (anchor.top + anchor.bottom) / 2
        return boxes.filter {
            val cx = (it.left + it.right) / 2
            val cy = (it.top + it.bottom) / 2
            kotlin.math.abs(cx - ax) < 0.13f && kotlin.math.abs(cy - ay) < 0.3f
        }
    }

    private fun lastNames(author: String): String =
        normalizer.tokens(author).filter { it.length > 2 }.takeLast(2).joinToString(" ")

    private fun isbnMatches(book: BookReference, ocrText: String): Boolean {
        val digits = ocrText.filter { it.isDigit() }
        val isbn13 = book.isbn13?.filter { it.isDigit() }?.takeIf { it.length == 13 }
        val isbn10 = book.isbn10?.filter { it.isDigit() }?.takeIf { it.length == 10 }
        return (isbn13 != null && digits.contains(isbn13)) || (isbn10 != null && digits.contains(isbn10))
    }

    companion object {
        const val STRONG = 80f
        const val POSSIBLE = 45f
    }
}

package com.shelfscout.recognition.match

import com.shelfscout.recognition.model.BookReference
import com.shelfscout.recognition.model.MatchLevel
import com.shelfscout.recognition.model.MatchResult
import com.shelfscout.recognition.model.TextBox

/** Matches scanned barcode values (EAN-13 "978…" ISBNs) against the wishlist. */
object IsbnMatcher {
    fun match(barcodes: List<TextBox>, books: List<BookReference>): List<MatchResult> {
        if (barcodes.isEmpty()) return emptyList()
        val known = books.associateWith { knownIsbns(it) }
        return barcodes.flatMap { code ->
            val digits = code.text.filter { it.isDigit() }
            if (digits.length != 13 && digits.length != 10) return@flatMap emptyList()
            val asIsbn10 = if (digits.startsWith("978") && digits.length == 13) toIsbn10(digits) else null
            books.filter { b ->
                val set = known[b].orEmpty()
                digits in set || (asIsbn10 != null && asIsbn10 in set)
            }.map { b ->
                MatchResult(b.id, b.title, b.authors, 100f, MatchLevel.Strong, listOf(code), "barcode")
            }
        }.distinctBy { it.bookId }
    }

    private fun knownIsbns(b: BookReference): Set<String> =
        (b.isbns + listOfNotNull(b.isbn10, b.isbn13)).map { it.filter { c -> c.isDigit() || c == 'X' || c == 'x' }.uppercase() }
            .filter { it.length == 10 || it.length == 13 }.toSet()

    private fun toIsbn10(isbn13: String): String {
        val core = isbn13.substring(3, 12)
        val sum = core.mapIndexed { i, c -> (c - '0') * (10 - i) }.sum()
        val check = (11 - sum % 11) % 11
        return core + if (check == 10) "X" else check.toString()
    }
}

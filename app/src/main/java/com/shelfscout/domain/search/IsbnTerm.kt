package com.shelfscout.domain.search

/** Recognises a typed ISBN so the search box can look the book up by ISBN instead of as free text. */
object IsbnTerm {
    private val isbn10 = Regex("[0-9]{9}[0-9X]")
    private val isbn13 = Regex("[0-9]{13}")

    /** Returns the ISBN as bare digits (X allowed last for ISBN-10), or null when [term] is not an ISBN. Hyphens and spaces are ignored. */
    fun normalize(term: String): String? {
        val cleaned = term.filter { !it.isWhitespace() && it != '-' }.uppercase()
        return if (isbn10.matches(cleaned) || isbn13.matches(cleaned)) cleaned else null
    }

    /** Open Library query that matches a single ISBN. */
    fun searchQuery(isbn: String): String = "isbn:$isbn"
}

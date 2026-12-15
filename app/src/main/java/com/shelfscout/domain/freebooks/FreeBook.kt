package com.shelfscout.domain.freebooks

/** Where a free text comes from. Gutenberg is the main source; Archive.org is the Open Library fallback. */
enum class FreeSource { Gutenberg, ArchiveOrg }

/**
 * A book that is free to read legally (public domain or openly licensed). [textUrl] is a plain text
 * file the in-app reader can show; [epubUrl] and [pdfUrl] are handed to another app.
 */
data class FreeBook(
    val key: String,
    val title: String,
    val authors: List<String>,
    val languages: List<String>,
    val subjects: List<String>,
    val downloads: Int,
    val textUrl: String?,
    val epubUrl: String?,
    val pdfUrl: String?,
    val coverUrl: String?,
    val source: FreeSource,
    val pageUrl: String?
) {
    val primaryAuthor: String get() = authors.firstOrNull().orEmpty()
    val hasText: Boolean get() = textUrl != null
    /** The first non-text format to hand to another app, when there is no text to read. */
    val externalUrl: String? get() = epubUrl ?: pdfUrl
}

/** Stable keys for free books: safe in navigation routes and as Room primary keys. */
object FreeKeys {
    fun gutenberg(id: Int): String = "gutenberg-$id"
    fun archive(identifier: String): String = "archive-$identifier"
}

/** Reading position for a free book, as shown on Home. [position] is a paragraph index. */
data class ReadingProgressItem(
    val bookKey: String,
    val title: String,
    val author: String?,
    val position: Int,
    val updatedAt: Long,
    val textUrl: String?
)

enum class FreeSort(val label: String) {
    Popular("Most popular"),
    Title("Title A-Z"),
    Author("Author A-Z");

    /** Sorts an already loaded list. Popular keeps the order from the server (download count). */
    fun apply(books: List<FreeBook>): List<FreeBook> = when (this) {
        Popular -> books.sortedByDescending { it.downloads }
        Title -> books.sortedBy { it.title.lowercase() }
        Author -> books.sortedWith(compareBy({ it.primaryAuthor.lowercase() }, { it.title.lowercase() }))
    }
}

/** Languages offered in the language filter. The first entry means "any language" (no filter). */
object FreeLanguages {
    val options: List<Pair<String, String>> = listOf(
        "" to "Any language",
        "en" to "English",
        "fr" to "French",
        "de" to "German",
        "es" to "Spanish",
        "it" to "Italian",
        "nl" to "Dutch",
        "pt" to "Portuguese",
        "la" to "Latin"
    )

    fun label(code: String): String = options.firstOrNull { it.first == code }?.second ?: code
}

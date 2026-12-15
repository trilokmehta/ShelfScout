package com.shelfscout.data.remote

import com.shelfscout.data.remote.model.GutendexBook
import com.shelfscout.data.remote.model.GutendexPage
import com.shelfscout.domain.freebooks.FreeBook
import com.shelfscout.domain.freebooks.FreeKeys
import com.shelfscout.domain.freebooks.FreeSource
import kotlinx.serialization.json.Json

/** Turns Gutendex and Open Library records into [FreeBook]s. Pure functions, unit tested on the JVM. */
object GutendexMapper {
    private val json = Json { ignoreUnknownKeys = true }

    fun parsePage(body: String): GutendexPage = json.decodeFromString(GutendexPage.serializer(), body)

    /** Books that have at least one readable or openable format. Books with none are dropped. */
    fun toFreeBooks(page: GutendexPage): List<FreeBook> =
        page.results.mapNotNull(::toFreeBook)

    fun toFreeBook(b: GutendexBook): FreeBook? {
        if (b.title.isBlank()) return null
        val formats = b.formats.entries.map { it.key.lowercase() to it.value }
        val text = formats
            .filter { (type, url) -> type.startsWith("text/plain") && !url.endsWith(".zip") }
            .sortedBy { (type, _) -> if (type.contains("utf-8")) 0 else 1 }
            .firstOrNull()?.second?.let(::httpsOnly)
        val epub = formats.firstOrNull { it.first.startsWith("application/epub") }?.second?.let(::httpsOnly)
        val pdf = formats.firstOrNull { it.first.startsWith("application/pdf") }?.second?.let(::httpsOnly)
        val cover = formats.firstOrNull { it.first.startsWith("image/") }?.second?.let(::httpsOnly)
        if (text == null && epub == null && pdf == null) return null
        return FreeBook(
            key = FreeKeys.gutenberg(b.id),
            title = b.title.trim(),
            authors = b.authors.map { it.name.trim() }.filter { it.isNotEmpty() },
            languages = b.languages,
            subjects = b.subjects,
            downloads = b.downloadCount,
            textUrl = text,
            epubUrl = epub,
            pdfUrl = pdf,
            coverUrl = cover,
            source = FreeSource.Gutenberg,
            pageUrl = "https://www.gutenberg.org/ebooks/${b.id}"
        )
    }

    /**
     * Open Library search result for a book with public full text on the Internet Archive. Only
     * records marked "public" with an Archive.org identifier qualify.
     */
    fun fromOpenLibrary(
        title: String?,
        authors: List<String>,
        languages: List<String>,
        ebookAccess: String?,
        archiveIds: List<String>,
        coverId: Int? = null
    ): FreeBook? {
        if (title.isNullOrBlank() || ebookAccess != "public") return null
        val id = archiveIds.firstOrNull { it.isNotBlank() }?.trim() ?: return null
        return FreeBook(
            key = FreeKeys.archive(id),
            title = title.trim(),
            authors = authors,
            languages = languages,
            subjects = emptyList(),
            downloads = 0,
            textUrl = archiveTextUrl(id),
            epubUrl = null,
            pdfUrl = null,
            coverUrl = coverId?.takeIf { it > 0 }?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" }
                ?: "https://archive.org/services/img/$id",
            source = FreeSource.ArchiveOrg,
            pageUrl = "https://archive.org/details/$id"
        )
    }

    /**
     * Plain-text OCR file of an Internet Archive item. The /download/ path serves the file itself; the
     * /stream/ and /details/ pages are HTML and must never be used as reader text.
     */
    fun archiveTextUrl(identifier: String): String =
        "https://archive.org/download/$identifier/${identifier}_djvu.txt"

    /**
     * Open Library search string: books with public ebook access, optionally matching [text], and
     * restricted to the Open Library code for [language] (for example "en" becomes language:eng).
     * A blank or unmapped language adds no language restriction.
     */
    fun openLibraryPublicQuery(text: String?, language: String): String = buildString {
        append("ebook_access:public")
        text?.takeIf { it.isNotBlank() }?.let { append(" AND (").append(it).append(")") }
        openLibraryLanguageCode(language)?.let { append(" AND language:").append(it) }
    }

    /** Open Library uses three-letter language codes in its search syntax. */
    fun openLibraryLanguageCode(language: String): String? = openLibraryLanguages[language.trim().lowercase()]

    /**
     * True when [language] (an Open Library three-letter code list) matches the selected [language]. Records
     * without any language data are kept, since the server query already restricted them.
     */
    fun matchesOpenLibraryLanguage(languages: List<String>, language: String): Boolean {
        val code = openLibraryLanguageCode(language) ?: return true
        return languages.isEmpty() || languages.any { it.equals(code, ignoreCase = true) }
    }

    private val openLibraryLanguages = mapOf(
        "en" to "eng", "fr" to "fre", "de" to "ger", "es" to "spa", "it" to "ita",
        "nl" to "dut", "pt" to "por", "la" to "lat"
    )

    /** Forces https. Returns null for anything else, so the app never fetches over plain http. */
    fun httpsOnly(url: String): String? = when {
        url.startsWith("https://") -> url
        url.startsWith("http://") -> "https://" + url.removePrefix("http://")
        else -> null
    }
}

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
        archiveIds: List<String>
    ): FreeBook? {
        if (title.isNullOrBlank() || ebookAccess != "public") return null
        val id = archiveIds.firstOrNull { it.isNotBlank() } ?: return null
        return FreeBook(
            key = FreeKeys.archive(id),
            title = title.trim(),
            authors = authors,
            languages = languages,
            subjects = emptyList(),
            downloads = 0,
            textUrl = "https://archive.org/stream/$id/${id}_djvu.txt",
            epubUrl = null,
            pdfUrl = null,
            coverUrl = null,
            source = FreeSource.ArchiveOrg,
            pageUrl = "https://archive.org/details/$id"
        )
    }

    /** Forces https. Returns null for anything else, so the app never fetches over plain http. */
    fun httpsOnly(url: String): String? = when {
        url.startsWith("https://") -> url
        url.startsWith("http://") -> "https://" + url.removePrefix("http://")
        else -> null
    }
}

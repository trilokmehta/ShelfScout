package com.shelfscout.domain.model

import java.util.Date

data class BookDomain(
    val id: Long = 0,
    val providerId: String?,
    val title: String,
    val normalizedTitle: String,
    val authors: List<String>,
    val isbn10: String?,
    val isbn13: String?,
    val publisher: String?,
    val publicationYear: Int?,
    val edition: String?,
    val coverUrl: String?,
    val coverLocalPath: String?,
    val createdAt: Long = Date().time,
    /** Open Library reports a public-domain full text (ebook_access "public"). Only set on search and trending results. */
    val freeToRead: Boolean = false
)

data class WishlistItem(
    val entryId: Long,
    val bookId: Long,
    val title: String,
    val authors: List<String>,
    val isbn13: String?,
    val publicationYear: Int?,
    val coverLocalPath: String?,
    val status: String,
    val addedAt: Long,
    val notes: String?
)

data class FoundRecord(
    val id: Long,
    val bookId: Long,
    val title: String,
    val authors: List<String>,
    val foundAt: Long,
    val confidenceScore: Float,
    val recognitionMethod: String,
    val purchaseStatus: String
)

/** Everything Open Library knows about a book, shown when a search result is opened. */
data class BookDetails(
    val title: String,
    val subtitle: String?,
    val authors: List<String>,
    val description: String?,
    val firstPublishYear: Int?,
    val firstPublishDate: String?,
    val publishers: List<String>,
    val editionCount: Int?,
    val pages: Int?,
    val languages: List<String>,
    val subjects: List<String>,
    val isbn10: List<String>,
    val isbn13: List<String>,
    val ratingAverage: Double?,
    val ratingCount: Int?,
    val firstSentence: String?,
    val coverUrl: String?,
    val openLibraryUrl: String?
)

/** A book the user owns, shown on My Shelf. [status] is unread, reading or read; [shelfName] null means unsorted. */
data class ShelfItem(
    val entryId: Long,
    val bookId: Long,
    val title: String,
    val authors: List<String>,
    val isbn13: String?,
    val publicationYear: Int?,
    val coverLocalPath: String?,
    val status: String,
    val addedAt: Long,
    val shelfName: String?
)

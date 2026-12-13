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
    val createdAt: Long = Date().time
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

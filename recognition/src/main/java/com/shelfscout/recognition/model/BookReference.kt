package com.shelfscout.recognition.model

data class BookReference(
    val id: Long,
    val title: String,
    val normalizedTitle: String,
    val authors: List<String>,
    val isbn10: String?,
    val isbn13: String?,
    /** Every known ISBN (10 or 13 digits) for any edition of the book. */
    val isbns: List<String> = emptyList(),
    /** Local file of the saved cover image, if any. */
    val coverPath: String? = null
)

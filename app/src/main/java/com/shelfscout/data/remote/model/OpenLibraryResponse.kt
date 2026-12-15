package com.shelfscout.data.remote.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OpenLibrarySearchResponse(
    val numFound: Int = 0,
    val start: Int = 0,
    val docs: List<OpenLibraryDoc> = emptyList()
)

@Serializable
data class OpenLibraryDoc(
    @SerialName("key") val key: String? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("author_name") val authorName: List<String> = emptyList(),
    @SerialName("publisher") val publisherName: List<String> = emptyList(),
    @SerialName("first_publish_year") val firstPublishYear: Int? = null,
    @SerialName("isbn") val isbn: List<String> = emptyList(),
    @SerialName("edition_key") val editionKey: List<String> = emptyList(),
    @SerialName("cover_i") val coverId: Int? = null,
    @SerialName("publish_date") val publishDate: List<String> = emptyList(),
    @SerialName("subtitle") val subtitle: String? = null,
    @SerialName("edition_count") val editionCount: Int? = null,
    @SerialName("language") val language: List<String> = emptyList(),
    @SerialName("subject") val subject: List<String> = emptyList(),
    @SerialName("number_of_pages_median") val pagesMedian: Int? = null,
    @SerialName("ratings_average") val ratingsAverage: Double? = null,
    @SerialName("ratings_count") val ratingsCount: Int? = null,
    @SerialName("first_sentence") val firstSentence: List<String> = emptyList(),
    @SerialName("author_key") val authorKey: List<String> = emptyList(),
    /** "public" when the book may be read free (public domain or open licence). */
    @SerialName("ebook_access") val ebookAccess: String? = null,
    @SerialName("has_fulltext") val hasFulltext: Boolean? = null,
    /** Internet Archive identifiers for scanned copies. */
    @SerialName("ia") val ia: List<String> = emptyList()
)

@Serializable
data class OpenLibraryWorkResponse(
    val title: String? = null,
    val authors: List<OpenLibraryAuthor> = emptyList(),
    /** Either a plain string or {"type": ..., "value": "..."}. */
    val description: kotlinx.serialization.json.JsonElement? = null,
    val subjects: List<String> = emptyList(),
    @SerialName("first_publish_date") val firstPublishDate: String? = null
)

@Serializable
data class OpenLibraryAuthor(
    val name: String? = null
)

@Serializable
data class OpenLibraryEditionsResponse(
    val entries: List<OpenLibraryEdition> = emptyList()
)

@Serializable
data class OpenLibraryEdition(
    @SerialName("key") val key: String? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("isbn_13") val isbn13: List<String> = emptyList(),
    @SerialName("isbn_10") val isbn10: List<String> = emptyList(),
    @SerialName("publish_date") val publishDate: List<String> = emptyList(),
    @SerialName("publishers") val publishers: List<String> = emptyList(),
    @SerialName("cover_i") val coverId: Int? = null,
    @SerialName("description") val description: kotlinx.serialization.json.JsonElement? = null
)

@Serializable
data class OpenLibraryTrendingResponse(val works: List<OpenLibraryTrendingWork> = emptyList())

/** Deliberately minimal: only the fields the trending shelf needs. */
@Serializable
data class OpenLibraryTrendingWork(
    @SerialName("key") val key: String? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("author_name") val authorName: List<String> = emptyList(),
    @SerialName("author_key") val authorKey: List<String> = emptyList(),
    @SerialName("first_publish_year") val firstPublishYear: Int? = null,
    @SerialName("cover_i") val coverId: Int? = null,
    /** "public" when the book may be read free (public domain or open licence). */
    @SerialName("ebook_access") val ebookAccess: String? = null
)

/** Author profile from authors/{key}.json. [bio] is either a plain string or {"type": ..., "value": "..."}. */
@Serializable
data class OpenLibraryAuthorResponse(
    val name: String? = null,
    val bio: kotlinx.serialization.json.JsonElement? = null,
    val photos: List<Int> = emptyList()
)

/** Works by an author from authors/{key}/works.json. */
@Serializable
data class OpenLibraryAuthorWorksResponse(
    val size: Int = 0,
    val entries: List<OpenLibraryAuthorWork> = emptyList()
)

@Serializable
data class OpenLibraryAuthorWork(
    @SerialName("key") val key: String? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("covers") val covers: List<Int> = emptyList(),
    @SerialName("first_publish_date") val firstPublishDate: String? = null
)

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
    @SerialName("publish_date") val publishDate: List<String> = emptyList()
)

@Serializable
data class OpenLibraryWorkResponse(
    val title: String? = null,
    val authors: List<OpenLibraryAuthor> = emptyList()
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
    @SerialName("cover_i") val coverId: Int? = null
)

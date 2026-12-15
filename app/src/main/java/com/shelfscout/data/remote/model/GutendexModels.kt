package com.shelfscout.data.remote.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One page of results from gutendex.com/books. Only the fields the app uses are listed. */
@Serializable
data class GutendexPage(
    val count: Int = 0,
    val next: String? = null,
    val results: List<GutendexBook> = emptyList()
)

@Serializable
data class GutendexBook(
    val id: Int,
    val title: String = "",
    val authors: List<GutendexPerson> = emptyList(),
    val subjects: List<String> = emptyList(),
    val bookshelves: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    @SerialName("download_count") val downloadCount: Int = 0,
    /** MIME type (with optional parameters) to URL, for example "text/plain; charset=utf-8". */
    val formats: Map<String, String> = emptyMap()
)

@Serializable
data class GutendexPerson(
    val name: String = "",
    @SerialName("birth_year") val birthYear: Int? = null,
    @SerialName("death_year") val deathYear: Int? = null
)

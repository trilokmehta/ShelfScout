package com.shelfscout.data.repository

import com.shelfscout.data.remote.OpenLibraryApi
import com.shelfscout.data.remote.model.OpenLibraryDoc
import com.shelfscout.data.remote.model.OpenLibraryTrendingWork
import com.shelfscout.domain.model.BookDomain
import com.shelfscout.domain.trending.AuthorRef
import com.shelfscout.domain.trending.WorkSignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonElement

/** Open Library calls for the Trending tab's Authors view. Results are cached by the ViewModel for the session. */
class AuthorRepositoryImpl(private val api: OpenLibraryApi) : AuthorRepository {

    override suspend fun trendingWorks(period: String, limit: Int): Result<List<WorkSignal>> = withContext(Dispatchers.IO) {
        try {
            Result.success(api.trending(period, limit).works.mapNotNull { it.toSignal() })
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun ratedWorks(subjects: List<String>, minRatingCount: Int, limit: Int): Result<List<WorkSignal>> = withContext(Dispatchers.IO) {
        try {
            val clauses = buildList {
                if (subjects.isNotEmpty()) add("(" + subjects.joinToString(" OR ") { "subject:\"$it\"" } + ")")
                add("ratings_count:[$minRatingCount TO *]")
                add("language:eng")
            }
            val docs = api.search(
                clauses.joinToString(" AND "),
                limit = limit,
                fields = "key,title,author_name,author_key,ratings_average,ratings_count",
                sort = "rating"
            ).docs
            Result.success(docs.mapNotNull { it.toSignal() })
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun authorProfile(authorKey: String): Result<AuthorProfile> = withContext(Dispatchers.IO) {
        try {
            val works = api.getAuthorWorks(authorKey, limit = 30).entries.mapNotNull { entry ->
                val title = entry.title?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val workId = entry.key?.removePrefix("/works/")?.trimEnd('/')?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val coverId = entry.covers.firstOrNull { it > 0 }
                BookDomain(
                    providerId = workId,
                    title = title,
                    normalizedTitle = title.lowercase(),
                    authors = emptyList(),
                    isbn10 = null, isbn13 = null, publisher = null,
                    publicationYear = entry.firstPublishDate?.let { Regex("\\d{4}").find(it)?.value?.toIntOrNull() },
                    edition = null,
                    coverUrl = coverId?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" },
                    coverLocalPath = null
                )
            }
            // the bio is optional: a failure here must not hide the works
            val bio = runCatching { api.getAuthor(authorKey).bio }.getOrNull()?.let { bioText(it) }
            Result.success(AuthorProfile(bio = bio?.take(600), books = works))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun OpenLibraryTrendingWork.toSignal(): WorkSignal? {
        val title = title ?: return null
        val workId = key?.removePrefix("/works/")?.trimEnd('/')?.takeIf { it.isNotBlank() } ?: return null
        return WorkSignal(workId, title, authorRefs(authorKey, authorName))
    }

    private fun OpenLibraryDoc.toSignal(): WorkSignal? {
        val title = title ?: return null
        val workId = key?.removePrefix("/works/")?.trimEnd('/')?.takeIf { it.isNotBlank() } ?: return null
        return WorkSignal(workId, title, authorRefs(authorKey, authorName), ratingsAverage, ratingsCount)
    }

    /** author_key and author_name are parallel lists; entries without a key cannot be opened, so they are dropped. */
    private fun authorRefs(keys: List<String>, names: List<String>): List<AuthorRef> =
        keys.mapIndexedNotNull { i, raw ->
            val key = raw.removePrefix("/authors/").trimEnd('/').takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
            AuthorRef(key, names.getOrNull(i)?.takeIf { it.isNotBlank() } ?: "Unknown author")
        }

    private fun bioText(el: JsonElement): String? = when (el) {
        is JsonPrimitive -> el.content
        is JsonObject -> (el["value"] as? JsonPrimitive)?.content
        else -> null
    }?.trim()?.takeIf { it.isNotEmpty() }
}

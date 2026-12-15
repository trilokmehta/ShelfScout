package com.shelfscout.data.repository

import com.shelfscout.data.local.db.dao.BookDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.shelfscout.data.local.db.entity.Book
import com.shelfscout.data.local.image.CoverImageCache
import com.shelfscout.data.remote.OpenLibraryApi
import com.shelfscout.data.remote.model.OpenLibraryDoc
import com.shelfscout.domain.model.BookDetails
import com.shelfscout.domain.model.BookDomain

class BookRepositoryImpl(
    private val api: OpenLibraryApi,
    private val bookDao: BookDao,
    private val coverCache: CoverImageCache
) : BookRepository {
    private val searchCache = java.util.concurrent.ConcurrentHashMap<String, List<BookDomain>>()


    override suspend fun searchOpenLibrary(query: String): Result<List<BookDomain>> {
        return try {
            if (query.isBlank()) {
                Result.success(emptyList())
            } else {
                val key = query.trim().lowercase()
                val cached = searchCache[key]
                if (cached != null) {
                    Result.success(cached)
                } else {
                    val response = api.search(query.trim())
                    val list = response.docs.mapNotNull { it.toDomain() }
                    searchCache[key] = list
                    Result.success(list)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getBookByProviderId(providerId: String): BookDomain? =
        bookDao.getByProviderId(providerId)?.toDomain()

    override suspend fun saveBook(book: BookDomain): Long {
        book.providerId?.let { pid -> bookDao.getByProviderId(pid)?.let { return it.id } }
        val localCover = book.coverLocalPath
        val entity = Book(
            id = book.id,
            providerId = book.providerId,
            title = book.title,
            normalizedTitle = book.normalizedTitle,
            authors = book.authors.joinToString(","),
            isbn10 = book.isbn10,
            isbn13 = book.isbn13,
            publisher = book.publisher,
            publicationYear = book.publicationYear,
            edition = book.edition,
            coverLocalPath = localCover,
            createdAt = java.util.Date(book.createdAt)
        )
        return bookDao.insert(entity)
    }

    override suspend fun enrichBook(bookId: Long) {
        val book = bookDao.getById(bookId) ?: return
        val pid = book.providerId ?: return
        withContext(Dispatchers.IO) {
            try {
                val doc = api.search("key:/works/$pid", limit = 1, fields = "key,isbn,cover_i").docs.firstOrNull()
                val isbns = doc?.isbn.orEmpty().filter { it.length == 10 || it.length == 13 }.distinct().take(80)
                var coverPath = book.coverLocalPath
                val coverId = doc?.coverId
                if (coverId != null) {
                    val fresh = java.net.URL("https://covers.openlibrary.org/b/id/$coverId-L.jpg").openStream().use { coverCache.saveCoverFromStream(pid, it) }
                    if (fresh != null) coverPath = fresh
                }
                val latest = bookDao.getById(bookId) ?: return@withContext
                bookDao.update(
                    latest.copy(
                        isbn13 = if (isbns.isNotEmpty()) isbns.joinToString(",") else latest.isbn13,
                        coverLocalPath = coverPath ?: latest.coverLocalPath
                    )
                )
            } catch (_: Exception) {
            }
        }
    }

    override suspend fun cacheCover(book: BookDomain): String? = withContext(Dispatchers.IO) {
        val url = book.coverUrl ?: return@withContext null
        val id = book.providerId ?: return@withContext null
        try {
            java.net.URL(url).openStream().use { coverCache.saveCoverFromStream(id, it) }
        } catch (_: Exception) {
            null
        }
    }

    private val randomQuery = "ratings_count:[25 TO *] AND language:eng AND cover_i:[1 TO *]"
    @Volatile private var randomPoolSize = 0

    override suspend fun getRandomBook(excludeProviderId: String?): Result<BookDomain> = withContext(Dispatchers.IO) {
        try {
            if (randomPoolSize == 0) randomPoolSize = api.search(randomQuery, limit = 1, fields = "key").numFound.coerceAtLeast(1)
            repeat(3) {
                val offset = kotlin.random.Random.nextInt(randomPoolSize)
                val doc = api.search(randomQuery, limit = 1, fields = "key,title,author_name,first_publish_year,cover_i,ebook_access", offset = offset)
                    .docs.firstOrNull()
                val book = doc?.toDomain()
                if (book != null && book.providerId != excludeProviderId) {
                    return@withContext Result.success(book.copy(coverUrl = doc.coverId?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" }))
                }
            }
            Result.failure(IllegalStateException("No suggestion found"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private val trendingCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<BookDomain>>>()

    override suspend fun getTrending(period: String, limit: Int): Result<List<BookDomain>> = withContext(Dispatchers.IO) {
        val cacheKey = "$period:$limit"
        val cached = trendingCache[cacheKey]
        if (cached != null && System.currentTimeMillis() - cached.first < 30 * 60_000L) return@withContext Result.success(cached.second)
        try {
            val books = api.trending(period, limit).works.mapNotNull { w ->
                val title = w.title ?: return@mapNotNull null
                val key = w.key ?: return@mapNotNull null
                BookDomain(
                    providerId = key.removePrefix("/works/").trimEnd('/'),
                    title = title,
                    normalizedTitle = normalize(title),
                    authors = w.authorName.filter { it.isNotEmpty() },
                    isbn10 = null, isbn13 = null, publisher = null,
                    publicationYear = w.firstPublishYear,
                    edition = null,
                    coverUrl = w.coverId?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" },
                    coverLocalPath = null,
                    freeToRead = w.ebookAccess == "public"
                )
            }
            trendingCache[cacheKey] = System.currentTimeMillis() to books
            Result.success(books)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getByTaste(subjects: List<String>, limit: Int): Result<List<BookDomain>> = withContext(Dispatchers.IO) {
        val key = "taste:" + subjects.joinToString("|")
        trendingCache[key]?.takeIf { System.currentTimeMillis() - it.first < 30 * 60_000L }?.let { return@withContext Result.success(it.second) }
        try {
            val q = "(" + subjects.joinToString(" OR ") { "subject:\"$it\"" } + ") AND ratings_count:[10 TO *] AND cover_i:[1 TO *] AND language:eng"
            val books = api.search(q, limit = limit, fields = "key,title,author_name,first_publish_year,cover_i,ebook_access", sort = "rating").docs.mapNotNull { doc ->
                doc.toDomain()?.copy(coverUrl = doc.coverId?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" })
            }
            trendingCache[key] = System.currentTimeMillis() to books
            Result.success(books)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getBookDetails(providerId: String): Result<BookDetails> = withContext(Dispatchers.IO) {
        try {
            val fields = "key,title,subtitle,author_name,publisher,first_publish_year,cover_i,isbn,edition_count," +
                "language,subject,number_of_pages_median,ratings_average,ratings_count,first_sentence"
            val doc = api.search("key:/works/$providerId", limit = 1, fields = fields).docs.firstOrNull()
            // the work record carries the description; it is optional, so a failure here is not fatal
            val work = runCatching { api.getWork(providerId) }.getOrNull()
            if (doc == null && work == null) return@withContext Result.failure(IllegalStateException("No details found"))
            val isbns = doc?.isbn.orEmpty().distinct()
            Result.success(
                BookDetails(
                    title = doc?.title ?: work?.title.orEmpty(),
                    subtitle = doc?.subtitle,
                    authors = doc?.authorName.orEmpty(),
                    description = work?.description?.let { descriptionText(it) }
                        ?: editionDescription(providerId)
                        ?: googleBooksDescription(isbns.firstOrNull { it.length == 13 } ?: isbns.firstOrNull(), doc?.title ?: work?.title, doc?.authorName?.firstOrNull()),
                    firstPublishYear = doc?.firstPublishYear,
                    firstPublishDate = work?.firstPublishDate,
                    publishers = doc?.publisherName.orEmpty().distinct().take(12),
                    editionCount = doc?.editionCount,
                    pages = doc?.pagesMedian,
                    languages = doc?.language.orEmpty().map { languageName(it) }.distinct(),
                    subjects = (doc?.subject.orEmpty() + work?.subjects.orEmpty()).distinct().take(15),
                    isbn10 = isbns.filter { it.length == 10 }.take(6),
                    isbn13 = isbns.filter { it.length == 13 }.take(6),
                    ratingAverage = doc?.ratingsAverage,
                    ratingCount = doc?.ratingsCount,
                    firstSentence = doc?.firstSentence?.firstOrNull(),
                    coverUrl = doc?.coverId?.let { "https://covers.openlibrary.org/b/id/$it-L.jpg" },
                    openLibraryUrl = "https://openlibrary.org/works/$providerId"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Many works have no blurb but one of their editions does. */
    private suspend fun editionDescription(workId: String): String? = runCatching {
        api.getEditions(workId, limit = 40).entries.firstNotNullOfOrNull { e -> e.description?.let { descriptionText(it) } }
    }.getOrNull()

    /** Last resort: Google Books' public search, by ISBN and then by title + author. */
    private fun googleBooksDescription(isbn: String?, title: String?, author: String?): String? {
        fun query(q: String): String? = runCatching {
            val url = java.net.URL("https://www.googleapis.com/books/v1/volumes?maxResults=3&q=" + java.net.URLEncoder.encode(q, "UTF-8"))
            val conn = (url.openConnection() as java.net.HttpURLConnection).apply { connectTimeout = 6000; readTimeout = 6000 }
            val items = org.json.JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).optJSONArray("items") ?: return@runCatching null
            (0 until items.length()).firstNotNullOfOrNull { i ->
                items.getJSONObject(i).optJSONObject("volumeInfo")?.optString("description")?.takeIf { it.length > 40 }
            }
        }.getOrNull()
        val clean = { s: String -> s.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim() }
        isbn?.let { query("isbn:$it") }?.let { return clean(it) }
        if (title.isNullOrBlank()) return null
        return query("intitle:\"$title\"" + (author?.let { " inauthor:\"$it\"" } ?: ""))?.let(clean)
    }

    private fun descriptionText(el: kotlinx.serialization.json.JsonElement): String? = when (el) {
        is kotlinx.serialization.json.JsonPrimitive -> el.content
        is kotlinx.serialization.json.JsonObject -> (el["value"] as? kotlinx.serialization.json.JsonPrimitive)?.content
        else -> null
    }?.trim()?.takeIf { it.isNotEmpty() }

    private val languageByCode: Map<String, String> by lazy {
        val map = HashMap<String, String>()
        java.util.Locale.getISOLanguages().forEach { two ->
            val loc = java.util.Locale(two)
            map[loc.isO3Language] = loc.getDisplayLanguage(java.util.Locale.ENGLISH)
        }
        // Open Library uses bibliographic codes for some languages
        mapOf("fre" to "fr", "ger" to "de", "chi" to "zh", "dut" to "nl", "gre" to "el", "spa" to "es", "per" to "fa",
            "cze" to "cs", "rum" to "ro", "slo" to "sk", "wel" to "cy", "baq" to "eu", "mao" to "mi", "may" to "ms",
            "ice" to "is", "arm" to "hy", "geo" to "ka", "mac" to "mk", "tib" to "bo", "bur" to "my", "alb" to "sq")
            .forEach { (b, two) -> map[b] = java.util.Locale(two).getDisplayLanguage(java.util.Locale.ENGLISH) }
        map
    }

    private fun languageName(code: String): String = languageByCode[code]?.takeIf { it.isNotBlank() } ?: code

    override suspend fun getBook(bookId: Long): BookDomain? =
        bookDao.getById(bookId)?.toDomain()

    override suspend fun searchLocalBooks(query: String): List<BookDomain> =
        if (query.isBlank()) emptyList()
        else bookDao.searchByTitle(query).first().map { it.toDomain() }

    override suspend fun getAllBooks(): List<BookDomain> =
        bookDao.getAllSortedByTitle().first().map { it.toDomain() }

    override suspend fun updateCoverPath(bookId: Long, coverLocalPath: String?) {
        val book = bookDao.getById(bookId) ?: return
        bookDao.update(book.copy(coverLocalPath = coverLocalPath))
    }

    override suspend fun getCoverPath(bookId: Long): String? =
        bookDao.getById(bookId)?.coverLocalPath

    private fun OpenLibraryDoc.toDomain(): BookDomain? {
        val title = title ?: return null
        val key = key ?: return null
        val providerId = key.removePrefix("/works/").trimEnd { it == '/' }
        val isbnList = isbn
        val isbn13 = isbnList.firstOrNull { it.length == 13 }
        val isbn10 = isbnList.firstOrNull { it.length == 10 }
        val coverUrl = coverId?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" }
        return BookDomain(
            providerId = providerId,
            title = title,
            normalizedTitle = normalize(title),
            authors = authorName.filter { it.isNotEmpty() },
            isbn10 = isbn10,
            isbn13 = isbn13,
            publisher = publisherName.firstOrNull(),
            publicationYear = firstPublishYear,
            edition = editionKey.firstOrNull()?.let { "Edition $it" },
            coverUrl = coverUrl,
            coverLocalPath = null,
            freeToRead = ebookAccess == "public"
        )
    }

    private fun Book.toDomain(): BookDomain =
        BookDomain(
            id = id,
            providerId = providerId,
            title = title,
            normalizedTitle = normalizedTitle,
            authors = authors.orEmpty().split(",").filter { it.isNotEmpty() },
            isbn10 = isbn10,
            isbn13 = isbn13,
            publisher = publisher,
            publicationYear = publicationYear,
            edition = edition,
            coverUrl = null,
            coverLocalPath = coverLocalPath,
            createdAt = createdAt.time
        )

    private fun normalize(text: String): String =
        text.lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
}

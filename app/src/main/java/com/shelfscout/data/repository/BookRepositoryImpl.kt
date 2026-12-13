package com.shelfscout.data.repository

import com.shelfscout.data.local.db.dao.BookDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.shelfscout.data.local.db.entity.Book
import com.shelfscout.data.local.image.CoverImageCache
import com.shelfscout.data.remote.OpenLibraryApi
import com.shelfscout.data.remote.model.OpenLibraryDoc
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
            coverLocalPath = null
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

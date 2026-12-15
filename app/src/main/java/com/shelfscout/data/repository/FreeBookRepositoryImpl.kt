package com.shelfscout.data.repository

import com.shelfscout.data.remote.GutendexApi
import com.shelfscout.data.remote.GutendexMapper
import com.shelfscout.data.remote.OpenLibraryApi
import com.shelfscout.data.remote.TextDownloader
import com.shelfscout.domain.freebooks.FreeBook
import com.shelfscout.domain.freebooks.FreeCategory
import com.shelfscout.domain.freebooks.FreeEditionMatcher
import com.shelfscout.domain.freebooks.FreeKeys
import com.shelfscout.domain.freebooks.FreeMood
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

class FreeBookRepositoryImpl(
    private val gutendex: GutendexApi,
    private val openLibrary: OpenLibraryApi,
    private val downloader: TextDownloader,
    private val offlineDir: File
) : FreeBookRepository {

    /** Successful lists only, so a failed category is retried next time instead of stuck. */
    private val listCache = ConcurrentHashMap<String, List<FreeBook>>()
    /** Every book the app has listed, so the reader can open it without another request. */
    private val known = ConcurrentHashMap<String, FreeBook>()
    private val editionCache = ConcurrentHashMap<String, FreeBook>()

    override suspend fun browse(category: FreeCategory, language: String, query: String?): Result<List<FreeBook>> =
        fetchBooks(cacheTag = category.name, topic = category.topic, language = language, query = query?.trim()?.takeIf { it.isNotEmpty() })

    override suspend fun browseMood(mood: FreeMood, language: String): Result<List<FreeBook>> =
        fetchBooks(cacheTag = "mood:${mood.name}", topic = mood.topic, language = language, query = null)

    override suspend fun search(query: String, language: String): Result<List<FreeBook>> =
        fetchBooks(cacheTag = "all", topic = null, language = language, query = query.trim().takeIf { it.isNotEmpty() })

    override suspend fun surprise(excludeKey: String?): Result<FreeBook> = runCatching {
        for (category in FreeCategory.values().toList().shuffled().take(3)) {
            val books = browse(category, "en").getOrNull().orEmpty()
                .filter { it.hasText && it.key != excludeKey }
                .take(12)
            if (books.isNotEmpty()) return@runCatching books.random()
        }
        throw IOException("No free books are available right now")
    }

    override suspend fun findFreeEdition(title: String, authors: List<String>): FreeBook? {
        val cacheKey = title.trim().lowercase() + "|" + authors.joinToString(",").lowercase()
        editionCache[cacheKey]?.let { return it }
        val match = try {
            val query = listOfNotNull(title, authors.firstOrNull()).joinToString(" ")
            val page = attempt { gutendex.books(search = query) }
            val books = GutendexMapper.toFreeBooks(page).onEach { known[it.key] = it }
            FreeEditionMatcher.findBest(title, authors, books)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return null // offline or slow: the sheet simply shows no free badge, and nothing is cached
        }
        match?.let { editionCache[cacheKey] = it } // misses are not cached, so a later retry can still succeed
        return match
    }

    override suspend fun getBook(key: String): FreeBook? {
        known[key]?.let { return it }
        val id = key.removePrefix("gutenberg-").takeIf { key.startsWith("gutenberg-") }?.toIntOrNull() ?: return null
        return try {
            GutendexMapper.toFreeBook(attempt { gutendex.book(id) })?.also { known[key] = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    override suspend fun loadText(book: FreeBook): String = withContext(Dispatchers.IO) {
        val offline = offlineFile(book)
        if (offline.isFile) return@withContext offline.readText(Charsets.UTF_8)
        val url = book.textUrl ?: throw IOException("This book is not available as text")
        val out = ByteArrayOutputStream()
        downloader.download(url, out)
        out.toString(Charsets.UTF_8.name())
    }

    override suspend fun isKeptOffline(book: FreeBook): Boolean = withContext(Dispatchers.IO) {
        offlineFile(book).isFile
    }

    override suspend fun setKeptOffline(book: FreeBook, keep: Boolean) = withContext(Dispatchers.IO) {
        val target = offlineFile(book)
        if (!keep) {
            target.delete()
            return@withContext
        }
        val url = book.textUrl ?: throw IOException("This book is not available as text")
        offlineDir.mkdirs()
        val partial = File(offlineDir, target.name + ".part")
        try {
            partial.outputStream().use { downloader.download(url, it) }
            if (!partial.renameTo(target)) {
                partial.copyTo(target, overwrite = true)
            }
        } finally {
            partial.delete()
        }
    }

    private fun offlineFile(book: FreeBook): File =
        File(offlineDir, book.key.replace(Regex("[^A-Za-z0-9-]"), "_") + ".txt")

    private suspend fun fetchBooks(cacheTag: String, topic: String?, language: String, query: String?): Result<List<FreeBook>> {
        val cacheKey = listOf(cacheTag, language, query.orEmpty().lowercase()).joinToString("|")
        listCache[cacheKey]?.let { return Result.success(it) }
        return coroutineScope {
          // Start the fallback at once so a slow Gutendex does not delay it.
          val backup = async { fallback(cacheKey, topic, language, query) }
          try {
            val page = attempt(timeoutMs = GutendexTimeoutMs, retries = 0) {
                gutendex.books(
                    search = query,
                    topic = topic,
                    languages = language.ifBlank { null },
                    sort = "popular"
                )
            }
            backup.cancel()
            publish(cacheKey, GutendexMapper.toFreeBooks(page))
          } catch (e: CancellationException) {
            backup.cancel()
            throw e
          } catch (e: Exception) {
            backup.await()
          }
        }
    }

    /** Open Library search restricted to books with public ebook access. Used when Gutendex fails. */
    private suspend fun fallback(cacheKey: String, topic: String?, language: String, query: String?): Result<List<FreeBook>> =
        try {
            val q = GutendexMapper.openLibraryPublicQuery(query, language)
            val response = attempt(timeoutMs = FallbackTimeoutMs) { openLibrary.searchPublicEbooks(query = q, subject = topic) }
            val books = response.docs.mapNotNull {
                GutendexMapper.fromOpenLibrary(it.title, it.authorName, it.language, it.ebookAccess, it.ia, it.coverId)
            }.filter { GutendexMapper.matchesOpenLibraryLanguage(it.languages, language) }
                // Open Library language data is per work, so drop titles in non-Latin scripts when English is chosen.
                .filter { language != "en" || it.title.all { c -> !c.isLetter() || c.code <= 0x024F } }
            publish(cacheKey, books)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    private fun publish(cacheKey: String, books: List<FreeBook>): Result<List<FreeBook>> {
        books.forEach { known[it.key] = it }
        listCache[cacheKey] = books
        return Result.success(books)
    }

    /** Up to [retries] retries after a short pause; each attempt is capped at [timeoutMs]. */
    private suspend fun <T> attempt(timeoutMs: Long = RequestTimeoutMs, retries: Int = 1, block: suspend () -> T): T {
        var left = retries
        while (true) {
            try {
                return withTimeout(timeoutMs) { block() }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                if (left-- <= 0) throw IOException("Request timed out", e)
            } catch (e: IOException) {
                if (left-- <= 0) throw e
            } catch (e: RuntimeException) {
                if (left-- <= 0) throw e
            }
            delay(RetryDelayMs)
        }
    }

    private companion object {
        const val RequestTimeoutMs = 10_000L
        const val GutendexTimeoutMs = 4_000L
        const val FallbackTimeoutMs = 20_000L
        const val RetryDelayMs = 800L
    }
}

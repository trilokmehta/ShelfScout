package com.shelfscout.di

import android.content.Context
import com.shelfscout.data.remote.OpenLibraryApi
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.shelfscout.data.local.db.AppDatabase
import com.shelfscout.data.local.db.dao.BookDao
import com.shelfscout.data.local.db.dao.FoundBookDao
import com.shelfscout.data.local.db.dao.ScanHistoryDao
import com.shelfscout.data.local.db.dao.ShelfBookDao
import com.shelfscout.data.local.db.dao.WishlistDao
import com.shelfscout.data.local.image.CoverImageCache
import com.shelfscout.data.local.pref.AppPreferences
import com.shelfscout.data.local.pref.DataStoreProvider
import com.shelfscout.data.repository.BookRepository
import com.shelfscout.data.repository.FoundBookRepository
import com.shelfscout.data.repository.ScanHistoryRepository
import com.shelfscout.data.repository.ShelfRepository
import com.shelfscout.data.repository.WishlistRepository
import com.shelfscout.recognition.engine.BookRecognitionEngine
import com.shelfscout.recognition.model.BookReference
import kotlinx.coroutines.flow.stateIn
import com.shelfscout.recognition.match.CoverMatcher
import com.shelfscout.recognition.match.WishlistMatcher
import com.shelfscout.recognition.ocr.TextRecognizerWrapper
import com.shelfscout.recognition.pipeline.RecognitionPipeline
import com.shelfscout.recognition.barcode.BarcodeScannerWrapper
import com.shelfscout.recognition.score.ConfidenceScorer

object ServiceLocator {
    val appScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    private lateinit var database: AppDatabase
    private lateinit var preferences: AppPreferences
    private lateinit var coverCache: CoverImageCache
    private lateinit var applicationContext: Context

    /** Application context, for code that needs Android services without holding an Activity. */
    fun appContext(): Context = applicationContext

    private val playlist: com.shelfscout.data.music.PlaylistRepository by lazy {
        com.shelfscout.data.music.PlaylistRepository(
            bundled = { applicationContext.assets.open("playlist.json").bufferedReader().use { it.readText() } }
        )
    }

    /** Study music track list (downloaded from the manifest in the repo). */
    fun playlistRepository(): com.shelfscout.data.music.PlaylistRepository = playlist

    private val api: OpenLibraryApi by lazy {
        val json = Json { ignoreUnknownKeys = true }
        // Open Library can be slow (trending/search), so allow more than OkHttp's 10 second default
        val client = okhttp3.OkHttpClient.Builder()
            .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(25, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        Retrofit.Builder()
            .client(client)
            .baseUrl("https://openlibrary.org/")
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(OpenLibraryApi::class.java)
    }

    /** Open Library client for small, direct requests such as search suggestions. */
    fun openLibraryApi(): OpenLibraryApi = api

    /** Free-book client: 10 second timeouts, HTTPS only. */
    private val freeBooksClient: okhttp3.OkHttpClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
            .callTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .build()
    }

    private val gutendexApi: com.shelfscout.data.remote.GutendexApi by lazy {
        Retrofit.Builder()
            .client(freeBooksClient)
            .baseUrl("https://gutendex.com/")
            .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(com.shelfscout.data.remote.GutendexApi::class.java)
    }

    private var freeBookRepository: com.shelfscout.data.repository.FreeBookRepository? = null
    private var readingProgressRepository: com.shelfscout.data.repository.ReadingProgressRepository? = null

    /** Free public domain books (Gutendex first, Open Library fallback). */
    fun freeBookRepository(): com.shelfscout.data.repository.FreeBookRepository =
        freeBookRepository ?: com.shelfscout.data.repository.FreeBookRepositoryImpl(
            gutendex = gutendexApi,
            openLibrary = api,
            downloader = com.shelfscout.data.remote.TextDownloader(freeBooksClient),
            offlineDir = java.io.File(applicationContext.filesDir, "free_books")
        ).also { freeBookRepository = it }

    fun readingProgressRepository(): com.shelfscout.data.repository.ReadingProgressRepository =
        readingProgressRepository ?: com.shelfscout.data.repository.ReadingProgressRepositoryImpl(database.readingProgressDao())
            .also { readingProgressRepository = it }

    private var bookRepository: BookRepository? = null
    private var wishlistRepository: WishlistRepository? = null
    private var foundBookRepository: FoundBookRepository? = null
    private var scanHistoryRepository: ScanHistoryRepository? = null
    private var shelfRepository: ShelfRepository? = null

    fun init(context: Context) {
        val appContext = context.applicationContext
        applicationContext = appContext
        database = AppDatabase.getInstance(appContext)
        preferences = DataStoreProvider.create(appContext)
        coverCache = CoverImageCache(appContext)
    }

    val bookDao: BookDao get() = database.bookDao()
    val wishlistDao: WishlistDao get() = database.wishlistDao()
    val foundBookDao: FoundBookDao get() = database.foundBookDao()
    val scanHistoryDao: ScanHistoryDao get() = database.scanHistoryDao()
    val shelfBookDao: ShelfBookDao get() = database.shelfBookDao()

    fun bookRepository(): BookRepository =
        bookRepository ?: run {
            com.shelfscout.data.repository.BookRepositoryImpl(api, bookDao, coverCache).also { bookRepository = it }
        }

    private var authorRepository: com.shelfscout.data.repository.AuthorRepository? = null

    fun authorRepository(): com.shelfscout.data.repository.AuthorRepository =
        authorRepository ?: com.shelfscout.data.repository.AuthorRepositoryImpl(api).also { authorRepository = it }

    fun wishlistRepository(): WishlistRepository =
        wishlistRepository ?: run {
            com.shelfscout.data.repository.WishlistRepositoryImpl(wishlistDao, bookDao).also { wishlistRepository = it }
        }

    fun foundBookRepository(): FoundBookRepository =
        foundBookRepository ?: run {
            com.shelfscout.data.repository.FoundBookRepositoryImpl(foundBookDao, bookDao).also { foundBookRepository = it }
        }

    fun scanHistoryRepository(): ScanHistoryRepository =
        scanHistoryRepository ?: run {
            com.shelfscout.data.repository.ScanHistoryRepositoryImpl(scanHistoryDao).also { scanHistoryRepository = it }
        }

    fun shelfRepository(): ShelfRepository =
        shelfRepository ?: com.shelfscout.data.repository.ShelfRepositoryImpl(shelfBookDao).also { shelfRepository = it }

    fun preferences(): AppPreferences = preferences

    /** Current user settings, always available synchronously (updated as the user changes them). */
    val settings: kotlinx.coroutines.flow.StateFlow<com.shelfscout.data.local.pref.AppSettings> by lazy {
        preferences.settings.stateIn(
            appScope,
            kotlinx.coroutines.flow.SharingStarted.Eagerly,
            com.shelfscout.data.local.pref.AppSettings()
        )
    }
    fun coverCache(): CoverImageCache = coverCache

    // Heavy objects (ML Kit clients, OpenCV cover-feature cache) are created once and reused.
    private val textRecognizer by lazy { TextRecognizerWrapper() }
    private val barcodeScanner by lazy { BarcodeScannerWrapper() }
    private val coverMatcher by lazy { CoverMatcher() }
    private val confidenceScorer by lazy { ConfidenceScorer() }

    fun textRecognizer(): TextRecognizerWrapper = textRecognizer
    fun barcodeScanner(): BarcodeScannerWrapper = barcodeScanner
    fun coverMatcher(): CoverMatcher = coverMatcher
    fun confidenceScorer(): ConfidenceScorer = confidenceScorer

    fun recognitionEngine(wishlist: List<BookReference>): BookRecognitionEngine {
        val matcher = WishlistMatcher(wishlist)
        val pipeline = RecognitionPipeline(textRecognizer(), matcher, confidenceScorer(), barcodeScanner(), coverMatcher())
        return BookRecognitionEngine(pipeline)
    }
}

package com.shelfscout.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.shelfscout.data.local.db.dao.BookDao
import com.shelfscout.data.local.db.dao.FoundBookDao
import com.shelfscout.data.local.db.dao.ReadingProgressDao
import com.shelfscout.data.local.db.dao.ScanHistoryDao
import com.shelfscout.data.local.db.dao.ShelfBookDao
import com.shelfscout.data.local.db.dao.WishlistDao
import com.shelfscout.data.local.db.entity.Book
import com.shelfscout.data.local.db.entity.FoundBook
import com.shelfscout.data.local.db.entity.ReadingProgress
import com.shelfscout.data.local.db.entity.ScanHistory
import com.shelfscout.data.local.db.entity.ShelfBook
import com.shelfscout.data.local.db.entity.WishlistEntry

/** Current schema version. Every change needs an explicit migration; destructive fallback is never used. */
const val DATABASE_VERSION = 3

@Database(
    entities = [Book::class, WishlistEntry::class, FoundBook::class, ScanHistory::class, ShelfBook::class, ReadingProgress::class],
    version = DATABASE_VERSION,
    exportSchema = false
)
@TypeConverters(DateConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun wishlistDao(): WishlistDao
    abstract fun foundBookDao(): FoundBookDao
    abstract fun scanHistoryDao(): ScanHistoryDao
    abstract fun shelfBookDao(): ShelfBookDao
    abstract fun readingProgressDao(): ReadingProgressDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context,
                    AppDatabase::class.java,
                    "app_database.db"
                )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
                .also { INSTANCE = it }
            }
        }
    }
}

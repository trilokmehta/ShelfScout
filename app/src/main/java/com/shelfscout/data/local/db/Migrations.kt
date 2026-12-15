package com.shelfscout.data.local.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Statements for version 1 to 2: adds the My Shelf table. They only create objects and never touch existing rows. */
internal val MIGRATION_1_2_STATEMENTS: List<String> = listOf(
    """
    CREATE TABLE IF NOT EXISTS `shelf_books` (
        `id` INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
        `book_id` INTEGER NOT NULL,
        `added_at` INTEGER NOT NULL,
        `status` TEXT NOT NULL,
        `shelf_name` TEXT,
        FOREIGN KEY(`book_id`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
    )
    """.trimIndent(),
    "CREATE INDEX IF NOT EXISTS `index_shelf_books_book_id` ON `shelf_books` (`book_id`)"
)

val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_1_2_STATEMENTS.forEach { db.execSQL(it) }
    }
}

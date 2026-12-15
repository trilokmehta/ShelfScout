package com.shelfscout.data.local.db

import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

/** Records every execSQL call so the migration can be checked without an Android device. */
class ShelfMigrationTest {

    private fun runMigration(): List<String> {
        val statements = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            if (method.name == "execSQL") statements += args[0] as String
            null
        } as SupportSQLiteDatabase
        MIGRATION_1_2.migrate(db)
        return statements
    }

    @Test fun migrationGoesFromVersion1To2() {
        assertEquals(1, MIGRATION_1_2.startVersion)
        assertEquals(2, MIGRATION_1_2.endVersion)
        assertTrue(DATABASE_VERSION >= 2)
    }

    @Test fun createsShelfTableAndIndex() {
        val sql = runMigration().joinToString("\n")
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS `shelf_books`"))
        assertTrue(sql.contains("`id` INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT"))
        assertTrue(sql.contains("`book_id` INTEGER NOT NULL"))
        assertTrue(sql.contains("`added_at` INTEGER NOT NULL"))
        assertTrue(sql.contains("`status` TEXT NOT NULL"))
        assertTrue(sql.contains("`shelf_name` TEXT"))
        assertTrue(sql.contains("FOREIGN KEY(`book_id`) REFERENCES `books`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE"))
        assertTrue(sql.contains("CREATE INDEX IF NOT EXISTS `index_shelf_books_book_id` ON `shelf_books` (`book_id`)"))
    }

    @Test fun neverDropsDeletesOrAltersExistingData() {
        val statements = runMigration()
        assertEquals(2, statements.size)
        statements.forEach { sql ->
            val upper = sql.trim().uppercase()
            assertTrue(upper.startsWith("CREATE TABLE IF NOT EXISTS") || upper.startsWith("CREATE INDEX IF NOT EXISTS"))
            assertFalse(upper.startsWith("DROP"))
            assertFalse(upper.startsWith("DELETE"))
            assertFalse(upper.startsWith("ALTER"))
            assertFalse(upper.startsWith("UPDATE"))
            assertFalse(upper.startsWith("INSERT"))
        }
    }
}

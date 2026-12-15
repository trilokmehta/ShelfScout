package com.shelfscout.data.local.db

import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

/** Checks the version 2 to 3 migration (reading progress table) without a device. */
class ReadingProgressMigrationTest {

    private fun runMigration(): List<String> {
        val statements = mutableListOf<String>()
        val db = Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            if (method.name == "execSQL") statements += args[0] as String
            null
        } as SupportSQLiteDatabase
        MIGRATION_2_3.migrate(db)
        return statements
    }

    @Test fun migrationGoesFromVersion2To3() {
        assertEquals(2, MIGRATION_2_3.startVersion)
        assertEquals(3, MIGRATION_2_3.endVersion)
        assertEquals(3, DATABASE_VERSION)
    }

    @Test fun createsReadingProgressTableAndIndex() {
        val sql = runMigration().joinToString("\n")
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS `reading_progress`"))
        assertTrue(sql.contains("`book_key` TEXT NOT NULL PRIMARY KEY"))
        assertTrue(sql.contains("`position` INTEGER NOT NULL"))
        assertTrue(sql.contains("`updated_at` INTEGER NOT NULL"))
        assertTrue(sql.contains("`title` TEXT NOT NULL"))
        assertTrue(sql.contains("`author` TEXT"))
        assertTrue(sql.contains("`text_url` TEXT"))
        assertTrue(sql.contains("CREATE INDEX IF NOT EXISTS `index_reading_progress_updated_at` ON `reading_progress` (`updated_at`)"))
    }

    @Test fun onlyCreatesNeverDropsOrAltersExistingData() {
        runMigration().forEach { sql ->
            val upper = sql.trim().uppercase()
            assertTrue(upper.startsWith("CREATE TABLE IF NOT EXISTS") || upper.startsWith("CREATE INDEX IF NOT EXISTS"))
            assertFalse(upper.startsWith("DROP"))
            assertFalse(upper.startsWith("DELETE"))
            assertFalse(upper.startsWith("ALTER"))
            assertFalse(upper.startsWith("UPDATE"))
        }
    }
}

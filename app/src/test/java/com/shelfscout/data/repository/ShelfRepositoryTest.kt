package com.shelfscout.data.repository

import com.shelfscout.data.local.db.dao.ShelfBookDao
import com.shelfscout.data.local.db.dao.ShelfRow
import com.shelfscout.data.local.db.entity.ShelfBook
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Date

/** In-memory DAO. [titles] maps book id to the title the join would return. */
private class FakeShelfBookDao(private val titles: Map<Long, String>) : ShelfBookDao {
    val entries = mutableListOf<ShelfBook>()
    private var nextId = 1L
    private val rows = MutableStateFlow<List<ShelfRow>>(emptyList())

    private fun refresh() {
        rows.value = entries.map { e ->
            ShelfRow(
                entryId = e.id, bookId = e.bookId, title = titles.getValue(e.bookId), authors = null,
                isbn13 = null, publicationYear = null, coverLocalPath = null, status = e.status,
                addedAt = e.addedAt, shelfName = e.shelfName
            )
        }
    }

    override suspend fun insert(entry: ShelfBook): Long {
        val id = nextId++
        entries += entry.copy(id = id)
        refresh()
        return id
    }

    override suspend fun getByBookId(bookId: Long): ShelfBook? = entries.firstOrNull { it.bookId == bookId }

    override fun observeItems(): Flow<List<ShelfRow>> = rows

    override suspend fun updateStatus(entryId: Long, status: String) {
        entries.replaceAll { if (it.id == entryId) it.copy(status = status) else it }
        refresh()
    }

    override suspend fun updateShelfName(entryId: Long, shelfName: String?) {
        entries.replaceAll { if (it.id == entryId) it.copy(shelfName = shelfName) else it }
        refresh()
    }

    override suspend fun delete(entryId: Long) {
        entries.removeAll { it.id == entryId }
        refresh()
    }
}

class ShelfRepositoryTest {
    private val dao = FakeShelfBookDao(mapOf(1L to "Dune", 2L to "Emma"))
    private val repo = ShelfRepositoryImpl(dao)

    @Test fun addingTheSameBookTwiceKeepsOneEntry() = runBlocking {
        val first = repo.addToShelf(1)
        val second = repo.addToShelf(1, status = "read", shelfName = "Other")
        assertEquals(first, second)
        assertEquals(1, dao.entries.size)
        assertEquals("unread", dao.entries[0].status)
    }

    @Test fun shelfNameIsTrimmedAndBlankBecomesUnsorted() = runBlocking {
        repo.addToShelf(1, shelfName = "  Poetry   shelf ")
        repo.addToShelf(2, shelfName = "   ")
        assertEquals("Poetry shelf", dao.entries[0].shelfName)
        assertNull(dao.entries[1].shelfName)
    }

    @Test fun invalidStatusIsRejected() = runBlocking {
        try {
            repo.addToShelf(1, status = "lent-out")
            fail("expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            assertTrue(dao.entries.isEmpty())
        }
    }

    @Test fun observeShelfReflectsAddMoveStatusAndRemove() = runBlocking {
        val id = repo.addToShelf(1)
        var shelf = repo.observeShelf().first()
        assertEquals(1, shelf.size)
        assertEquals("Dune", shelf[0].title)

        repo.updateStatus(id, "reading")
        repo.moveToShelf(id, "Sci-fi")
        shelf = repo.observeShelf().first()
        assertEquals("reading", shelf[0].status)
        assertEquals("Sci-fi", shelf[0].shelfName)

        repo.remove(id)
        assertTrue(repo.observeShelf().first().isEmpty())
    }

    @Test fun entryLookupByBookId() = runBlocking {
        val id = repo.addToShelf(2)
        assertEquals(id, repo.getEntryByBookId(2)?.id)
        assertNull(repo.getEntryByBookId(1))
    }

    @Test fun addedAtIsSetWhenAdding() = runBlocking {
        val before = Date().time
        repo.addToShelf(1)
        assertTrue(dao.entries[0].addedAt.time >= before)
    }
}

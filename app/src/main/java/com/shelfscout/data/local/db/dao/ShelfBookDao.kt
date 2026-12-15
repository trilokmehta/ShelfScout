package com.shelfscout.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.shelfscout.data.local.db.entity.ShelfBook
import kotlinx.coroutines.flow.Flow
import java.util.Date

/** One shelf entry joined with its book, ready to display. */
data class ShelfRow(
    val entryId: Long,
    val bookId: Long,
    val title: String,
    val authors: String?,
    val isbn13: String?,
    val publicationYear: Int?,
    val coverLocalPath: String?,
    val status: String,
    val addedAt: Date,
    val shelfName: String?
)

@Dao
interface ShelfBookDao {
    @Insert
    suspend fun insert(entry: ShelfBook): Long

    @Query("SELECT * FROM shelf_books WHERE book_id = :bookId LIMIT 1")
    suspend fun getByBookId(bookId: Long): ShelfBook?

    @Query(
        """
        SELECT s.id AS entryId, s.book_id AS bookId, b.title AS title, b.authors AS authors,
               b.isbn13 AS isbn13, b.publication_year AS publicationYear,
               b.cover_local_path AS coverLocalPath, s.status AS status,
               s.added_at AS addedAt, s.shelf_name AS shelfName
        FROM shelf_books AS s
        INNER JOIN books AS b ON b.id = s.book_id
        ORDER BY s.added_at DESC
        """
    )
    fun observeItems(): Flow<List<ShelfRow>>

    @Query("UPDATE shelf_books SET status = :status WHERE id = :entryId")
    suspend fun updateStatus(entryId: Long, status: String)

    @Query("UPDATE shelf_books SET shelf_name = :shelfName WHERE id = :entryId")
    suspend fun updateShelfName(entryId: Long, shelfName: String?)

    @Query("DELETE FROM shelf_books WHERE id = :entryId")
    suspend fun delete(entryId: Long)
}

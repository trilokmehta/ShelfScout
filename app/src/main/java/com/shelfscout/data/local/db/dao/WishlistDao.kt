package com.shelfscout.data.local.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.shelfscout.data.local.db.entity.WishlistEntry
import kotlinx.coroutines.flow.Flow

@Dao
interface WishlistDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: WishlistEntry): Long

    @Query("SELECT * FROM wishlist_entries WHERE book_id = :bookId LIMIT 1")
    suspend fun getByBookId(bookId: Long): WishlistEntry?

    @Query("SELECT * FROM wishlist_entries ORDER BY added_at DESC")
    fun getAll(): Flow<List<WishlistEntry>>

    @Query("SELECT * FROM wishlist_entries WHERE status = :status ORDER BY added_at DESC")
    fun getByStatus(status: String): Flow<List<WishlistEntry>>

    @Update
    suspend fun update(entry: WishlistEntry)

    @Delete
    suspend fun delete(entry: WishlistEntry)

    @Query("DELETE FROM wishlist_entries WHERE book_id = :bookId")
    suspend fun deleteByBookId(bookId: Long)

    @Query("UPDATE wishlist_entries SET status = :status WHERE id = :entryId")
    suspend fun updateStatus(entryId: Long, status: String)

    @Query("UPDATE wishlist_entries SET notes = :notes WHERE id = :entryId")
    suspend fun updateNotes(entryId: Long, notes: String?)

    @Query("SELECT * FROM wishlist_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): WishlistEntry?
}

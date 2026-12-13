package com.shelfscout.data.local.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.shelfscout.data.local.db.entity.Book
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(book: Book): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(books: List<Book>): List<Long>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun getById(id: Long): Book?

    @Query("SELECT * FROM books WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<Book>

    @Query("SELECT * FROM books WHERE provider_id = :providerId LIMIT 1")
    suspend fun getByProviderId(providerId: String): Book?

    @Query("SELECT * FROM books WHERE lower(title) LIKE '%' || lower(:query) || '%' OR lower(normalized_title) LIKE '%' || lower(:query) || '%'")
    fun searchByTitle(query: String): Flow<List<Book>>

    @Query("SELECT * FROM books WHERE lower(authors) LIKE '%' || lower(:query) || '%'")
    fun searchByAuthor(query: String): Flow<List<Book>>

    @Query("SELECT * FROM books ORDER BY title COLLATE NOCASE ASC")
    fun getAllSortedByTitle(): Flow<List<Book>>

    @Query("SELECT * FROM books ORDER BY created_at DESC")
    fun getAllSortedByDate(): Flow<List<Book>>

    @Update
    suspend fun update(book: Book)

    @Delete
    suspend fun delete(book: Book)
}

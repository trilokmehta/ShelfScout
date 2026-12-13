package com.shelfscout.data.local.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.shelfscout.data.local.db.entity.FoundBook
import kotlinx.coroutines.flow.Flow

@Dao
interface FoundBookDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(foundBook: FoundBook): Long

    @Query("SELECT * FROM found_books WHERE book_id = :bookId LIMIT 1")
    suspend fun getByBookId(bookId: Long): FoundBook?

    @Query("SELECT * FROM found_books ORDER BY found_at DESC")
    fun getAll(): Flow<List<FoundBook>>

    @Update
    suspend fun update(foundBook: FoundBook)

    @Delete
    suspend fun delete(foundBook: FoundBook)
}

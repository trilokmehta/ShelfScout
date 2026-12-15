package com.shelfscout.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Date

/** A book the user owns. One row per book; [status] is unread, reading or read. */
@Entity(
    tableName = "shelf_books",
    indices = [Index(value = ["book_id"])],
    foreignKeys = [
        ForeignKey(
            entity = Book::class,
            parentColumns = ["id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ShelfBook(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "book_id") val bookId: Long,
    @ColumnInfo(name = "added_at") val addedAt: Date = Date(),
    @ColumnInfo(name = "status") val status: String = "unread",
    @ColumnInfo(name = "shelf_name") val shelfName: String? = null
)

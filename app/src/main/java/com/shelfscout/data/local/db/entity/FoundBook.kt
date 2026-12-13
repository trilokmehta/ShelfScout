package com.shelfscout.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Date

@Entity(
    tableName = "found_books",
    indices = [
        Index(value = ["book_id"]),
        Index(value = ["found_at"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = Book::class,
            parentColumns = ["id"],
            childColumns = ["book_id"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class FoundBook(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "book_id") val bookId: Long,
    @ColumnInfo(name = "found_at") val foundAt: Date = Date(),
    @ColumnInfo(name = "confidence_score") val confidenceScore: Float = 0f,
    @ColumnInfo(name = "recognition_method") val recognitionMethod: String = "ocr",
    @ColumnInfo(name = "purchase_status") val purchaseStatus: String = "found"
)

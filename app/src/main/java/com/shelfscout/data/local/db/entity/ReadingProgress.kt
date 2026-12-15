package com.shelfscout.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Where the user stopped in a free book. One row per book; [position] is a paragraph index. */
@Entity(
    tableName = "reading_progress",
    indices = [Index(value = ["updated_at"])]
)
data class ReadingProgress(
    @PrimaryKey @ColumnInfo(name = "book_key") val bookKey: String,
    @ColumnInfo(name = "position") val position: Int,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "author") val author: String?,
    @ColumnInfo(name = "text_url") val textUrl: String?
)

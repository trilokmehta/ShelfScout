package com.shelfscout.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Date

@Entity(
    tableName = "books",
    indices = [
        Index(value = ["provider_id"], unique = true),
        Index(value = ["title"]),
        Index(value = ["normalized_title"]),
        Index(value = ["isbn13"]),
        Index(value = ["isbn10"])
    ]
)
data class Book(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "provider_id") val providerId: String?,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "normalized_title") val normalizedTitle: String,
    @ColumnInfo(name = "authors") val authors: String?,
    @ColumnInfo(name = "isbn10") val isbn10: String?,
    @ColumnInfo(name = "isbn13") val isbn13: String?,
    @ColumnInfo(name = "publisher") val publisher: String?,
    @ColumnInfo(name = "publication_year") val publicationYear: Int?,
    @ColumnInfo(name = "edition") val edition: String?,
    @ColumnInfo(name = "cover_local_path") val coverLocalPath: String?,
    @ColumnInfo(name = "created_at") val createdAt: Date = Date()
)

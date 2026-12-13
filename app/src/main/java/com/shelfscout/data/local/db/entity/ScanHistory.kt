package com.shelfscout.data.local.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Date

@Entity(
    tableName = "scan_history",
    indices = [Index(value = ["scan_date"])]
)
data class ScanHistory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "scan_type") val scanType: String,
    @ColumnInfo(name = "scan_date") val scanDate: Date = Date(),
    @ColumnInfo(name = "matches_found") val matchesFound: Int = 0,
    @ColumnInfo(name = "duration_ms") val durationMs: Long = 0
)

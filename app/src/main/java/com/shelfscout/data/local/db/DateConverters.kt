package com.shelfscout.data.local.db

import androidx.room.TypeConverter
import java.util.Date

class DateConverters {
    @TypeConverter
    fun dateToTimestamp(date: Date?): Long? = date?.time

    @TypeConverter
    fun timestampToDate(timestamp: Long?): Date? = timestamp?.let { Date(it) }
}

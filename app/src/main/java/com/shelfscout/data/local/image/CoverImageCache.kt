package com.shelfscout.data.local.image

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

class CoverImageCache(private val context: Context) {
    private val coverDir: File = File(context.filesDir, "covers")

    init {
        coverDir.mkdirs()
    }

    fun saveCover(bookId: String, bytes: ByteArray): String? {
        val file = File(coverDir, "$bookId.jpg")
        return try {
            FileOutputStream(file).use { it.write(bytes) }
            file.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    fun saveCoverFromStream(bookId: String, input: InputStream): String? {
        val file = File(coverDir, "$bookId.jpg")
        return try {
            input.use { inStream ->
                FileOutputStream(file).use { out ->
                    inStream.copyTo(out)
                }
            }
            file.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    fun loadCover(bookId: String): File? {
        val file = File(coverDir, "$bookId.jpg")
        return if (file.exists()) file else null
    }

    fun coverPath(bookId: String): String = File(coverDir, "$bookId.jpg").absolutePath

    fun deleteCover(bookId: String) {
        File(coverDir, "$bookId.jpg").delete()
    }

    fun clearAllCovers() {
        coverDir.listFiles()?.forEach { it.delete() }
    }

    fun coverSizeBytes(bookId: String): Long {
        val file = File(coverDir, "$bookId.jpg")
        return if (file.exists()) file.length() else 0
    }

    fun totalCoverSizeBytes(): Long =
        coverDir.listFiles()?.sumOf { it.length() } ?: 0

    fun coverCount(): Int = coverDir.listFiles()?.size ?: 0
}

package com.shelfscout.recognition.engine

import android.graphics.Bitmap
import androidx.camera.core.ImageProxy
import com.shelfscout.recognition.model.BookReference
import com.shelfscout.recognition.model.MatchResult
import com.shelfscout.recognition.pipeline.RecognitionPipeline

class BookRecognitionEngine(private val pipeline: RecognitionPipeline) {
    suspend fun scan(bitmap: Bitmap, wishlist: List<BookReference>): List<MatchResult> =
        pipeline.process(bitmap, wishlist)

    suspend fun scanImageProxy(imageProxy: ImageProxy, rotationDegrees: Int, wishlist: List<BookReference>): List<MatchResult> =
        pipeline.processImageProxy(imageProxy, rotationDegrees, wishlist)
}

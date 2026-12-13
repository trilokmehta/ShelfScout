package com.shelfscout.recognition.pipeline

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageProxy
import com.shelfscout.recognition.barcode.BarcodeScannerWrapper
import com.shelfscout.recognition.match.CoverMatcher
import com.shelfscout.recognition.match.IsbnMatcher
import com.shelfscout.recognition.match.WishlistMatcher
import com.shelfscout.recognition.model.BookReference
import com.shelfscout.recognition.model.MatchLevel
import com.shelfscout.recognition.model.MatchResult
import com.shelfscout.recognition.ocr.TextRecognizerWrapper
import com.shelfscout.recognition.preprocess.ImagePreprocessor
import com.shelfscout.recognition.score.ConfidenceScorer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/**
 * Runs three independent recognisers on each image and merges them per book:
 * ISBN barcode (most reliable), cover image matching, and title/author OCR.
 */
class RecognitionPipeline(
    private val textRecognizer: TextRecognizerWrapper,
    private val matcher: WishlistMatcher,
    private val scorer: ConfidenceScorer,
    private val barcodeScanner: BarcodeScannerWrapper = BarcodeScannerWrapper(),
    private val coverMatcher: CoverMatcher = CoverMatcher()
) {
    suspend fun process(bitmap: Bitmap, wishlist: List<BookReference>): List<MatchResult> {
        val processed = ImagePreprocessor.preprocess(bitmap)

        // The three recognisers are independent, so run them concurrently instead of one after another.
        val results = coroutineScope {
            val barcode = async {
                runCatching { barcodeScanner.scan(processed) }.getOrNull()?.let { IsbnMatcher.match(it, wishlist) }.orEmpty()
            }
            val cover = async(Dispatchers.Default) {
                runCatching { coverMatcher.match(processed, wishlist) }.getOrNull().orEmpty()
            }
            val text = async {
                runCatching { textRecognizer.recognize(processed) }.getOrNull()
                    ?.let { matcher.findMatches(it.textBoxes, wishlist) }.orEmpty()
            }
            barcode.await() + cover.await() + text.await()
        }
        return merge(results)
    }

    suspend fun processImageProxy(imageProxy: ImageProxy, rotationDegrees: Int, wishlist: List<BookReference>): List<MatchResult> {
        val bitmap = withContext(Dispatchers.Default) {
            val raw = imageProxy.toBitmap()
            if (rotationDegrees == 0) raw else {
                val m = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
            }
        }
        return process(bitmap, wishlist)
    }

    /** One result per book: the most confident method wins; agreeing methods raise confidence. */
    private fun merge(all: List<MatchResult>): List<MatchResult> =
        all.groupBy { it.bookId }.map { (_, group) ->
            val best = group.maxBy { it.confidence }
            val methods = group.map { it.method }.distinct()
            val boosted = if (methods.size > 1) minOf(100f, best.confidence + 8f) else best.confidence
            // keep the rotated outline if any method (the cover matcher) produced one
            best.copy(confidence = boosted, method = methods.joinToString("+"), quad = best.quad ?: group.firstNotNullOfOrNull { it.quad })
        }.map { it.copy(level = scorer.classify(it.confidence)) }
            .filter { it.level != MatchLevel.None }
            .sortedByDescending { it.confidence }
}

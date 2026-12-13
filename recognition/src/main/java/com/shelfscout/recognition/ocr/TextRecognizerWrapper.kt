package com.shelfscout.recognition.ocr

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.shelfscout.recognition.model.OcrResult
import com.shelfscout.recognition.model.TextBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Book spines are usually printed sideways, so every image is read upright and rotated both ways.
 * All boxes are returned in normalized (0..1) coordinates of the upright image.
 */
class TextRecognizerWrapper {
    private val recognizer: TextRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun recognize(bitmap: Bitmap): OcrResult = withContext(Dispatchers.Default) {
        recognizeUpright(downscale(bitmap))
    }

    suspend fun recognize(imageProxy: ImageProxy, rotationDegrees: Int): OcrResult = withContext(Dispatchers.Default) {
        val raw = imageProxy.toBitmap()
        val upright = if (rotationDegrees != 0) rotate(raw, rotationDegrees) else raw
        recognizeUpright(downscale(upright))
    }

    private suspend fun recognizeUpright(bitmap: Bitmap): OcrResult {
        // Read the three orientations concurrently; each returns its own boxes and text.
        val passes = coroutineScope {
            intArrayOf(0, 90, 270).map { angle ->
                async {
                    val img = if (angle == 0) bitmap else rotate(bitmap, angle)
                    try {
                        val result = recognizer.process(InputImage.fromBitmap(img, 0)).await()
                        val w = img.width.toFloat()
                        val h = img.height.toFloat()
                        val found = ArrayList<TextBox>()
                        for (block in result.textBlocks) {
                            for (line in block.lines) {
                                val b = line.boundingBox ?: continue
                                found += toUpright(angle, b.left / w, b.top / h, b.right / w, b.bottom / h, line.text)
                            }
                        }
                        found to result.text
                    } finally {
                        if (img !== bitmap) img.recycle()
                    }
                }
            }.awaitAll()
        }
        val boxes = passes.flatMap { it.first }
        val text = passes.joinToString("\n") { it.second }
        return OcrResult(textBoxes = boxes, fullText = text)
    }

    /** Maps a box found in an image rotated clockwise by [angle] back to the upright image. */
    private fun toUpright(angle: Int, l: Float, t: Float, r: Float, b: Float, text: String): TextBox = when (angle) {
        90 -> TextBox(text, left = t, top = 1f - r, right = b, bottom = 1f - l)
        270 -> TextBox(text, left = 1f - b, top = l, right = 1f - t, bottom = r)
        else -> TextBox(text, l, t, r, b)
    }

    private fun rotate(src: Bitmap, degrees: Int): Bitmap {
        val m = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    private fun downscale(src: Bitmap, maxSide: Int = 1280): Bitmap {
        val longest = maxOf(src.width, src.height)
        if (longest <= maxSide) return src
        val scale = maxSide.toFloat() / longest
        return Bitmap.createScaledBitmap(src, (src.width * scale).toInt(), (src.height * scale).toInt(), true)
    }
}

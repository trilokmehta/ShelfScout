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
 * Book spines are usually printed sideways, so every image is read upright, rotated both ways and upside down.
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

    /** When false, only upright / sideways text is read (4 passes instead of 8): faster, easier on the battery. */
    @Volatile var thoroughAngles: Boolean = true

    private suspend fun recognizeUpright(bitmap: Bitmap): OcrResult {
        // Read the three orientations concurrently; each returns its own boxes and text.
        val passes = coroutineScope {
            (if (thoroughAngles) intArrayOf(0, 90, 180, 270, 45, 135, 225, 315) else intArrayOf(0, 90, 180, 270)).map { angle ->
                async {
                    if (angle % 90 != 0) return@async recognizeTilted(bitmap, angle)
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

    /**
     * Reads a book lying at an in-between angle: the image is rotated by [angle] (clockwise) so the text ends
     * up roughly level for ML Kit, then each line's corner points are mapped back to the original image.
     */
    private suspend fun recognizeTilted(src: Bitmap, angle: Int): Pair<List<TextBox>, String> {
        val base = downscale(src, 1280)
        val rad = Math.toRadians(angle.toDouble())
        val cos = Math.cos(rad).toFloat()
        val sin = Math.sin(rad).toFloat()
        val w = base.width.toFloat()
        val h = base.height.toFloat()
        // bounding box of the rotated image: Bitmap.createBitmap shifts it so its top-left is (minX, minY)
        val xs = floatArrayOf(0f, w * cos, w * cos - h * sin, -h * sin)
        val ys = floatArrayOf(0f, w * sin, w * sin + h * cos, h * cos)
        val minX = xs.min()
        val minY = ys.min()
        val img = rotate(base, angle)
        try {
            val result = recognizer.process(InputImage.fromBitmap(img, 0)).await()
            val found = ArrayList<TextBox>()
            for (block in result.textBlocks) {
                for (line in block.lines) {
                    val corners = line.cornerPoints ?: continue
                    var l = 1f; var t = 1f; var r = 0f; var b = 0f
                    for (p in corners) {
                        // inverse of: p' = R * p - min
                        val qx = p.x + minX
                        val qy = p.y + minY
                        val ox = (qx * cos + qy * sin) / w
                        val oy = (-qx * sin + qy * cos) / h
                        l = minOf(l, ox); t = minOf(t, oy); r = maxOf(r, ox); b = maxOf(b, oy)
                    }
                    l = l.coerceIn(0f, 1f); t = t.coerceIn(0f, 1f); r = r.coerceIn(0f, 1f); b = b.coerceIn(0f, 1f)
                    if (r - l > 0.005f && b - t > 0.005f) found += TextBox(line.text, l, t, r, b)
                }
            }
            return found to result.text
        } finally {
            img.recycle()
            if (base !== src) base.recycle()
        }
    }

    /** Maps a box found in an image rotated clockwise by [angle] back to the upright image. */
    private fun toUpright(angle: Int, l: Float, t: Float, r: Float, b: Float, text: String): TextBox = when (angle) {
        90 -> TextBox(text, left = t, top = 1f - r, right = b, bottom = 1f - l)
        270 -> TextBox(text, left = 1f - b, top = l, right = 1f - t, bottom = r)
        180 -> TextBox(text, left = 1f - r, top = 1f - b, right = 1f - l, bottom = 1f - t)
        else -> TextBox(text, l, t, r, b)
    }

    private fun rotate(src: Bitmap, degrees: Int): Bitmap {
        val m = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    private fun downscale(src: Bitmap, maxSide: Int = 2000): Bitmap {
        val longest = maxOf(src.width, src.height)
        if (longest <= maxSide) return src
        val scale = maxSide.toFloat() / longest
        return Bitmap.createScaledBitmap(src, (src.width * scale).toInt(), (src.height * scale).toInt(), true)
    }
}

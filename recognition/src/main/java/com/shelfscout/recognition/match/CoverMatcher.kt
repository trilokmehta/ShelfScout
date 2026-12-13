package com.shelfscout.recognition.match

import android.graphics.Bitmap
import com.shelfscout.recognition.model.BookReference
import com.shelfscout.recognition.model.MatchLevel
import com.shelfscout.recognition.model.MatchResult
import com.shelfscout.recognition.model.TextBox
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.calib3d.Calib3d
import org.opencv.core.DMatch
import org.opencv.core.Mat
import org.opencv.core.MatOfDMatch
import org.opencv.core.MatOfKeyPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.features2d.BFMatcher
import org.opencv.features2d.ORB
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import java.io.File

/**
 * Offline cover recognition: ORB features of each saved cover are matched against the camera image,
 * and a RANSAC homography confirms the cover really appears (any size, rotation or angle).
 */
class CoverMatcher {
    private class CoverFeatures(val keypoints: MatOfKeyPoint, val descriptors: Mat, val width: Int, val height: Int)

    private val ready: Boolean = try { OpenCVLoader.initLocal() } catch (_: Throwable) { false }
    private val cache = HashMap<String, CoverFeatures?>()
    private val orbCover by lazy { ORB.create(700) }
    private val orbFrame by lazy { ORB.create(3000) }

    fun match(frame: Bitmap, books: List<BookReference>): List<MatchResult> {
        if (!ready) return emptyList()
        val withCovers = books.filter { it.coverPath != null && File(it.coverPath).exists() }
        if (withCovers.isEmpty()) return emptyList()

        val frameMat = Mat()
        val gray = Mat()
        val frameKp = MatOfKeyPoint()
        val frameDesc = Mat()
        try {
            Utils.bitmapToMat(frame, frameMat)
            Imgproc.cvtColor(frameMat, gray, Imgproc.COLOR_RGBA2GRAY)
            val scale = 1440.0 / maxOf(gray.cols(), gray.rows())
            if (scale < 1.0) Imgproc.resize(gray, gray, Size(gray.cols() * scale, gray.rows() * scale))
            orbFrame.detectAndCompute(gray, Mat(), frameKp, frameDesc)
            if (frameDesc.empty() || frameDesc.rows() < 20) return emptyList()
            val fw = gray.cols().toFloat()
            val fh = gray.rows().toFloat()
            val frameKeypoints = frameKp.toArray()

            val matcher = BFMatcher.create(org.opencv.core.Core.NORM_HAMMING, false)
            return withCovers.mapNotNull { book ->
                val cover = featuresFor(book.coverPath!!) ?: return@mapNotNull null
                matchOne(book, cover, frameKeypoints, frameDesc, matcher, fw, fh)
            }.sortedByDescending { it.confidence }
        } finally {
            frameMat.release(); gray.release(); frameKp.release(); frameDesc.release()
        }
    }

    private fun matchOne(
        book: BookReference,
        cover: CoverFeatures,
        frameKeypoints: Array<org.opencv.core.KeyPoint>,
        frameDesc: Mat,
        matcher: BFMatcher,
        fw: Float,
        fh: Float
    ): MatchResult? {
        val knn = ArrayList<MatOfDMatch>()
        matcher.knnMatch(cover.descriptors, frameDesc, knn, 2)
        val good = ArrayList<DMatch>()
        for (pair in knn) {
            val m = pair.toArray()
            if (m.size >= 2 && m[0].distance < 0.75f * m[1].distance) good += m[0]
        }
        if (good.size < 8) return null

        val coverKp = cover.keypoints.toArray()
        val src = MatOfPoint2f(*good.map { coverKp[it.queryIdx].pt }.toTypedArray())
        val dst = MatOfPoint2f(*good.map { frameKeypoints[it.trainIdx].pt }.toTypedArray())
        val mask = Mat()
        val h = Calib3d.findHomography(src, dst, Calib3d.RANSAC, 4.0, mask)
        if (h.empty()) return null
        val inliers = org.opencv.core.Core.countNonZero(mask)
        if (inliers < 8) return null

        // project cover corners into the frame to get a plausible quadrilateral
        val corners = MatOfPoint2f(
            Point(0.0, 0.0), Point(cover.width.toDouble(), 0.0),
            Point(cover.width.toDouble(), cover.height.toDouble()), Point(0.0, cover.height.toDouble())
        )
        val out = MatOfPoint2f()
        org.opencv.core.Core.perspectiveTransform(corners, out, h)
        val pts = out.toArray()
        val xs = pts.map { it.x }
        val ys = pts.map { it.y }
        val w = xs.max() - xs.min()
        val ht = ys.max() - ys.min()
        // reject degenerate / absurd projections
        if (w < fw * 0.03 || ht < fh * 0.03 || w > fw * 1.6 || ht > fh * 1.6) return null

        val confidence = minOf(99f, 40f + inliers * 3f)
        val level = if (confidence >= 80f) MatchLevel.Strong else if (confidence >= 55f) MatchLevel.Possible else return null
        val box = TextBox(
            book.title,
            left = (xs.min() / fw).toFloat().coerceIn(0f, 1f),
            top = (ys.min() / fh).toFloat().coerceIn(0f, 1f),
            right = (xs.max() / fw).toFloat().coerceIn(0f, 1f),
            bottom = (ys.max() / fh).toFloat().coerceIn(0f, 1f)
        )
        // keep the true (rotated) outline when the projection is a sane convex quadrilateral
        val quad = FloatArray(8) { i ->
            val p = pts[i / 2]
            (if (i % 2 == 0) p.x / fw else p.y / fh).toFloat()
        }
        return MatchResult(book.id, book.title, book.authors, confidence, level, listOf(box), "cover", quad.takeIf { isConvex(it) })
    }

    private fun isConvex(q: FloatArray): Boolean {
        var sign = 0
        for (i in 0 until 4) {
            val j = (i + 1) % 4
            val k = (i + 2) % 4
            val cross = (q[2 * j] - q[2 * i]) * (q[2 * k + 1] - q[2 * j + 1]) -
                (q[2 * j + 1] - q[2 * i + 1]) * (q[2 * k] - q[2 * j])
            val s = if (cross > 0) 1 else if (cross < 0) -1 else 0
            if (s == 0) return false
            if (sign == 0) sign = s else if (s != sign) return false
        }
        return true
    }

    private fun featuresFor(path: String): CoverFeatures? = cache.getOrPut(path) {
        val mat = Imgcodecs.imread(path, Imgcodecs.IMREAD_GRAYSCALE)
        if (mat.empty()) return@getOrPut null
        val scale = 360.0 / maxOf(mat.cols(), mat.rows())
        if (scale < 1.0) Imgproc.resize(mat, mat, Size(mat.cols() * scale, mat.rows() * scale))
        val kp = MatOfKeyPoint()
        val desc = Mat()
        orbCover.detectAndCompute(mat, Mat(), kp, desc)
        if (desc.empty() || desc.rows() < 15) null else CoverFeatures(kp, desc, mat.cols(), mat.rows())
    }
}

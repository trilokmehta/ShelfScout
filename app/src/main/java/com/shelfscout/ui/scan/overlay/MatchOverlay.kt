package com.shelfscout.ui.scan.overlay

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shelfscout.recognition.model.MatchLevel
import com.shelfscout.recognition.model.MatchResult
import com.shelfscout.theme.PossibleMatchAmber
import com.shelfscout.theme.StrongMatchGreen

/**
 * Draws one clear highlight per matched book: dimmed surroundings, a glowing frame with corner
 * brackets, and a label with the title and confidence.
 *
 * [imageAspect] is width/height of the analysed image; [fill] = true when the image is cropped to
 * fill this canvas (camera preview), false when it is letterboxed (a captured photo).
 */
@Composable
fun MatchOverlay(
    matches: List<MatchResult>,
    modifier: Modifier = Modifier,
    imageAspect: Float = 0.75f,
    fill: Boolean = true,
    alpha: Float = 1f
) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier = modifier) {
        if (matches.isEmpty() || alpha <= 0f) return@Canvas
        val cw = size.width
        val ch = size.height
        val scale = if (fill) maxOf(cw / imageAspect, ch / 1f) else minOf(cw / imageAspect, ch / 1f)
        val dw = imageAspect * scale
        val dh = scale
        val ox = (cw - dw) / 2f
        val oy = (ch - dh) / 2f

        matches.forEach { match ->
            val quad = match.quad
            if (quad != null) {
                drawTiltedMatch(match, quad, ox, oy, dw, dh, alpha, measurer)
                return@forEach
            }
            if (match.matchedBoxes.isEmpty()) return@forEach
            val pad = 10.dp.toPx()
            val l = (ox + match.matchedBoxes.minOf { it.left } * dw - pad).coerceIn(0f, cw)
            val t = (oy + match.matchedBoxes.minOf { it.top } * dh - pad).coerceIn(0f, ch)
            val r = (ox + match.matchedBoxes.maxOf { it.right } * dw + pad).coerceIn(0f, cw)
            val b = (oy + match.matchedBoxes.maxOf { it.bottom } * dh + pad).coerceIn(0f, ch)
            if (r - l < 20f || b - t < 20f) return@forEach

            val color = (if (match.level == MatchLevel.Strong) StrongMatchGreen else PossibleMatchAmber)
            val bright = if (match.level == MatchLevel.Strong) Color(0xFF8BE04E) else Color(0xFFFFC857)
            val radius = CornerRadius(14.dp.toPx())

            // soft fill + thin full frame
            drawRoundRect(bright.copy(alpha = 0.16f * alpha), Offset(l, t), Size(r - l, b - t), radius)
            drawRoundRect(bright.copy(alpha = 0.55f * alpha), Offset(l, t), Size(r - l, b - t), radius, style = Stroke(1.5.dp.toPx()))

            // bold corner brackets
            val arm = minOf(28.dp.toPx(), (r - l) / 3f, (b - t) / 3f)
            val sw = 5.dp.toPx()
            val c = bright.copy(alpha = alpha)
            fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
                drawLine(c, Offset(x1, y1), Offset(x2, y2), strokeWidth = sw, cap = StrokeCap.Round)
            line(l, t + arm, l, t); line(l, t, l + arm, t)
            line(r - arm, t, r, t); line(r, t, r, t + arm)
            line(l, b - arm, l, b); line(l, b, l + arm, b)
            line(r - arm, b, r, b); line(r, b, r, b - arm)

            // label
            val text = "${match.title}  ${match.confidence.toInt()}%"
            val layout = measurer.measure(
                text = text,
                style = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                constraints = Constraints(maxWidth = (cw * 0.8f).toInt().coerceAtLeast(80))
            )
            val padX = 10.dp.toPx()
            val padY = 5.dp.toPx()
            val lw = layout.size.width + padX * 2
            val lh = layout.size.height + padY * 2
            var lx = l.coerceAtMost(cw - lw).coerceAtLeast(0f)
            var ly = t - lh - 6.dp.toPx()
            if (ly < 0f) ly = (b + 6.dp.toPx()).coerceAtMost(ch - lh)
            drawRoundRect(color.copy(alpha = 0.95f * alpha), Offset(lx, ly), Size(lw, lh), CornerRadius(lh / 2))
            drawText(layout, color = Color.White.copy(alpha = alpha), topLeft = Offset(lx + padX, ly + padY))
        }
    }
}

/** Highlight that follows the book's real angle: a rotated outline with corner dots and a label above it. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTiltedMatch(
    match: MatchResult,
    quad: FloatArray,
    ox: Float, oy: Float, dw: Float, dh: Float,
    alpha: Float,
    measurer: androidx.compose.ui.text.TextMeasurer
) {
    val pts = List(4) { Offset(ox + quad[2 * it] * dw, oy + quad[2 * it + 1] * dh) }
    val strong = match.level == MatchLevel.Strong
    val color = if (strong) StrongMatchGreen else PossibleMatchAmber
    val bright = if (strong) Color(0xFF8BE04E) else Color(0xFFFFC857)

    val path = androidx.compose.ui.graphics.Path().apply {
        moveTo(pts[0].x, pts[0].y)
        for (i in 1..3) lineTo(pts[i].x, pts[i].y)
        close()
    }
    drawPath(path, bright.copy(alpha = 0.16f * alpha))
    drawPath(
        path, bright.copy(alpha = 0.9f * alpha),
        style = Stroke(3.dp.toPx(), join = androidx.compose.ui.graphics.StrokeJoin.Round)
    )
    pts.forEach { drawCircle(bright.copy(alpha = alpha), radius = 5.dp.toPx(), center = it) }

    // label sits above the highest corner
    val text = "${match.title}  ${match.confidence.toInt()}%"
    val layout = measurer.measure(
        text = text,
        style = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
        constraints = Constraints(maxWidth = (size.width * 0.8f).toInt().coerceAtLeast(80))
    )
    val padX = 10.dp.toPx()
    val padY = 5.dp.toPx()
    val lw = layout.size.width + padX * 2
    val lh = layout.size.height + padY * 2
    val top = pts.minBy { it.y }
    val bottom = pts.maxBy { it.y }
    val lx = (pts.minOf { it.x }).coerceAtMost(size.width - lw).coerceAtLeast(0f)
    var ly = top.y - lh - 8.dp.toPx()
    if (ly < 0f) ly = (bottom.y + 8.dp.toPx()).coerceAtMost(size.height - lh)
    drawRoundRect(color.copy(alpha = 0.95f * alpha), Offset(lx, ly), Size(lw, lh), CornerRadius(lh / 2))
    drawText(layout, color = Color.White.copy(alpha = alpha), topLeft = Offset(lx + padX, ly + padY))
}

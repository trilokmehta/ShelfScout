package com.shelfscout.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Hand-drawn vector scenes (no image files): they scale crisply and follow the app theme.
private val BookRed = Color(0xFFC0563B)
private val BookAmber = Color(0xFFE0A030)
private val BookTeal = Color(0xFF2F8F83)
private val BookBlue = Color(0xFF4A6FA5)
private val BookGreen = Color(0xFF6FA13A)
private val BookPlum = Color(0xFF8E5A8C)
private val Wood = Color(0xFF8A5A33)
private val Page = Color(0xFFF4EBD6)

/** Maps a design box of [w] x [h] units onto the canvas, keeping the aspect ratio and centring it. */
private fun DrawScope.designBox(w: Float, h: Float, block: DrawScope.(Float) -> Unit) {
    val s = minOf(size.width / w, size.height / h)
    val dx = (size.width - w * s) / 2f
    val dy = (size.height - h * s) / 2f
    translate(dx, dy) { block(s) }
}

private fun DrawScope.book(x: Float, y: Float, w: Float, h: Float, s: Float, color: Color) {
    val tl = Offset(x * s, y * s)
    drawRoundRect(color, tl, Size(w * s, h * s), CornerRadius(2.2f * s))
    // spine bands
    drawRect(Color.White.copy(alpha = 0.55f), Offset(x * s, (y + h * 0.18f) * s), Size(w * s, 1.6f * s))
    drawRect(Color.White.copy(alpha = 0.55f), Offset(x * s, (y + h * 0.28f) * s), Size(w * s, 1.6f * s))
    // soft shade on the right edge
    drawRect(Color.Black.copy(alpha = 0.12f), Offset((x + w * 0.72f) * s, y * s), Size(w * 0.28f * s, h * s))
}

private fun DrawScope.pin(cx: Float, cy: Float, r: Float, color: Color, dot: Color) {
    val p = Path().apply {
        moveTo(cx, cy + r * 2.1f)
        cubicTo(cx - r * 1.9f, cy + r * 0.2f, cx - r, cy - r, cx, cy - r)
        cubicTo(cx + r, cy - r, cx + r * 1.9f, cy + r * 0.2f, cx, cy + r * 2.1f)
        close()
    }
    drawPath(p, color)
    drawCircle(dot, r * 0.42f, Offset(cx, cy + r * 0.15f))
}

private fun DrawScope.sparkle(cx: Float, cy: Float, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(cx, cy - r); quadraticBezierTo(cx, cy, cx + r, cy)
        quadraticBezierTo(cx, cy, cx, cy + r); quadraticBezierTo(cx, cy, cx - r, cy)
        quadraticBezierTo(cx, cy, cx, cy - r); close()
    }
    drawPath(p, color)
}

/** A shelf of books, one leaning, with a location pin above it: the ShelfScout idea in one picture. */
@Composable
fun ShelfIllustration(modifier: Modifier = Modifier, size: Dp = 96.dp) {
    val primary = MaterialTheme.colorScheme.primary
    Canvas(modifier.size(size)) {
        designBox(100f, 100f) { s ->
            drawCircle(primary.copy(alpha = 0.14f), 46f * s, Offset(50f * s, 54f * s))
            // pin
            pin(50f * s, 14f * s, 8.5f * s, primary, Color.White)
            // books
            book(16f, 46f, 11f, 38f, s, BookTeal)
            book(28f, 36f, 12f, 48f, s, BookAmber)
            book(41f, 44f, 10f, 40f, s, BookRed)
            rotate(18f, Offset(62f * s, 84f * s)) { book(53f, 42f, 11f, 42f, s, BookBlue) }
            book(70f, 40f, 12f, 44f, s, BookGreen)
            book(83f, 48f, 9f, 36f, s, BookPlum)
            // shelf board
            drawRoundRect(Wood, Offset(8f * s, 84f * s), Size(84f * s, 6f * s), CornerRadius(2f * s))
            drawRect(Color.Black.copy(alpha = 0.15f), Offset(8f * s, 88f * s), Size(84f * s, 2f * s))
            sparkle(88f * s, 22f * s, 4.5f * s, BookAmber)
            sparkle(14f * s, 30f * s, 3.2f * s, primary.copy(alpha = 0.7f))
        }
    }
}

/** A magnifying glass over an open book: for searching. */
@Composable
fun SearchIllustration(modifier: Modifier = Modifier, size: Dp = 96.dp) {
    val primary = MaterialTheme.colorScheme.primary
    Canvas(modifier.size(size)) {
        designBox(100f, 100f) { s ->
            drawCircle(primary.copy(alpha = 0.14f), 46f * s, Offset(50f * s, 54f * s))
            // open book
            val left = Path().apply {
                moveTo(50f * s, 84f * s); lineTo(50f * s, 58f * s)
                cubicTo(40f * s, 52f * s, 26f * s, 52f * s, 14f * s, 57f * s)
                lineTo(14f * s, 82f * s); cubicTo(26f * s, 77f * s, 40f * s, 77f * s, 50f * s, 84f * s); close()
            }
            val right = Path().apply {
                moveTo(50f * s, 84f * s); lineTo(50f * s, 58f * s)
                cubicTo(60f * s, 52f * s, 74f * s, 52f * s, 86f * s, 57f * s)
                lineTo(86f * s, 82f * s); cubicTo(74f * s, 77f * s, 60f * s, 77f * s, 50f * s, 84f * s); close()
            }
            drawPath(left, Page); drawPath(right, Page.copy(alpha = 0.92f))
            drawPath(right, Color.Black.copy(alpha = 0.06f))
            val line = Color(0xFFB9A98A)
            for (i in 0..2) {
                val y = (62f + i * 5f) * s
                drawLine(line, Offset(20f * s, y), Offset(44f * s, y - 2f * s), 1.3f * s, StrokeCap.Round)
                drawLine(line, Offset(56f * s, y - 2f * s), Offset(80f * s, y), 1.3f * s, StrokeCap.Round)
            }
            // magnifier
            drawLine(Wood, Offset(63f * s, 40f * s), Offset(82f * s, 59f * s), 7f * s, StrokeCap.Round)
            drawCircle(Color.White.copy(alpha = 0.55f), 20f * s, Offset(48f * s, 30f * s))
            drawCircle(primary, 20f * s, Offset(48f * s, 30f * s), style = Stroke(5f * s))
            // glint
            drawArc(Color.White, 200f, 55f, false, Offset(36f * s, 18f * s), Size(24f * s, 24f * s), style = Stroke(2.6f * s, cap = StrokeCap.Round))
            sparkle(84f * s, 22f * s, 4.5f * s, BookAmber)
            sparkle(14f * s, 36f * s, 3.2f * s, primary.copy(alpha = 0.7f))
        }
    }
}

/** A stack of books with a bookmark and a heart: the wishlist. */
@Composable
fun WishlistIllustration(modifier: Modifier = Modifier, size: Dp = 96.dp) {
    val primary = MaterialTheme.colorScheme.primary
    Canvas(modifier.size(size)) {
        designBox(100f, 100f) { s ->
            drawCircle(primary.copy(alpha = 0.14f), 46f * s, Offset(50f * s, 54f * s))
            // stacked books (horizontal)
            fun flat(x: Float, y: Float, w: Float, color: Color) {
                drawRoundRect(color, Offset(x * s, y * s), Size(w * s, 13f * s), CornerRadius(2.5f * s))
                drawRoundRect(Page, Offset((x + 3f) * s, (y + 3.2f) * s), Size((w - 5f) * s, 6.6f * s), CornerRadius(1.5f * s))
                drawRect(Color.Black.copy(alpha = 0.10f), Offset((x + 3f) * s, (y + 8.2f) * s), Size((w - 5f) * s, 1.6f * s))
            }
            flat(18f, 70f, 64f, BookTeal)
            flat(24f, 57f, 54f, BookAmber)
            flat(20f, 44f, 58f, BookRed)
            // bookmark ribbon hanging from the top book
            val ribbon = Path().apply {
                moveTo(68f * s, 44f * s); lineTo(68f * s, 62f * s); lineTo(72.5f * s, 58f * s); lineTo(77f * s, 62f * s); lineTo(77f * s, 44f * s); close()
            }
            drawPath(ribbon, primary)
            // heart
            val hx = 48f * s; val hy = 22f * s; val hr = 11f * s
            val heart = Path().apply {
                moveTo(hx, hy + hr * 1.05f)
                cubicTo(hx - hr * 1.7f, hy - hr * 0.1f, hx - hr * 0.9f, hy - hr * 1.3f, hx, hy - hr * 0.3f)
                cubicTo(hx + hr * 0.9f, hy - hr * 1.3f, hx + hr * 1.7f, hy - hr * 0.1f, hx, hy + hr * 1.05f)
                close()
            }
            drawPath(heart, Color(0xFFE0566B))
            sparkle(80f * s, 24f * s, 4.5f * s, BookAmber)
            sparkle(16f * s, 36f * s, 3.2f * s, primary.copy(alpha = 0.7f))
        }
    }
}

/** A flame rising over a stack of books: what is hot right now. */
@Composable
fun TrendingIllustration(modifier: Modifier = Modifier, size: Dp = 96.dp) {
    val primary = MaterialTheme.colorScheme.primary
    Canvas(modifier.size(size)) {
        designBox(100f, 100f) { s ->
            drawCircle(BookAmber.copy(alpha = 0.16f), 46f * s, Offset(50f * s, 54f * s))
            fun flat(x: Float, y: Float, w: Float, color: Color) {
                drawRoundRect(color, Offset(x * s, y * s), Size(w * s, 13f * s), CornerRadius(2.5f * s))
                drawRoundRect(Page, Offset((x + 3f) * s, (y + 3.2f) * s), Size((w - 5f) * s, 6.6f * s), CornerRadius(1.5f * s))
            }
            flat(20f, 76f, 60f, BookBlue)
            flat(26f, 63f, 50f, primary)
            // flame
            val outer = Path().apply {
                moveTo(50f * s, 12f * s)
                cubicTo(58f * s, 26f * s, 72f * s, 34f * s, 70f * s, 48f * s)
                cubicTo(69f * s, 58f * s, 60f * s, 63f * s, 50f * s, 63f * s)
                cubicTo(40f * s, 63f * s, 31f * s, 58f * s, 30f * s, 48f * s)
                cubicTo(29f * s, 40f * s, 35f * s, 36f * s, 38f * s, 30f * s)
                cubicTo(42f * s, 34f * s, 44f * s, 36f * s, 46f * s, 36f * s)
                cubicTo(46f * s, 28f * s, 46f * s, 20f * s, 50f * s, 12f * s)
                close()
            }
            drawPath(outer, Color(0xFFF0803C))
            val inner = Path().apply {
                moveTo(50f * s, 34f * s)
                cubicTo(55f * s, 42f * s, 61f * s, 46f * s, 60f * s, 53f * s)
                cubicTo(59f * s, 58f * s, 55f * s, 60f * s, 50f * s, 60f * s)
                cubicTo(45f * s, 60f * s, 41f * s, 58f * s, 40f * s, 53f * s)
                cubicTo(40f * s, 47f * s, 45f * s, 44f * s, 50f * s, 34f * s)
                close()
            }
            drawPath(inner, Color(0xFFFFC857))
            sparkle(80f * s, 24f * s, 4.5f * s, BookAmber)
            sparkle(15f * s, 38f * s, 3.2f * s, primary.copy(alpha = 0.7f))
        }
    }
}

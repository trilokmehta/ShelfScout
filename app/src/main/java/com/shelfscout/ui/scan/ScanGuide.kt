package com.shelfscout.ui.scan

import androidx.compose.foundation.layout.statusBars
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

/** Dimmed surround with a rounded aiming frame, animated corners and a sweeping scan line. */
@Composable
fun ScanGuide(modifier: Modifier = Modifier, active: Boolean = true, bottomInset: androidx.compose.ui.unit.Dp = 160.dp) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val statusTop = androidx.compose.foundation.layout.WindowInsets.Companion.statusBars.getTop(density).toFloat()
    val topPx = statusTop + with(density) { 118.dp.toPx() }   // clear of the mode switch and status bar
    val bottomPx = with(density) { (bottomInset + 44.dp).toPx() } // clear of the sheet / controls and the hint text
    val t = rememberInfiniteTransition(label = "guide")
    val pulse by t.animateFloat(0.55f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "pulse")
    val sweep by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400), RepeatMode.Restart), label = "sweep")
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val l = w * 0.08f
            val r = w * 0.92f
            val top = topPx
            val b = (h - bottomPx).coerceAtLeast(top + 140.dp.toPx())
            val radius = 22.dp.toPx()

            // dim everything outside the frame
            val frame = androidx.compose.ui.graphics.Path().apply {
                addRoundRect(androidx.compose.ui.geometry.RoundRect(l, top, r, b, radius, radius))
            }
            val scrim = androidx.compose.ui.graphics.Path().apply {
                addRect(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
                addPath(frame)
                fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
            }
            drawPath(scrim, Color.Black.copy(alpha = 0.32f))
            drawPath(frame, Color.White.copy(alpha = 0.22f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))

            // rounded corner brackets
            val arm = 34.dp.toPx()
            val sw = 4.5.dp.toPx()
            val c = Color.White.copy(alpha = pulse)
            fun corner(cx: Float, cy: Float, dx: Float, dy: Float) {
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(cx, cy + dy * arm)
                    lineTo(cx, cy + dy * radius)
                    quadraticBezierTo(cx, cy, cx + dx * radius, cy)
                    lineTo(cx + dx * arm, cy)
                }
                drawPath(p, c, style = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            corner(l, top, 1f, 1f); corner(r, top, -1f, 1f); corner(l, b, 1f, -1f); corner(r, b, -1f, -1f)

            // scan line with a soft glow
            if (active) {
                val y = top + 6.dp.toPx() + (b - top - 12.dp.toPx()) * sweep
                val green = Color(0xFF8BE04E)
                drawRect(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color.Transparent, green.copy(alpha = 0.22f), Color.Transparent),
                        startY = y - 26.dp.toPx(), endY = y + 26.dp.toPx()
                    ),
                    Offset(l + 6.dp.toPx(), y - 26.dp.toPx()), androidx.compose.ui.geometry.Size(r - l - 12.dp.toPx(), 52.dp.toPx())
                )
                drawLine(green.copy(alpha = 0.9f), Offset(l + 18.dp.toPx(), y), Offset(r - 18.dp.toPx(), y), 2.dp.toPx(), StrokeCap.Round)
            }
        }
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            val hintTop = with(density) { (constraints.maxHeight.toFloat() - bottomPx).coerceAtLeast(topPx + 140.dp.toPx()).toDp() } + 12.dp
            Text(
                "Align the books inside the frame",
                style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.align(androidx.compose.ui.Alignment.TopCenter).padding(top = hintTop)
            )
        }
    }
}

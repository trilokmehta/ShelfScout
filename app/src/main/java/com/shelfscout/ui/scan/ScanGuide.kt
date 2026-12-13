package com.shelfscout.ui.scan

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

/** Pulsing corner brackets that tell the user where to aim. */
@Composable
fun ScanGuide(modifier: Modifier = Modifier, active: Boolean = true) {
    val t = rememberInfiniteTransition(label = "guide")
    val pulse by t.animateFloat(0.35f, 0.9f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "pulse")
    val sweep by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2200), RepeatMode.Restart), label = "sweep")
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val l = w * 0.1f
        val r = w * 0.9f
        val top = h * 0.2f
        val b = h * 0.6f
        val arm = 36.dp.toPx()
        val sw = 4.dp.toPx()
        val c = Color.White.copy(alpha = pulse)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(c, Offset(x1, y1), Offset(x2, y2), sw, StrokeCap.Round)
        line(l, top + arm, l, top); line(l, top, l + arm, top)
        line(r - arm, top, r, top); line(r, top, r, top + arm)
        line(l, b - arm, l, b); line(l, b, l + arm, b)
        line(r - arm, b, r, b); line(r, b, r, b - arm)
        if (active) {
            val y = top + (b - top) * sweep
            drawLine(Color(0xFF8BE04E).copy(alpha = 0.5f), Offset(l + 8.dp.toPx(), y), Offset(r - 8.dp.toPx(), y), 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

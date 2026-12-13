package com.shelfscout.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Plays a short logo animation on launch, then fades away to reveal [content]. */
@Composable
fun SplashIntro(content: @Composable () -> Unit) {
    var show by rememberSaveable { mutableStateOf(true) }
    Box(Modifier.fillMaxSize()) {
        content()
        if (show) {
            val t = remember { Animatable(0f) }   // intro progress 0..1
            val out = remember { Animatable(0f) } // exit progress 0..1
            LaunchedEffect(Unit) {
                t.animateTo(1f, tween(1500, easing = androidx.compose.animation.core.LinearEasing))
                kotlinx.coroutines.delay(250)
                out.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
                show = false
            }
            // eased 0..1 progress of the intro between two points in time
            fun seg(from: Float, to: Float) = FastOutSlowInEasing.transform(((t.value - from) / (to - from)).coerceIn(0f, 1f))
            Box(
                Modifier.fillMaxSize().graphicsLayer { alpha = 1f - out.value; val z = 1f + 0.08f * out.value; scaleX = z; scaleY = z }
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier.size(150.dp).graphicsLayer { val r = seg(0.05f, 0.85f); val z = 0.7f + 0.9f * r; scaleX = z; scaleY = z; alpha = (1f - r) * 0.5f }
                        .clip(CircleShape).background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.4f))
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(Modifier.size(124.dp).graphicsLayer { val l = seg(0f, 0.55f); val z = 0.6f + 0.4f * l; scaleX = z; scaleY = z; alpha = l }.clip(androidx.compose.foundation.shape.RoundedCornerShape(32.dp))) {
                        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.shelfscout.R.drawable.ic_launcher_background), null, Modifier.fillMaxSize())
                        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.shelfscout.R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize())
                    }
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
                    Text(
                        "ShelfScout", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(top = 20.dp).graphicsLayer { val x = seg(0.35f, 0.75f); alpha = x; translationY = (1f - x) * 28f }
                    )
                    Text("Powered by Erpli", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f), modifier = Modifier.padding(top = 14.dp).graphicsLayer { alpha = seg(0.5f, 0.9f) })
                    Text("Version $version", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f), modifier = Modifier.padding(top = 6.dp).graphicsLayer { alpha = seg(0.6f, 1f) })
                }
            }
        }
    }
}

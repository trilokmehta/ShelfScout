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
        AnimatedVisibility(visible = show, exit = fadeOut(tween(450))) {
            val logo = remember { Animatable(0f) }
            val ring = remember { Animatable(0.6f) }
            val text = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                coroutineScope {
                    launch { logo.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
                    launch { ring.animateTo(1.5f, tween(1100, easing = FastOutSlowInEasing)) }
                    launch { kotlinx.coroutines.delay(450); text.animateTo(1f, tween(500)) }
                }
                kotlinx.coroutines.delay(500)
                show = false
            }
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(150.dp).scale(ring.value).alpha((1.5f - ring.value).coerceIn(0f, 0.6f))
                        .clip(CircleShape).background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.35f))
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(Modifier.size(124.dp).scale(logo.value).alpha(logo.value.coerceIn(0f, 1f)).clip(androidx.compose.foundation.shape.RoundedCornerShape(32.dp))) {
                        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.shelfscout.R.drawable.ic_launcher_background), null, Modifier.fillMaxSize())
                        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.shelfscout.R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize())
                    }
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
                    Text(
                        "ShelfScout", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(top = 20.dp).alpha(text.value).graphicsLayer { translationY = (1f - text.value) * 24f }
                    )
                    Text("Powered by Erpli", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f), modifier = Modifier.padding(top = 14.dp).alpha(text.value))
                    Text("Version $version", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f), modifier = Modifier.padding(top = 6.dp).alpha(text.value))
                }
            }
        }
    }
}

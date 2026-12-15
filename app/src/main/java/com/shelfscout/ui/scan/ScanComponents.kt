package com.shelfscout.ui.scan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.animation.core.animateFloat
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shelfscout.recognition.model.MatchLevel
import com.shelfscout.recognition.model.MatchResult
import com.shelfscout.theme.PossibleMatchAmber
import com.shelfscout.theme.StrongMatchGreen
import com.shelfscout.ui.common.BookCover

private val Glass = Color(0xAA101410)

/** Frosted pill that floats over the camera: Live / Photo switch. */
@Composable
fun ScanModeSwitch(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier, shape = RoundedCornerShape(50), color = Glass,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Row(Modifier.padding(4.dp)) {
            listOf("Live", "Photo").forEachIndexed { i, label ->
                val on = i == selected
                Box(
                    Modifier.clip(RoundedCornerShape(50))
                        .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable { onSelect(i) }
                        .padding(horizontal = 22.dp, vertical = 8.dp)
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (on) MaterialTheme.colorScheme.onPrimary else Color.White
                    )
                }
            }
        }
    }
}

/** Small translucent chip drawn over the camera. */
@Composable
fun CameraChip(text: String, modifier: Modifier = Modifier, dotColor: Color? = null) {
    Surface(modifier = modifier, shape = RoundedCornerShape(50), color = Glass, border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            if (dotColor != null) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
    }
}

@Composable
fun GlassIconButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, active: Boolean = false) {
    Box(
        modifier.size(44.dp).clip(CircleShape)
            .background(if (active) MaterialTheme.colorScheme.primary else Glass)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = if (active) MaterialTheme.colorScheme.onPrimary else Color.White)
    }
}

private fun methodLabel(method: String): String = method.split("+").joinToString(" · ") {
    when (it) {
        "barcode" -> "Barcode"
        "cover" -> "Cover"
        "ocr" -> "Title"
        else -> it.replaceFirstChar { c -> c.uppercase() }
    }
}

@Composable
fun MatchCard(match: MatchResult, coverPath: String?, modifier: Modifier = Modifier, owned: Boolean = false) {
    val openDetails = com.shelfscout.ui.common.LocalOpenBookDetails.current
    val strong = match.level == MatchLevel.Strong
    val color = if (strong) StrongMatchGreen else PossibleMatchAmber
    Surface(
        onClick = { openDetails(match.bookId) },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f))
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            BookCover(coverPath, modifier = Modifier.size(width = 44.dp, height = 64.dp))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(match.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                Text(
                    match.authors.joinToString(", ").ifBlank { "Unknown author" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    "Matched by ${methodLabel(match.method)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
                if (owned) {
                    Text(
                        "On your shelf",
                        style = MaterialTheme.typography.labelSmall,
                        color = StrongMatchGreen,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${match.confidence.toInt()}%", style = MaterialTheme.typography.titleLarge, color = color)
                Text(if (strong) "Match" else "Possible", style = MaterialTheme.typography.labelSmall, color = color)
            }
        }
    }
}

/** Rounded bottom sheet that sits over the camera and lists what was spotted. */
@Composable
fun ResultSheet(
    matches: List<MatchResult>,
    coverFor: (Long) -> String?,
    idleHint: String,
    modifier: Modifier = Modifier,
    heading: String = "${matches.size} wishlist book${if (matches.size == 1) "" else "s"} spotted",
    onClear: (() -> Unit)? = null,
    ownedIds: Set<Long> = emptySet(),
    footer: @Composable () -> Unit = {}
) {
    var collapsed by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 12.dp
    ) {
        Column(Modifier.padding(horizontal = 16.dp).padding(top = 10.dp, bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // tap the handle to minimise / expand the list
            Box(
                Modifier.clip(RoundedCornerShape(50)).clickable { collapsed = !collapsed }.padding(vertical = 6.dp, horizontal = 40.dp)
            ) {
                Box(Modifier.width(40.dp).height(4.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.outline))
            }
            Spacer(Modifier.height(6.dp))
            if (collapsed) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (matches.isEmpty()) "Scan results" else heading,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    androidx.compose.material3.TextButton(onClick = { collapsed = false }) { Text("Show") }
                }
            } else if (matches.isEmpty()) {
                Text(idleHint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HintChip(Icons.Filled.Book, "Covers")
                    HintChip(Icons.Filled.TextFields, "Titles")
                    HintChip(Icons.Filled.QrCodeScanner, "Barcodes")
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(heading, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (onClear != null) {
                        androidx.compose.material3.TextButton(onClick = onClear) { Text("Clear list") }
                    }
                    androidx.compose.material3.TextButton(onClick = { collapsed = true }) { Text("Hide") }
                }
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) { matches.forEach { MatchCard(it, coverFor(it.bookId), owned = it.bookId in ownedIds) } }
            }
            if (!collapsed) footer()
        }
    }
}

@Composable
private fun HintChip(icon: ImageVector, label: String) {
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
fun GalleryIcon() = Icon(Icons.Filled.Image, contentDescription = null)

/** Pinch to zoom the camera so books far away can be brought closer before scanning. */
fun Modifier.pinchToZoom(camera: () -> androidx.camera.core.Camera?): Modifier =
    this.pointerInput(Unit) {
        detectTransformGestures { _, _, zoom, _ ->
            val cam = camera() ?: return@detectTransformGestures
            if (zoom != 1f) {
                val state = cam.cameraInfo.zoomState.value ?: return@detectTransformGestures
                val target = (state.zoomRatio * zoom).coerceIn(state.minZoomRatio, state.maxZoomRatio)
                cam.cameraControl.setZoomRatio(target)
            }
        }
    }

/** Zoom level of the camera, kept up to date as the user pinches. */
@Composable
fun rememberZoomRatio(camera: androidx.camera.core.Camera?): Float {
    var zoom by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(camera, owner) {
        val live = camera?.cameraInfo?.zoomState
        val observer = androidx.lifecycle.Observer<androidx.camera.core.ZoomState> { zoom = it.zoomRatio }
        live?.observe(owner, observer)
        onDispose { live?.removeObserver(observer) }
    }
    return zoom
}

/**
 * One tidy row under the mode switch: a status pill on the left (its dot pulses while [busy]),
 * then the zoom level (tap to reset) and an optional torch button on the right.
 */
@Composable
fun ScanTopBar(
    status: String,
    dotColor: Color,
    camera: androidx.camera.core.Camera?,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    torchOn: Boolean? = null,
    onTorch: () -> Unit = {}
) {
    val zoom = rememberZoomRatio(camera)
    val pulse by androidx.compose.animation.core.rememberInfiniteTransition(label = "dot").animateFloat(
        0.35f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(650), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "dotAlpha"
    )
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        CameraChip(text = status, dotColor = dotColor.copy(alpha = if (busy) pulse else 1f), modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.weight(1f))
        if (zoom > 1.05f) {
            Surface(
                shape = RoundedCornerShape(50), color = Glass,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable { camera?.cameraControl?.setZoomRatio(1f) }
            ) {
                Text("%.1fx".format(zoom), style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            }
            Spacer(Modifier.width(8.dp))
        }
        if (torchOn != null) {
            GlassIconButton(
                icon = if (torchOn) androidx.compose.material.icons.Icons.Filled.FlashOn else androidx.compose.material.icons.Icons.Filled.FlashOff,
                description = "Torch", onClick = onTorch, active = torchOn
            )
        }
    }
}

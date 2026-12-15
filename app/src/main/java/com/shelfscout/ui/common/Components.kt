package com.shelfscout.ui.common

import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Bookmark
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import androidx.compose.material3.CircularProgressIndicator
import com.shelfscout.theme.PossibleMatchAmber
import com.shelfscout.theme.StrongMatchGreen
import java.io.File

/** Opens Settings; null on the Settings screen itself (no gear shown there). */
val LocalOpenSettings = androidx.compose.runtime.compositionLocalOf<(() -> Unit)?> { null }

/** Opens the Wishlist hub (Wishlist | Found); null on the hub itself (no bookmark shown there). */
val LocalOpenWishlist = androidx.compose.runtime.compositionLocalOf<(() -> Unit)?> { null }

/** Round settings button that sits in every screen's header. */
@Composable
fun SettingsGear(modifier: Modifier = Modifier, onDark: Boolean = false) {
    val open = LocalOpenSettings.current ?: return
    HeaderIconButton(Icons.Filled.Settings, "Settings", open, modifier, onDark)
}

/** Round bookmark button beside the settings gear; opens the Wishlist hub. */
@Composable
fun WishlistButton(modifier: Modifier = Modifier, onDark: Boolean = false) {
    val open = LocalOpenWishlist.current ?: return
    HeaderIconButton(Icons.Filled.Bookmark, "Wishlist", open, modifier, onDark)
}

@Composable
private fun HeaderIconButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier, onDark: Boolean) {
    Box(
        modifier.size(44.dp).clip(androidx.compose.foundation.shape.CircleShape)
            .background(if (onDark) Color(0xAA101410) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = if (onDark) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Big page title used at the top of every screen. */
@Composable
fun ScreenHeader(title: String, subtitle: String? = null, illustration: (@Composable () -> Unit)? = null, onBack: (() -> Unit)? = null, titleBold: Boolean = false, actions: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(start = if (onBack != null) 8.dp else 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            androidx.compose.material3.IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = if (titleBold) androidx.compose.ui.text.font.FontWeight.Bold else null,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (titleBold) androidx.compose.ui.text.font.FontWeight.SemiBold else null,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        illustration?.invoke()
        actions()
        Spacer(Modifier.width(8.dp))
        if (LocalOpenWishlist.current != null) {
            WishlistButton()
            Spacer(Modifier.width(8.dp))
        }
        SettingsGear()
    }
}

/** Book cover from a local file or URL, with a tidy placeholder. */
@Composable
fun BookCover(localPath: String?, url: String? = null, modifier: Modifier = Modifier.size(width = 56.dp, height = 82.dp)) {
    val model: Any? = when {
        localPath != null && File(localPath).exists() -> File(localPath)
        url != null -> url
        else -> null
    }
    Box(
        modifier = modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Filled.Book, contentDescription = null, tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
        if (model != null) {
            SubcomposeAsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    }
                }
            )
        }
    }
}

@Composable
fun StatusPill(status: String) {
    val (label, color) = when (status) {
        "found" -> "Found" to StrongMatchGreen
        "purchased" -> "Purchased" to MaterialTheme.colorScheme.tertiary
        "looking" -> "Still looking" to PossibleMatchAmber
        else -> "Wishlist" to MaterialTheme.colorScheme.primary
    }
    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.15f)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, message: String, modifier: Modifier = Modifier, illustration: (@Composable () -> Unit)? = null) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (illustration != null) {
            illustration()
        } else {
            Box(
                Modifier.size(72.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun StatTile(label: String, value: Int, icon: ImageVector, tint: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp
    ) {
        Column(Modifier.padding(14.dp)) {
            Box(
                Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.height(10.dp))
            Text(value.toString(), style = MaterialTheme.typography.headlineMedium)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = modifier.padding(horizontal = 20.dp, vertical = 12.dp)
    )
}

@Composable
fun cardModifier(pad: Dp = 0.dp): Modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = pad)

class HeaderMenuItem(val icon: ImageVector, val title: String, val subtitle: String, val onClick: () -> Unit)

/** Round "more" button that opens a rounded card menu; each row has a tinted icon badge, a title and a hint. */
@Composable
fun HeaderMenu(items: List<HeaderMenuItem>, modifier: Modifier = Modifier) {
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Box(modifier) {
        Box(
            Modifier.size(44.dp).clip(androidx.compose.foundation.shape.CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                .clickable { open = true },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.MoreVert, contentDescription = "More options", tint = MaterialTheme.colorScheme.onSurface)
        }
        // the menu's corner radius comes from the theme's extraSmall shape, so override it just for this popup
        MaterialTheme(shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(20.dp))) {
            androidx.compose.material3.DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                offset = androidx.compose.ui.unit.DpOffset((-4).dp, 6.dp),
                modifier = Modifier.width(240.dp).background(MaterialTheme.colorScheme.surface)
            ) {
                items.forEachIndexed { i, item ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = {
                            Column {
                                Text(item.title, style = MaterialTheme.typography.titleSmall)
                                Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                        leadingIcon = {
                            Box(
                                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) { Icon(item.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp)) }
                        },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        onClick = { open = false; item.onClick() }
                    )
                    if (i < items.lastIndex) {
                        androidx.compose.material3.HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    }
                }
            }
        }
    }
}

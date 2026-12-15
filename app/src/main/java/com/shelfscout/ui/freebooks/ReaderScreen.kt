package com.shelfscout.ui.freebooks

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shelfscout.domain.freebooks.FreeBook
import com.shelfscout.domain.freebooks.GutenbergText
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.launch

private enum class ReaderTheme(val label: String, val background: Color, val text: Color) {
    Light("Light", Color(0xFFFFFFFF), Color(0xFF1A1A1A)),
    Sepia("Sepia", Color(0xFFF4ECD8), Color(0xFF3B2F1E)),
    Dark("Dark", Color(0xFF1C1C1E), Color(0xFFE6E6E6))
}

/** In-app plain text reader for free public domain books. */
@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel = viewModel<ReaderViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var fontSize by rememberSaveable { mutableStateOf(17f) }
    var lineSpacing by rememberSaveable { mutableStateOf(1.5f) }
    var themeName by rememberSaveable { mutableStateOf(ReaderTheme.Sepia.name) }
    val theme = ReaderTheme.valueOf(themeName)
    var showSettings by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize().background(theme.background)) {
        TopBar(
            title = (state as? ReaderState.Ready)?.book?.title ?: (state as? ReaderState.External)?.book?.title ?: "Reader",
            onBack = onBack,
            onSettings = { showSettings = !showSettings },
            isDark = theme == ReaderTheme.Dark,
            onDarkToggle = { dark -> themeName = (if (dark) ReaderTheme.Dark else ReaderTheme.Light).name },
            textColor = theme.text,
            backgroundColor = theme.background
        )
        if (showSettings) {
            ReaderSettings(
                fontSize = fontSize,
                onFontSize = { fontSize = it },
                lineSpacing = lineSpacing,
                onLineSpacing = { lineSpacing = it },
                theme = theme,
                onTheme = { themeName = it.name }
            )
        }
        when (val current = state) {
            is ReaderState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is ReaderState.Failed -> Column(Modifier.padding(20.dp)) {
                Text(current.message, color = theme.text)
                TextButton(onClick = viewModel::load) { Text("Try again") }
            }
            is ReaderState.External -> ExternalBook(current.book, theme.text, onBack)
            is ReaderState.Ready -> ReaderBody(
                ready = current,
                fontSize = fontSize,
                lineSpacing = lineSpacing,
                theme = theme,
                keptOffline = viewModel.keptOffline.collectAsStateWithLifecycle().value,
                offlineBusy = viewModel.offlineBusy.collectAsStateWithLifecycle().value,
                onKeep = viewModel::setKeptOffline,
                onPosition = viewModel::onPositionChanged
            )
        }
    }
}

@Composable
private fun TopBar(
    title: String,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    isDark: Boolean,
    onDarkToggle: (Boolean) -> Unit,
    textColor: Color,
    backgroundColor: Color
) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = textColor) }
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Switch(
            checked = isDark,
            onCheckedChange = onDarkToggle,
            modifier = Modifier.padding(horizontal = 6.dp),
            colors = SwitchDefaults.colors(
                checkedThumbColor = textColor,
                uncheckedThumbColor = textColor,
                checkedTrackColor = textColor.copy(alpha = 0.3f),
                uncheckedTrackColor = textColor.copy(alpha = 0.12f),
                checkedBorderColor = textColor,
                uncheckedBorderColor = textColor.copy(alpha = 0.6f)
            ),
            thumbContent = {
                Icon(
                    if (isDark) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                    contentDescription = null,
                    tint = backgroundColor,
                    modifier = Modifier.size(14.dp)
                )
            }
        )
        IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = "Reading settings", tint = textColor) }
    }
}

@Composable
private fun ReaderSettings(
    fontSize: Float,
    onFontSize: (Float) -> Unit,
    lineSpacing: Float,
    onLineSpacing: (Float) -> Unit,
    theme: ReaderTheme,
    onTheme: (ReaderTheme) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Text size ${fontSize.toInt()}", color = theme.text, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { onFontSize((fontSize - 1f).coerceAtLeast(13f)) }) { Text("A-") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { onFontSize((fontSize + 1f).coerceAtMost(26f)) }) { Text("A+") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Line spacing ${"%.1f".format(lineSpacing)}", color = theme.text, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { onLineSpacing((lineSpacing - 0.1f).coerceAtLeast(1.2f)) }) { Text("-") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { onLineSpacing((lineSpacing + 0.1f).coerceAtMost(2.2f)) }) { Text("+") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
            ReaderTheme.values().forEach { option ->
                FilterChip(selected = option == theme, onClick = { onTheme(option) }, label = { Text(option.label) })
            }
        }
    }
}

@Composable
private fun ReaderBody(
    ready: ReaderState.Ready,
    fontSize: Float,
    lineSpacing: Float,
    theme: ReaderTheme,
    keptOffline: Boolean,
    offlineBusy: Boolean,
    onKeep: (Boolean) -> Unit,
    onPosition: (Int) -> Unit
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = ready.startParagraph)
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    var chaptersOpen by remember { mutableStateOf(false) }

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { onPosition(it) }
    }

    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (ready.chapters.isNotEmpty()) {
            Box {
                TextButton(onClick = { chaptersOpen = true }) { Text("Chapters", color = theme.text) }
                DropdownMenu(expanded = chaptersOpen, onDismissRequest = { chaptersOpen = false }) {
                    ready.chapters.forEach { chapter ->
                        DropdownMenuItem(
                            text = { Text(chapter.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            onClick = {
                                chaptersOpen = false
                                scope.launch { listState.scrollToItem(chapter.paragraphIndex) }
                            }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Text("Keep offline", color = theme.text, style = MaterialTheme.typography.labelLarge)
        Switch(checked = keptOffline, enabled = !offlineBusy, onCheckedChange = onKeep, modifier = Modifier.padding(start = 8.dp))
    }
    HorizontalDivider(color = theme.text.copy(alpha = 0.15f))

    LazyColumn(
        state = listState,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp + 14.dp * (lineSpacing - 1f))
    ) {
        itemsIndexed(ready.paragraphs) { _, paragraph ->
            Text(
                paragraph,
                color = theme.text,
                fontFamily = FontFamily.Serif,
                fontSize = fontSize.sp,
                lineHeight = (fontSize * lineSpacing).sp
            )
        }
        item {
            Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
                HorizontalDivider(color = theme.text.copy(alpha = 0.15f))
                Text("Source: Project Gutenberg", color = theme.text, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
                ready.book.pageUrl?.let { url ->
                    TextButton(onClick = { uriHandler.openUri(url) }) { Text("Open the book page on gutenberg.org") }
                }
                Text(
                    "Project Gutenberg text is shared under its own licence. Read the licence on the book page before reuse.",
                    color = theme.text.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(PublicDomainNote, color = theme.text.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun ExternalBook(book: FreeBook, textColor: Color, onBack: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "This book is only available as a PDF or EPUB. It opens in another app on your phone.",
            color = textColor
        )
        Text(PublicDomainNote, color = textColor, style = MaterialTheme.typography.bodySmall)
        Button(onClick = {
            val url = book.externalUrl ?: return@Button
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(context, "No app can open this file", Toast.LENGTH_SHORT).show()
            }
        }) { Text("Open file") }
        OutlinedButton(onClick = onBack) { Text("Back") }
    }
}

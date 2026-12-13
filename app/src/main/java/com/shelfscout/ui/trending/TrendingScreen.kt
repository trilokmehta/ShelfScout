package com.shelfscout.ui.trending

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shelfscout.domain.model.BookDomain
import com.shelfscout.ui.common.BookCover
import com.shelfscout.ui.common.ScreenHeader
import com.shelfscout.ui.common.TrendingIllustration
import com.shelfscout.ui.discover.BookDetailsSheet
import kotlinx.coroutines.launch

@Composable
fun TrendingScreen(modifier: Modifier = Modifier) {
    val viewModel = viewModel<TrendingViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val surprise by viewModel.isSurprise.collectAsStateWithLifecycle()
    val picking by viewModel.picking.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var added by remember { mutableStateOf(setOf<String>()) }
    val wishlist by viewModel.wishlist.collectAsStateWithLifecycle()
    fun isSaved(b: BookDomain): Boolean = (b.providerId ?: b.title) in added || wishlist.any { w ->
        (!b.isbn13.isNullOrBlank() && w.isbn13 == b.isbn13) || w.title.trim().equals(b.title.trim(), ignoreCase = true)
    }

    fun add(book: BookDomain) {
        added = added + (book.providerId ?: book.title)
        scope.launch { viewModel.addToWishlist(book) }
    }

    selected?.let { sel ->
        BookDetailsSheet(
            state = sel,
            added = isSaved(sel.book),
            onAdd = { add(sel.book) },
            onDismiss = viewModel::close,
            headline = if (surprise) "\u2728 Your random pick" else null,
            extraAction = if (surprise) {
                {
                    OutlinedButton(onClick = viewModel::surpriseMe, enabled = !picking, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Refresh, contentDescription = null); Text("  Show me another")
                    }
                }
            } else null
        )
    }

    val shelves by viewModel.shelves.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize()) {
        ScreenHeader("Trending", "What readers are opening right now", illustration = { TrendingIllustration(size = 60.dp) })
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item { SurpriseCard(picking, viewModel::surpriseMe) }
            item { SectionTitle("Trending now", "Most opened by readers") }
            item {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TrendingPeriod.values().forEach { p ->
                        FilterChip(selected = state.period == p, onClick = { viewModel.load(p) }, label = { Text(p.label) }, shape = RoundedCornerShape(50))
                    }
                }
            }
            when {
                state.loading && state.books.isEmpty() -> item {
                    Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(30.dp), strokeWidth = 3.dp)
                    }
                }
                state.error -> item {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Couldn't load trending books", style = MaterialTheme.typography.titleMedium)
                        Text("Check your internet connection and try again.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                        TextButton(onClick = { viewModel.load() }) { Text("Try again") }
                    }
                }
                else -> {
                    state.books.firstOrNull()?.let { top ->
                        item(key = "hero") {
                            HeroCard(top, label = "#1 TRENDING", isAdded = isSaved(top), onOpen = { viewModel.open(top) }, onAdd = { add(top) })
                        }
                    }
                    item(key = "trend_row") {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(state.books.drop(1), key = { _, b -> "t_" + (b.providerId ?: b.title) }) { i, book ->
                                ShelfCard(book, rank = i + 2, isAdded = isSaved(book), onOpen = { viewModel.open(book) }, onAdd = { add(book) })
                            }
                        }
                    }
                }
            }

            listOf("Genre" to "Browse by genre", "Mood" to "Browse by mood").forEach { (group, heading) ->
                item(key = "h_$group") {
                    SectionTitle(heading, if (group == "Genre") "Top-rated books in every genre" else "Find a book to match how you feel", topPad = 22.dp)
                }
                Taste.values().filter { it.group == group }.forEach { taste ->
                    item(key = "shelf_${taste.name}") {
                        LaunchedEffect(taste) { viewModel.loadShelf(taste) }
                        val books = shelves[taste]
                        Column(Modifier.padding(top = 10.dp)) {
                            Text(taste.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, bottom = 8.dp))
                            when {
                                books == null -> Box(Modifier.fillMaxWidth().height(190.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.5.dp)
                                }
                                books.isEmpty() -> TextButton(onClick = { viewModel.retryShelf(taste) }, modifier = Modifier.padding(start = 12.dp)) { Text("Couldn't load \u2014 tap to retry") }
                                else -> LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(books, key = { "s_${taste.name}_" + (it.providerId ?: it.title) }) { book ->
                                        ShelfCard(book, rank = null, isAdded = isSaved(book), onOpen = { viewModel.open(book) }, onAdd = { add(book) })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String, topPad: androidx.compose.ui.unit.Dp = 12.dp) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = topPad, bottom = 4.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Store-style product card: cover, title, author and a quick add button. */
@Composable
private fun ShelfCard(book: BookDomain, rank: Int?, isAdded: Boolean, onOpen: () -> Unit, onAdd: () -> Unit) {
    Column(Modifier.width(124.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onOpen)) {
        Box {
            BookCover(localPath = null, url = book.coverUrl, modifier = Modifier.size(width = 124.dp, height = 184.dp).clip(RoundedCornerShape(12.dp)))
            if (rank != null) {
                Box(
                    Modifier.padding(6.dp).size(26.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).align(Alignment.TopStart),
                    contentAlignment = Alignment.Center
                ) { Text("$rank", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary) }
            }
            Box(
                Modifier.padding(6.dp).size(30.dp).clip(CircleShape)
                    .background(if (isAdded) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.6f))
                    .clickable(enabled = !isAdded, onClick = onAdd).align(Alignment.BottomEnd),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isAdded) Icons.Filled.CheckCircle else Icons.Filled.AddCircle,
                    contentDescription = if (isAdded) "On your wishlist" else "Add to wishlist",
                    tint = if (isAdded) MaterialTheme.colorScheme.onPrimary else Color.White, modifier = Modifier.size(20.dp)
                )
            }
        }
        Text(book.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp, start = 2.dp))
        Text(book.authors.firstOrNull() ?: "Unknown author", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(start = 2.dp))
    }
}

@Composable
private fun SurpriseCard(picking: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick, enabled = !picking,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(22.dp), color = Color.Transparent
    ) {
        Row(
            Modifier.background(Brush.horizontalGradient(listOf(primary, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.95f))))
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                if (picking) CircularProgressIndicator(Modifier.size(24.dp), color = Color.White, strokeWidth = 2.5.dp)
                else Icon(Icons.Filled.Casino, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text("Surprise me", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                Text("Get a random book suggestion", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
            }
            Icon(Icons.Filled.ArrowForward, contentDescription = null, tint = Color.White)
        }
    }
}

@Composable
private fun HeroCard(book: BookDomain, label: String, isAdded: Boolean, onOpen: () -> Unit, onAdd: () -> Unit) {
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer, shadowElevation = 2.dp
    ) {
        Row(Modifier.padding(16.dp)) {
            BookCover(localPath = null, url = book.coverUrl, modifier = Modifier.size(width = 112.dp, height = 168.dp).clip(RoundedCornerShape(12.dp)))
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary).padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
                    Text(" $label", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                }
                Text(book.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 3, modifier = Modifier.padding(top = 10.dp))
                Text(
                    book.authors.joinToString(", ").ifBlank { "Unknown author" },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f), maxLines = 2
                )
                book.publicationYear?.let { Text("First published $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f), modifier = Modifier.padding(top = 2.dp)) }
                Spacer(Modifier.weight(1f))
                if (isAdded) {
                    OutlinedButton(onClick = {}, enabled = false) { Icon(Icons.Filled.CheckCircle, contentDescription = null); Text("  Added") }
                } else {
                    Button(onClick = onAdd) { Text("Add to wishlist") }
                }
            }
        }
    }
}

@Composable
private fun TrendingRow(rank: Int, book: BookDomain, isAdded: Boolean, onOpen: () -> Unit, onAdd: () -> Unit) {
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
        shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(if (rank <= 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    rank.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    color = if (rank <= 3) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(10.dp))
            BookCover(localPath = null, url = book.coverUrl, modifier = Modifier.size(width = 64.dp, height = 94.dp).clip(RoundedCornerShape(8.dp)))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(book.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(book.authors.firstOrNull() ?: "Unknown author", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                book.publicationYear?.let { Text("$it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            IconButton(onClick = onAdd, enabled = !isAdded) {
                Icon(
                    if (isAdded) Icons.Filled.CheckCircle else Icons.Filled.AddCircle,
                    contentDescription = if (isAdded) "On your wishlist" else "Add to wishlist",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

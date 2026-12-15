package com.shelfscout.ui.trending

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.ArrowBack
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shelfscout.domain.model.BookDomain
import com.shelfscout.domain.trending.AuthorRank
import com.shelfscout.ui.common.BookCover
import com.shelfscout.ui.common.ScreenHeader
import com.shelfscout.ui.common.TrendingIllustration
import com.shelfscout.ui.discover.BookDetailsSheet
import com.shelfscout.domain.shelf.holds
import com.shelfscout.ui.freebooks.FreeBadge
import coil.compose.SubcomposeAsyncImage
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
    val shelfItems by viewModel.shelf.collectAsStateWithLifecycle()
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
            onShelf = shelfItems.holds(sel.book),
            onAddToShelf = { scope.launch { viewModel.addToShelf(sel.book) } },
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
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    val authorsState by viewModel.authors.collectAsStateWithLifecycle()
    val authorPage by viewModel.authorPage.collectAsStateWithLifecycle()
    BackHandler(enabled = tab == TrendingTab.Authors && authorPage != null, onBack = viewModel::closeAuthor)
    Column(modifier.fillMaxSize()) {
        ScreenHeader("Trending", "What readers are opening right now")
        TabToggle(tab, viewModel::selectTab)
        if (tab == TrendingTab.Authors) {
            val page = authorPage
            if (page != null) {
                AuthorPageContent(
                    page = page,
                    isSaved = ::isSaved,
                    onAdd = ::add,
                    onOpenBook = { viewModel.open(it) },
                    onBack = viewModel::closeAuthor,
                    onRetry = viewModel::retryAuthorPage
                )
            } else {
                AuthorsContent(
                    state = authorsState,
                    onView = viewModel::setAuthorView,
                    onPeriod = viewModel::setAuthorPeriod,
                    onTaste = viewModel::selectAuthorTaste,
                    onRetry = viewModel::retryAuthors,
                    onOpen = viewModel::openAuthor
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                item { SurpriseCard(picking, viewModel::surpriseMe) }
                suggestions.taste?.takeIf { suggestions.loading || suggestions.books.isNotEmpty() }?.let { t ->
                    item(key = "suggest") {
                        Column {
                            SectionTitle("Suggested for you", "Based on the ${t.label} books you open")
                            if (suggestions.loading) {
                                Box(Modifier.fillMaxWidth().height(190.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.5.dp)
                                }
                            } else {
                                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(suggestions.books, key = { "sug_" + (it.providerId ?: it.title) }) { book ->
                                        ShelfCard(book, rank = null, isAdded = isSaved(book), onOpen = { viewModel.openFromTaste(t, book) }, onAdd = { add(book) })
                                    }
                                }
                            }
                        }
                    }
                }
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
                                            ShelfCard(book, rank = null, isAdded = isSaved(book), onOpen = { viewModel.openFromTaste(taste, book) }, onAdd = { add(book) })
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
            if (book.freeToRead) {
                Box(Modifier.padding(6.dp).align(Alignment.TopEnd)) { FreeBadge() }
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
                if (book.freeToRead) FreeBadge(Modifier.padding(top = 6.dp))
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
                if (book.freeToRead) FreeBadge(Modifier.padding(top = 4.dp))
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

/** Books | Authors toggle at the top of the Trending tab. */
@Composable
private fun TabToggle(tab: TrendingTab, onSelect: (TrendingTab) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TrendingTab.values().forEach { t ->
            FilterChip(selected = tab == t, onClick = { onSelect(t) }, label = { Text(t.name) }, shape = RoundedCornerShape(50))
        }
    }
}

/** Authors view: Trending now / Best rated, the period chips, genre and mood chips, then the ranked author cards. */
@Composable
private fun AuthorsContent(
    state: TrendingViewModel.AuthorsState,
    onView: (AuthorView) -> Unit,
    onPeriod: (TrendingPeriod) -> Unit,
    onTaste: (Taste?) -> Unit,
    onRetry: () -> Unit,
    onOpen: (AuthorRank) -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AuthorView.values().forEach { v ->
                    FilterChip(selected = state.view == v, onClick = { onView(v) }, label = { Text(v.label) }, shape = RoundedCornerShape(50))
                }
            }
        }
        if (state.view == AuthorView.Trending) {
            item {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TrendingPeriod.values().forEach { p ->
                        FilterChip(selected = state.period == p, onClick = { onPeriod(p) }, label = { Text(p.label) }, shape = RoundedCornerShape(50))
                    }
                }
            }
        }
        item {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Taste.values().forEach { t ->
                    FilterChip(selected = state.taste == t, onClick = { onTaste(t) }, label = { Text(t.label) }, shape = RoundedCornerShape(50))
                }
            }
        }
        item {
            if (state.view == AuthorView.Trending) {
                SectionTitle("Trending authors", "Authors with the most books trending for this period")
            } else {
                SectionTitle("Best rated authors", "Ranked by reader ratings, from books with at least 50 ratings")
            }
        }
        when {
            state.loading -> item {
                Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(30.dp), strokeWidth = 3.dp)
                }
            }
            state.error -> item {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Couldn't load authors", style = MaterialTheme.typography.titleMedium)
                    Text("Check your internet connection and try again.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                    TextButton(onClick = onRetry) { Text("Try again") }
                }
            }
            state.authors.isEmpty() -> item {
                Text(
                    "No authors found for this choice yet.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(24.dp)
                )
            }
            else -> itemsIndexed(state.authors, key = { _, a -> "author_" + a.key }) { i, author ->
                AuthorRow(rank = i + 1, author = author, view = state.view, onOpen = { onOpen(author) })
            }
        }
    }
}

@Composable
private fun AuthorRow(rank: Int, author: AuthorRank, view: AuthorView, onOpen: () -> Unit) {
    val books = if (author.bookCount == 1) "1 book" else "${author.bookCount} books"
    val detail = if (view == AuthorView.Trending) {
        "$books trending"
    } else {
        val score = author.score?.let { "\u2605 " + "%.1f".format(it) + " \u00b7 " }.orEmpty()
        "$score$books rated well"
    }
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
        shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("$rank", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(26.dp))
            AuthorAvatar(authorKey = author.key, name = author.name, size = 56.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(author.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
    }
}

/** Round author photo from Open Library; the initials sit behind it, so they also show while loading or when there is no photo. */
@Composable
private fun AuthorAvatar(authorKey: String, name: String, size: Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            initials(name),
            style = if (size >= 80.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        SubcomposeAsyncImage(
            model = "https://covers.openlibrary.org/a/olid/$authorKey-M.jpg",
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            loading = {},
            error = {}
        )
    }
}

private fun initials(name: String): String =
    name.split(" ").filter { it.isNotBlank() }.take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifEmpty { "?" }

/** An author's page: photo, name, bio, then their popular books using the same rows as the Books view. */
@Composable
private fun AuthorPageContent(
    page: TrendingViewModel.AuthorPageState,
    isSaved: (BookDomain) -> Boolean,
    onAdd: (BookDomain) -> Unit,
    onOpenBook: (BookDomain) -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back to authors") }
                Text("Authors", style = MaterialTheme.typography.titleMedium)
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                AuthorAvatar(authorKey = page.key, name = page.name, size = 112.dp)
                Text(
                    page.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 12.dp)
                )
                page.bio?.let {
                    Text(
                        it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 6,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }
        }
        item { SectionTitle("Popular books", "From Open Library") }
        when {
            page.loading -> item {
                Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(30.dp), strokeWidth = 3.dp)
                }
            }
            page.error -> item {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Couldn't load books", style = MaterialTheme.typography.titleMedium)
                    Text("Check your internet connection and try again.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                    TextButton(onClick = onRetry) { Text("Try again") }
                }
            }
            page.books.isEmpty() -> item {
                Text(
                    "No books listed for this author yet.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(24.dp)
                )
            }
            else -> itemsIndexed(page.books, key = { _, b -> "ab_" + (b.providerId ?: b.title) }) { i, book ->
                TrendingRow(rank = i + 1, book = book, isAdded = isSaved(book), onOpen = { onOpenBook(book) }, onAdd = { onAdd(book) })
            }
        }
    }
}

package com.shelfscout.ui.discover

import com.shelfscout.domain.shelf.holds
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shelfscout.domain.model.BookDomain
import com.shelfscout.domain.search.Suggestion
import com.shelfscout.domain.search.SuggestionMerger
import com.shelfscout.domain.search.SuggestionSource
import com.shelfscout.ui.common.BookCover
import com.shelfscout.ui.common.EmptyState
import com.shelfscout.ui.common.ScreenHeader
import com.shelfscout.ui.common.SearchIllustration
import com.shelfscout.ui.freebooks.FreeBadge
import kotlinx.coroutines.launch

@Composable
fun DiscoverScreen(modifier: Modifier = Modifier) {
    val viewModel = viewModel<DiscoverViewModel>()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val suggestionState by viewModel.suggestions.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var suggestionsOpen by rememberSaveable { mutableStateOf(false) }
    /** Bottom edge of the search box in this screen's coordinates; the dropdown hangs from it. */
    var fieldBottomPx by remember { mutableStateOf(0) }
    var added by remember { mutableStateOf(setOf<String>()) }
    var freeOnly by rememberSaveable { mutableStateOf(false) }
    val shelfItems by viewModel.shelf.collectAsStateWithLifecycle()

    val wishlist by viewModel.wishlist.collectAsStateWithLifecycle()
    fun isSaved(b: BookDomain): Boolean =
        (b.providerId ?: b.title) in added || wishlist.any { w ->
            (!b.isbn13.isNullOrBlank() && w.isbn13 == b.isbn13) ||
                w.title.trim().equals(b.title.trim(), ignoreCase = true)
        }

    fun runSearch(text: String) {
        query = text
        suggestionsOpen = false
        viewModel.clearSuggestions()
        viewModel.search(text, immediate = true)
    }

    // Back closes the dropdown first; a second back leaves the screen as usual.
    BackHandler(enabled = suggestionsOpen) { suggestionsOpen = false }

    val selected by viewModel.selected.collectAsStateWithLifecycle()
    selected?.let { sel ->
        val key = sel.book.providerId ?: sel.book.title
        BookDetailsSheet(
            state = sel,
            added = isSaved(sel.book),
            onAdd = { added = added + key; scope.launch { viewModel.addToWishlist(sel.book) } },
            onDismiss = viewModel::closeDetails,
            onShelf = shelfItems.holds(sel.book),
            onAddToShelf = { scope.launch { viewModel.addToShelf(sel.book) } }
        )
    }

    val showDropdown = suggestionsOpen && suggestionState.items.isNotEmpty()

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenHeader("Discover", "Search Open Library")
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    suggestionsOpen = true
                    viewModel.search(it)
                    viewModel.suggest(it)
                },
                placeholder = { Text("Title, author, ISBN or publisher") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = ""; suggestionsOpen = false; viewModel.clearSuggestions(); viewModel.search("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(50),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch(query) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .onGloballyPositioned { fieldBottomPx = (it.positionInParent().y + it.size.height).toInt() }
            )
            when {
                state.isLoading -> Column(Modifier.fillMaxWidth()) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                    EmptyState(Icons.Filled.Search, "Searching…", "Looking through Open Library")
                }
                state.error != null -> EmptyState(Icons.Filled.Search, "Search failed", "Check your internet connection and try again.")
                state.query.isBlank() && query.isBlank() -> {
                    val history by viewModel.history.collectAsStateWithLifecycle()
                    if (history.isEmpty()) {
                        EmptyState(Icons.Filled.Search, "Find your next read", "Search by title, author, ISBN or publisher, then add books to your wishlist.", illustration = { SearchIllustration(size = 130.dp) })
                    } else {
                        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                            searchHistoryItems(
                                history = history,
                                onPick = ::runSearch,
                                onRemove = viewModel::removeFromHistory,
                                onClear = viewModel::clearHistory
                            )
                        }
                    }
                }
                state.results.isEmpty() -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyState(Icons.Filled.Search, "No books found", "Try another search.", illustration = { SearchIllustration(size = 110.dp) })
                    state.didYouMean?.let { corrected ->
                        TextButton(onClick = { runSearch(corrected) }) {
                            Text("Did you mean \"$corrected\"?")
                        }
                    }
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        FilterChip(
                            selected = freeOnly,
                            onClick = { freeOnly = !freeOnly },
                            label = { Text("Free only") },
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    val shown = if (freeOnly) state.results.filter { it.freeToRead } else state.results
                    if (shown.isEmpty()) item {
                        Text("No free books in these results.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
                    }
                    items(shown, key = { (it.providerId ?: it.title) + it.isbn13 }) { book ->
                        val key = book.providerId ?: book.title
                        Surface(
                            onClick = { viewModel.openDetails(book) },
                            shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                BookCover(localPath = null, url = book.coverUrl, modifier = Modifier.size(width = 72.dp, height = 106.dp))
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                                    Text(book.authors.joinToString(", ").ifBlank { "Unknown author" }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    book.publicationYear?.let { Text("First published $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                    if (book.freeToRead) FreeBadge(Modifier.padding(top = 6.dp))
                                }
                                if (isSaved(book)) {
                                    FilledTonalButton(onClick = {}, enabled = false) { Icon(Icons.Filled.Check, contentDescription = "Added") }
                                } else {
                                    Button(onClick = { added = added + key; scope.launch { viewModel.addToWishlist(book) } }) { Text("Add") }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showDropdown) {
            // Tapping anywhere below the search box (outside the dropdown) closes it.
            Box(
                Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, fieldBottomPx) }
                    .pointerInput(Unit) { detectTapGestures(onTap = { suggestionsOpen = false }) }
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(0, fieldBottomPx) }
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                val primary = MaterialTheme.colorScheme.primary
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                    items(suggestionState.items, key = { "${it.source}_${it.text}" }) { suggestion ->
                        SuggestionRow(
                            suggestion = suggestion,
                            label = highlight(suggestion.text, suggestionState.query, primary),
                            onPick = { runSearch(suggestion.text) },
                            onRemove = if (suggestion.source == SuggestionSource.History) {
                                { viewModel.removeSuggestion(suggestion) }
                            } else {
                                null
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    suggestion: Suggestion,
    label: AnnotatedString,
    onPick: () -> Unit,
    onRemove: (() -> Unit)?
) {
    val (icon, description) = when (suggestion.source) {
        SuggestionSource.History -> Icons.Filled.History to "Recent search"
        SuggestionSource.Wishlist -> Icons.Filled.Bookmark to "Wishlist"
        SuggestionSource.Found -> Icons.Filled.CheckCircle to "Found"
        SuggestionSource.Online -> Icons.Filled.Public to "Open Library"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onPick)
            .padding(start = 16.dp, end = if (onRemove != null) 4.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = description, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 12.dp)
        )
        if (onRemove != null) {
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Close, contentDescription = "Remove from history", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The suggestion text with the part that matches [query] in bold and [accent]. */
private fun highlight(text: String, query: String, accent: Color): AnnotatedString = buildAnnotatedString {
    append(text)
    SuggestionMerger.matchRange(text, query)?.let { range ->
        addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = accent), range.first, range.last + 1)
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.searchHistoryItems(
    history: List<String>, onPick: (String) -> Unit, onRemove: (String) -> Unit, onClear: () -> Unit
) {
    item {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent searches", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = onClear) { Text("Clear all") }
        }
    }
    items(history, key = { "h_$it" }) { q ->
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(12.dp)).clickable { onPick(q) }.padding(start = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(q, style = MaterialTheme.typography.bodyLarge, maxLines = 1, modifier = Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 14.dp))
            IconButton(onClick = { onRemove(q) }) {
                Icon(Icons.Filled.Close, contentDescription = "Remove from history", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

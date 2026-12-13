package com.shelfscout.ui.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.FilterChip
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.TextButton
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shelfscout.ui.common.BookCover
import com.shelfscout.ui.common.EmptyState
import com.shelfscout.ui.common.ScreenHeader
import com.shelfscout.ui.common.SearchIllustration
import kotlinx.coroutines.launch

@Composable
fun DiscoverScreen(modifier: Modifier = Modifier) {
    val viewModel = viewModel<DiscoverViewModel>()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var added by remember { mutableStateOf(setOf<String>()) }

    val wishlist by viewModel.wishlist.collectAsStateWithLifecycle()
    fun isSaved(b: com.shelfscout.domain.model.BookDomain): Boolean =
        (b.providerId ?: b.title) in added || wishlist.any { w ->
            (!b.isbn13.isNullOrBlank() && w.isbn13 == b.isbn13) ||
                w.title.trim().equals(b.title.trim(), ignoreCase = true)
        }

    val selected by viewModel.selected.collectAsStateWithLifecycle()
    selected?.let { sel ->
        val key = sel.book.providerId ?: sel.book.title
        BookDetailsSheet(
            state = sel,
            added = isSaved(sel.book),
            onAdd = { added = added + key; scope.launch { viewModel.addToWishlist(sel.book) } },
            onDismiss = viewModel::closeDetails
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader("Discover", "Search Open Library", illustration = { SearchIllustration(size = 60.dp) })
        OutlinedTextField(
            value = query,
            onValueChange = { query = it; viewModel.search(it) },
            placeholder = { Text("Title, author, ISBN or publisher") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = ""; viewModel.search("") }) { Icon(Icons.Filled.Clear, contentDescription = "Clear") }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { viewModel.search(query, immediate = true) }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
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
                            onPick = { query = it; viewModel.search(it, immediate = true) },
                            onRemove = viewModel::removeFromHistory,
                            onClear = viewModel::clearHistory
                        )
                    }
                }
            }
            state.results.isEmpty() -> EmptyState(Icons.Filled.Search, "No books found", "Try another search.", illustration = { SearchIllustration(size = 110.dp) })
            else -> LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.results, key = { (it.providerId ?: it.title) + it.isbn13 }) { book ->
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

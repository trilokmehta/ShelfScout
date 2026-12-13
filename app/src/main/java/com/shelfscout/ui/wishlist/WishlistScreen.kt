package com.shelfscout.ui.wishlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shelfscout.domain.model.WishlistItem
import com.shelfscout.ui.common.BookCover
import com.shelfscout.ui.common.EmptyState
import com.shelfscout.ui.common.ScreenHeader
import com.shelfscout.ui.common.StatusPill

@Composable
fun WishlistScreen(modifier: Modifier = Modifier) {
    val viewModel = viewModel<WishlistViewModel>()
    val items by viewModel.items.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("all") }
    var editing by remember { mutableStateOf<WishlistItem?>(null) }
    var removing by remember { mutableStateOf<WishlistItem?>(null) }

    LaunchedEffect(Unit) { viewModel.load() }

    val filtered = remember(items, query, statusFilter) {
        items.filter { item ->
            (query.isBlank() ||
                item.title.contains(query, ignoreCase = true) ||
                item.authors.joinToString(" ").contains(query, ignoreCase = true)) &&
                (statusFilter == "all" || item.status == statusFilter)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader("Wishlist", "${items.size} book${if (items.size == 1) "" else "s"}")
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search your wishlist") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("all" to "All", "wishlist" to "Wishlist", "looking" to "Looking", "found" to "Found", "purchased" to "Purchased").forEach { (key, label) ->
                FilterChip(selected = statusFilter == key, onClick = { statusFilter = key }, label = { Text(label) })
            }
        }
        if (filtered.isEmpty()) {
            EmptyState(
                Icons.Filled.Book,
                if (items.isEmpty()) "Your wishlist is empty" else "No matches",
                if (items.isEmpty()) "Discover books and add them here." else "Try a different search or filter."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.entryId }) { item ->
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.Top) {
                                BookCover(item.coverLocalPath)
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                                    Text(item.authors.joinToString(", ").ifBlank { "Unknown author" }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    Row(Modifier.padding(top = 6.dp)) { StatusPill(item.status) }
                                    if (!item.notes.isNullOrBlank()) {
                                        Text(item.notes ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp), maxLines = 2)
                                    }
                                }
                                IconButton(onClick = { removing = item }) { Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                            Row(Modifier.padding(top = 4.dp)) {
                                if (item.status != "found") TextButton(onClick = { viewModel.updateStatus(item, "found") }) { Text("Mark found") }
                                if (item.status != "purchased") TextButton(onClick = { viewModel.updateStatus(item, "purchased") }) { Text("Purchased") }
                                if (item.status != "looking") TextButton(onClick = { viewModel.updateStatus(item, "looking") }) { Text("Still looking") }
                                TextButton(onClick = { editing = item }) { Text("Notes") }
                            }
                        }
                    }
                }
            }
        }
    }

    removing?.let { item ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove book?") },
            text = { Text("\"${item.title}\" will be removed from your wishlist.") },
            confirmButton = { TextButton(onClick = { viewModel.remove(item.entryId); removing = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } }
        )
    }
    editing?.let { item ->
        var text by remember(item.entryId) { mutableStateOf(item.notes.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Notes") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, placeholder = { Text("Edition, price, shop…") }) },
            confirmButton = { TextButton(onClick = { viewModel.updateNotes(item.entryId, text); editing = null }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
        )
    }
}

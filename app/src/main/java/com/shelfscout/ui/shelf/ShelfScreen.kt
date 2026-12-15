package com.shelfscout.ui.shelf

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shelfscout.domain.model.BookDomain
import com.shelfscout.domain.model.ShelfItem
import com.shelfscout.domain.shelf.ShelfSort
import com.shelfscout.domain.shelf.ShelfStatus
import com.shelfscout.ui.common.BookCover
import com.shelfscout.ui.common.EmptyState
import kotlinx.coroutines.launch

/**
 * Open Library cover for a shelf book, used when its saved cover file is missing (for example the
 * download failed when the book was added, or the covers cache was cleared). Uses the first ISBN-13.
 */
private fun shelfCoverUrl(isbn13: String?): String? {
    val isbn = isbn13?.split(',')?.map { it.trim() }?.firstOrNull { it.length == 13 } ?: return null
    return "https://covers.openlibrary.org/b/isbn/$isbn-M.jpg"
}

@Composable
fun ShelfScreen(modifier: Modifier = Modifier, viewModel: ShelfViewModel = viewModel()) {
    val visible by viewModel.visible.collectAsState()
    val shelfNames by viewModel.shelfNames.collectAsState()
    val query by viewModel.query.collectAsState()
    val status by viewModel.statusFilter.collectAsState()
    val shelf by viewModel.shelfFilter.collectAsState()
    val sort by viewModel.sort.collectAsState()

    var listMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<ShelfItem?>(null) }
    var showAdd by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.query.value = it },
                placeholder = { Text("Search your shelf") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier.weight(1f)
            )
            SortMenu(sort) { viewModel.sort.value = it }
            IconButton(onClick = { listMode = !listMode }) {
                Icon(
                    if (listMode) Icons.Default.GridView else Icons.AutoMirrored.Filled.List,
                    contentDescription = if (listMode) "Show shelves" else "Show list"
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = status == null, onClick = { viewModel.statusFilter.value = null }, label = { Text("Any status") })
            ShelfStatus.all.forEach { s ->
                FilterChip(selected = status == s, onClick = { viewModel.statusFilter.value = s }, label = { Text(ShelfStatus.label(s)) })
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = shelf == null, onClick = { viewModel.shelfFilter.value = null }, label = { Text("All shelves") })
            FilterChip(selected = shelf == "", onClick = { viewModel.shelfFilter.value = "" }, label = { Text("Unsorted") })
            shelfNames.forEach { name ->
                FilterChip(selected = shelf == name, onClick = { viewModel.shelfFilter.value = name }, label = { Text(name) })
            }
        }
        TextButton(onClick = { showAdd = true }) { Text("+ Add a book to your shelf") }

        if (visible.isEmpty()) {
            EmptyState(
                icon = Icons.Default.GridView,
                title = "Nothing on your shelf yet",
                message = "Add books you own, or tap \"I bought it\" on a found book.",
                modifier = Modifier.fillMaxWidth()
            )
        } else if (listMode) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(visible, key = { it.entryId }) { item ->
                    ShelfListRow(item) { selected = item }
                }
            }
        } else {
            ShelfRows(visible, onOpen = { selected = it })
        }
    }

    selected?.let { item ->
        ShelfActionSheet(
            item = item,
            shelfNames = shelfNames,
            onDismiss = { selected = null },
            onStatus = { viewModel.updateStatus(item.entryId, it) },
            onMove = { viewModel.moveToShelf(item.entryId, it) },
            onRemove = { viewModel.remove(item.entryId); selected = null }
        )
    }
    if (showAdd) {
        AddBookDialog(viewModel = viewModel, onDismiss = { showAdd = false })
    }
}

@Composable
private fun SortMenu(current: ShelfSort, onPick: (ShelfSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Default.Sort, contentDescription = "Sort") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf(ShelfSort.Recent to "Recently added", ShelfSort.Title to "Title", ShelfSort.Author to "Author").forEach { (s, label) ->
                DropdownMenuItem(
                    text = { Text(if (s == current) "$label (current)" else label) },
                    onClick = { onPick(s); open = false }
                )
            }
        }
    }
}

/** Covers laid out on shelf planks, grouped by shelf name. Each row of three covers sits on a wooden plank. */
@Composable
private fun ShelfRows(items: List<ShelfItem>, onOpen: (ShelfItem) -> Unit) {
    val groups = items.groupBy { it.shelfName ?: "" }.toList()
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        groups.forEach { (name, books) ->
            item(key = "h-$name") {
                Text(
                    "${if (name.isEmpty()) "Unsorted" else name}  ·  ${books.size}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                )
            }
            items(books.chunked(3), key = { row -> row.joinToString { it.entryId.toString() } }) { row ->
                Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                        row.forEach { item ->
                            Column(Modifier.weight(1f).clickable { onOpen(item) }, horizontalAlignment = Alignment.CenterHorizontally) {
                                BookCover(localPath = item.coverLocalPath, url = shelfCoverUrl(item.isbn13), modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f).shadow(6.dp, RoundedCornerShape(4.dp)))
                                Text(
                                    item.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                                )
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                    // wooden plank the books rest on
                    Box(
                        Modifier.fillMaxWidth().height(10.dp).shadow(2.dp, RoundedCornerShape(3.dp))
                            .clip(RoundedCornerShape(3.dp)).background(Color(0xFF8B5E3C))
                    )
                }
            }
        }
    }
}

@Composable
private fun ShelfListRow(item: ShelfItem, onOpen: () -> Unit) {
    Surface(
        tonalElevation = 1.dp,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            BookCover(localPath = item.coverLocalPath, url = shelfCoverUrl(item.isbn13), modifier = Modifier.size(width = 44.dp, height = 64.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    item.authors.joinToString(", ").ifEmpty { "Unknown author" },
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${ShelfStatus.label(item.status)} | ${item.shelfName ?: "Unsorted"}",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ShelfActionSheet(
    item: ShelfItem,
    shelfNames: List<String>,
    onDismiss: () -> Unit,
    onStatus: (String) -> Unit,
    onMove: (String?) -> Unit,
    onRemove: () -> Unit
) {
    var shelfText by remember(item.entryId) { mutableStateOf(item.shelfName.orEmpty()) }
    var confirmRemove by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("Status", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ShelfStatus.all.forEach { s ->
                    FilterChip(selected = item.status == s, onClick = { onStatus(s) }, label = { Text(ShelfStatus.label(s)) })
                }
            }
            Text("Shelf", style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(
                value = shelfText,
                onValueChange = { shelfText = it },
                placeholder = { Text("Leave empty for unsorted") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                shelfNames.forEach { name ->
                    FilterChip(selected = false, onClick = { shelfText = name }, label = { Text(name) })
                }
            }
            TextButton(onClick = { onMove(shelfText) }) { Text("Move to this shelf") }
            TextButton(onClick = { confirmRemove = true }) { Text("Remove from shelf") }
            Spacer(Modifier.height(16.dp))
        }
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove from shelf?") },
            text = { Text("\"${item.title}\" will be taken off your shelf. The book stays in your wishlist or found list.") },
            confirmButton = { TextButton(onClick = onRemove) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AddBookDialog(viewModel: ShelfViewModel, onDismiss: () -> Unit) {
    var term by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<BookDomain>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to your shelf") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = term,
                    onValueChange = { term = it },
                    placeholder = { Text("Title, author or ISBN") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    enabled = term.isNotBlank() && !busy,
                    onClick = {
                        busy = true; error = null
                        scope.launch {
                            viewModel.searchBooks(term.trim())
                                .onSuccess { results = it.take(8) }
                                .onFailure { error = "Search failed. Check your connection and try again." }
                            busy = false
                        }
                    }
                ) { Text(if (busy) "Searching..." else "Search") }
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                results.forEach { book ->
                    Text(
                        "${book.title}${book.authors.firstOrNull()?.let { " - $it" } ?: ""}",
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().clickable {
                            scope.launch {
                                viewModel.addBook(book)
                                onDismiss()
                            }
                        }.padding(vertical = 6.dp)
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

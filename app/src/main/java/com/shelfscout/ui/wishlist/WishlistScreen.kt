package com.shelfscout.ui.wishlist

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import com.shelfscout.ui.common.LocalOpenBookDetails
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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.height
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
import com.shelfscout.ui.common.WishlistIllustration

@Composable
fun WishlistScreen(modifier: Modifier = Modifier, initialSegment: Int = 0) {
    val viewModel = viewModel<WishlistViewModel>()
    val items by viewModel.items.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("all") }
    var editing by remember { mutableStateOf<WishlistItem?>(null) }
    val openDetails = LocalOpenBookDetails.current
    var menuFor by remember { mutableStateOf<WishlistItem?>(null) }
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

    // 0 = Wishlist, 1 = Found, 2 = Shelf
    var segment by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(initialSegment) }
    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(
            "Wishlist",
            when (segment) {
                1 -> "Books you found in shops"
                2 -> "Books you own"
                else -> "${items.size} book${if (items.size == 1) "" else "s"}"
            }
        )
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)).padding(4.dp)
        ) {
            listOf("Wishlist" to 0, "Found" to 1, "Shelf" to 2).forEach { (label, index) ->
                val on = segment == index
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(50))
                        .background(if (on) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { segment = index }.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (segment == 1) {
            com.shelfscout.ui.found.FoundScreen(Modifier.weight(1f), showHeader = false)
        } else if (segment == 2) {
            com.shelfscout.ui.shelf.ShelfScreen(Modifier.weight(1f))
        } else {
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
                val count = if (key == "all") items.size else items.count { it.status == key }
                FilterChip(
                    selected = statusFilter == key, onClick = { statusFilter = key },
                    label = { Text(if (count > 0) "$label · $count" else label) },
                    shape = RoundedCornerShape(50)
                )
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
                    Surface(
                        onClick = { openDetails(item.bookId) },
                        shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    ) {
                        Row(Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.Top) {
                            BookCover(item.coverLocalPath, modifier = Modifier.size(width = 84.dp, height = 124.dp).clip(RoundedCornerShape(10.dp)))
                            Column(Modifier.weight(1f).padding(start = 14.dp, end = 2.dp).heightIn(min = 124.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    Text(
                                        item.authors.joinToString(", ").ifBlank { "Unknown author" } + (item.publicationYear?.let { " · $it" } ?: ""),
                                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                                Column {
                                    if (!item.notes.isNullOrBlank()) {
                                        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), modifier = Modifier.padding(top = 8.dp)) {
                                            Text(item.notes ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                        }
                                    }
                                    Row(Modifier.padding(top = 10.dp)) { StatusPill(item.status) }
                                }
                            }
                            IconButton(onClick = { menuFor = item }) { Icon(Icons.Filled.MoreVert, contentDescription = "Options", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
        }
        }
    }

    menuFor?.let { item ->
        @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { menuFor = null }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BookCover(item.coverLocalPath, modifier = Modifier.size(width = 44.dp, height = 64.dp).clip(RoundedCornerShape(8.dp)))
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text(item.authors.joinToString(", ").ifBlank { "Unknown author" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
                Text("Status", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("wishlist" to "Wishlist", "looking" to "Still looking", "found" to "Found", "purchased" to "Purchased").forEach { (key, label) ->
                        FilterChip(
                            selected = item.status == key, shape = RoundedCornerShape(50), label = { Text(label) },
                            onClick = { if (item.status != key) viewModel.updateStatus(item, key); menuFor = null }
                        )
                    }
                }
                androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
                if (item.status != "purchased") {
                    SheetAction(Icons.Filled.ShoppingCart, "I bought it", MaterialTheme.colorScheme.onSurface) { menuFor = null; viewModel.markBought(item) }
                }
                SheetAction(Icons.Filled.Edit, "Add or edit notes", MaterialTheme.colorScheme.onSurface) { menuFor = null; editing = item }
                SheetAction(Icons.Filled.Delete, "Remove from wishlist", MaterialTheme.colorScheme.error) { menuFor = null; removing = item }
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

@Composable
private fun SheetAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tint: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint, modifier = Modifier.padding(start = 16.dp))
    }
}

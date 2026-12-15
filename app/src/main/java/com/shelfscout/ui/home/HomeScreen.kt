package com.shelfscout.ui.home

import com.shelfscout.ui.common.LocalOpenBookDetails
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shelfscout.theme.PossibleMatchAmber
import com.shelfscout.theme.StrongMatchGreen
import com.shelfscout.ui.common.BookCover
import com.shelfscout.ui.common.EmptyState
import com.shelfscout.ui.common.HeaderMenu
import com.shelfscout.ui.common.HeaderMenuItem
import com.shelfscout.ui.common.ShelfIllustration
import com.shelfscout.ui.common.WishlistIllustration
import com.shelfscout.ui.common.ScreenHeader
import com.shelfscout.ui.common.SectionTitle
import com.shelfscout.ui.common.StatTile
import com.shelfscout.ui.common.StatusPill

@Composable
fun HomeScreen(
    onScan: () -> Unit,
    onDiscover: () -> Unit,
    onShelf: () -> Unit = {},
    onMusic: () -> Unit = {},
    onFreeBooks: () -> Unit = {},
    onContinueReading: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val viewModel = viewModel<HomeViewModel>()
    val items by viewModel.wishlistItems.collectAsStateWithLifecycle()
    val shelf by viewModel.shelfItems.collectAsStateWithLifecycle()
    val reading by viewModel.continueReading.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.load() }

    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(
            title = "ShelfScout",
            subtitle = "Find the books you're hunting for",
            illustration = { ShelfIllustration(size = 60.dp) }
        )
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text("At a bookshop?", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimary)
                        Text(
                            "Point your camera at a shelf and ShelfScout highlights books from your wishlist.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
                        )
                        Row {
                            Button(
                                modifier = Modifier.weight(1f),
                                onClick = onScan,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onPrimary, contentColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(Icons.Filled.Camera, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Scan", maxLines = 1)
                            }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = onDiscover,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onPrimary)
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Find books", maxLines = 1)
                            }
                        }
                    }
                }
            }
            item {
                Surface(
                    onClick = onMusic,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Study music", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Free lofi and focus tracks for reading. Opens the Music tab.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item {
                Surface(
                    onClick = onFreeBooks,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Book, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Free books to read", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Public domain classics and more, read in the app.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            reading?.let { progress ->
                item {
                    Surface(
                        onClick = { onContinueReading(progress.bookKey) },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Continue reading", style = MaterialTheme.typography.labelLarge)
                            Text(progress.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                            progress.author?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            }
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatTile("Wishlist", items.count { it.status == "wishlist" }, Icons.Filled.Book, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        StatTile("Found", items.count { it.status == "found" }, Icons.Filled.CheckCircle, StrongMatchGreen, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatTile("Still looking", items.count { it.status == "looking" }, Icons.Filled.Visibility, PossibleMatchAmber, Modifier.weight(1f))
                        StatTile("Purchased", items.count { it.status == "purchased" }, Icons.Filled.ShoppingCart, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                    }
                }
            }
            item { MyShelfCard(shelf = shelf, onOpen = onShelf) }
            item { SectionTitle("Recently added") }
            if (items.isEmpty()) {
                item {
                    EmptyState(
                        Icons.Filled.Book, "Your wishlist is empty", "Search for a book in Discover and add it to start hunting.",
                        illustration = { WishlistIllustration(size = 120.dp) }
                    )
                }
            } else {
                items(items.sortedByDescending { it.addedAt }.take(5), key = { it.entryId }) { book ->
                    val openDetails = LocalOpenBookDetails.current
                    Surface(
                        onClick = { openDetails(book.bookId) },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 1.dp
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            BookCover(book.coverLocalPath, modifier = Modifier.size(width = 68.dp, height = 100.dp))
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                                Text(book.authors.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            StatusPill(book.status)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MyShelfCard(shelf: List<com.shelfscout.domain.model.ShelfItem>, onOpen: () -> Unit) {
    Surface(
        tonalElevation = 1.dp,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clickable(onClick = onOpen)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("My Shelf", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (shelf.isEmpty()) "Books you own, in one place" else "${shelf.size} book${if (shelf.size == 1) "" else "s"} owned",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy((-12).dp)) {
                shelf.take(3).forEach { item ->
                    BookCover(localPath = item.coverLocalPath, modifier = Modifier.size(width = 36.dp, height = 52.dp))
                }
            }
        }
    }
}

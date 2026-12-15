@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.shelfscout.ui.freebooks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shelfscout.domain.freebooks.FreeBook
import com.shelfscout.domain.freebooks.FreeCategory
import com.shelfscout.domain.freebooks.FreeLanguages
import com.shelfscout.domain.freebooks.FreeMood
import com.shelfscout.domain.freebooks.FreeSort
import com.shelfscout.ui.common.BookCover
import com.shelfscout.ui.common.ScreenHeader
import com.shelfscout.ui.common.SectionTitle

/** Free library home: search, browse categories, surprise, and one row per category. */
@Composable
fun FreeLibraryScreen(
    onBack: () -> Unit,
    onCategory: (FreeCategory) -> Unit,
    onOpenBook: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel = viewModel<FreeLibraryViewModel>()
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val mood by viewModel.mood.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    val context = LocalContext.current

    Column(modifier = modifier.fillMaxSize()) {
        ScreenHeader(title = "Free books", subtitle = "Public domain, free to read", onBack = onBack, titleBold = true)
        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        viewModel.search(it)
                    },
                    label = { Text("Search title or author") },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LanguageMenu(language, onPick = viewModel::setLanguage, modifier = Modifier.weight(1f))
                    SortMenu(sort, onPick = viewModel::setSort, modifier = Modifier.weight(1f))
                }
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    items(FreeMood.values().toList(), key = { it.name }) { option ->
                        FilterChip(
                            selected = mood == option,
                            onClick = {
                                // Picking a mood replaces the typed search; picking it again clears it.
                                query = ""
                                viewModel.setMood(option)
                            },
                            label = { Text(option.label) }
                        )
                    }
                }
            }
            item {
                Surface(
                    onClick = {
                        viewModel.surprise(
                            excludeKey = null,
                            onBook = { onOpenBook(it.key) },
                            onError = { Toast.makeText(context, "No free book is available right now", Toast.LENGTH_SHORT).show() }
                        )
                    },
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Shuffle, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Surprise me", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text("Open a random popular free book", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }
            val result = search
            if (result != null) {
                item { SectionTitle("Results") }
                when (result) {
                    is LoadState.Loading -> item { LoadingLine() }
                    is LoadState.Failed -> item {
                        RetryLine(result.message) { mood?.let { viewModel.setMood(it) } ?: viewModel.search(query) }
                    }
                    is LoadState.Loaded -> {
                        if (result.books.isEmpty()) item { Text("No free books match that search.", modifier = Modifier.padding(horizontal = 20.dp)) }
                        items(sort.apply(result.books), key = { it.key }) { book ->
                            FreeBookRow(book, onClick = { onOpenBook(book.key) })
                        }
                    }
                }
            } else {
                item {
                    Text(
                        "Browse by category",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp)
                    )
                }
                items(FreeCategory.values().toList().chunked(2)) { pair ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { category ->
                            CategoryTile(category, onClick = { onCategory(category) }, modifier = Modifier.weight(1f))
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                FreeCategory.values().forEach { category ->
                    item(key = "row-${category.name}") {
                        CategoryRow(
                            category = category,
                            state = rows[category] ?: LoadState.Loading,
                            sort = sort,
                            onOpenBook = onOpenBook,
                            onRetry = { viewModel.loadRow(category) },
                            onMore = { onCategory(category) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(
    category: FreeCategory,
    state: LoadState,
    sort: FreeSort,
    onOpenBook: (String) -> Unit,
    onRetry: () -> Unit,
    onMore: () -> Unit
) {
    Column(Modifier.padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                category.label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).padding(start = 20.dp, bottom = 8.dp)
            )
            TextButton(onClick = onMore) { Text("More") }
        }
        when (state) {
            is LoadState.Loading -> LoadingLine()
            is LoadState.Failed -> RetryLine(state.message, onRetry)
            is LoadState.Loaded -> {
                val books = sort.apply(state.books).take(12)
                if (books.isEmpty()) {
                    Text("No free books here yet.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 20.dp))
                } else {
                    LazyRow(
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(books, key = { it.key }) { book -> FreeBookTile(book, onClick = { onOpenBook(book.key) }) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryTile(category: FreeCategory, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Box(Modifier.fillMaxSize().padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
            Text(category.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun FreeBookTile(book: FreeBook, onClick: () -> Unit) {
    Column(Modifier.width(104.dp).clickable(onClick = onClick)) {
        BookCover(localPath = null, url = book.coverUrl, modifier = Modifier.size(104.dp, 150.dp))
        Text(book.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        Text(book.primaryAuthor, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun FreeBookRow(book: FreeBook, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookCover(localPath = null, url = book.coverUrl, modifier = Modifier.size(112.dp, 164.dp))
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(book.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(book.primaryAuthor, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!book.hasText) Text("PDF/EPUB", style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun LoadingLine() {
    Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.5.dp)
    }
}

@Composable
private fun RetryLine(message: String, onRetry: () -> Unit) {
    TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = 12.dp)) { Text("$message. Tap to retry") }
}

@Composable
fun LanguageMenu(current: String, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = FreeLanguages.label(current),
            onValueChange = {},
            readOnly = true,
            label = { Text("Language") },
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            FreeLanguages.options.forEach { (code, label) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { onPick(code); expanded = false })
            }
        }
    }
}

@Composable
fun SortMenu(current: FreeSort, onPick: (FreeSort) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = current.label,
            onValueChange = {},
            readOnly = true,
            label = { Text("Sort") },
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            FreeSort.values().forEach { option ->
                DropdownMenuItem(text = { Text(option.label) }, onClick = { onPick(option); expanded = false })
            }
        }
    }
}

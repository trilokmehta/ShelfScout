package com.shelfscout.ui.freebooks

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment as UiAlignment
import com.shelfscout.ui.common.ScreenHeader

/** All free books in one category, with sort, language and in-category search. */
@Composable
fun FreeCategoryScreen(
    onBack: () -> Unit,
    onOpenBook: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel = viewModel<FreeCategoryViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    Column(modifier = modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
        }
        ScreenHeader(title = viewModel.category.label, subtitle = PublicDomainNote)
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                viewModel.setQuery(it)
            },
            label = { Text("Search in ${viewModel.category.label}") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
            LanguageMenu(language, onPick = viewModel::setLanguage, modifier = Modifier.weight(1f))
            SortMenu(sort, onPick = viewModel::setSort, modifier = Modifier.weight(1f))
        }
        when (val current = state) {
            is LoadState.Loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = UiAlignment.Center) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.5.dp)
            }
            is LoadState.Failed -> TextButton(onClick = viewModel::load, modifier = Modifier.padding(16.dp)) {
                Text("${current.message}. Tap to retry")
            }
            is LoadState.Loaded -> {
                val books = sort.apply(current.books)
                if (books.isEmpty()) {
                    Text("No free books match here. Try another language or search.", modifier = Modifier.padding(20.dp))
                } else {
                    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
                        items(books, key = { it.key }) { book -> FreeBookRow(book, onClick = { onOpenBook(book.key) }) }
                    }
                }
            }
        }
    }
}

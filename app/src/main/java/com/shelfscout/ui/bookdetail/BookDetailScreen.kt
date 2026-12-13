@file:OptIn(ExperimentalMaterial3Api::class)

package com.shelfscout.ui.bookdetail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun BookDetailScreen(bookId: Long, modifier: Modifier = Modifier) {
    val viewModel = viewModel<BookDetailViewModel>()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(bookId) { viewModel.loadBook(bookId) }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Book Details") })
        val book = state.book
        if (book == null) {
            Text(if (state.isLoading) "Loading…" else "Book not found", modifier = Modifier.padding(16.dp))
        } else {
            Column(Modifier.padding(16.dp)) {
                Text(book.title, style = MaterialTheme.typography.titleLarge)
                Text(book.authors.joinToString(", "), style = MaterialTheme.typography.bodyLarge)
                book.publisher?.let { Text("Publisher: $it") }
                book.publicationYear?.let { Text("Year: $it") }
                book.isbn13?.let { Text("ISBN-13: ${it.substringBefore(',')}") }
                book.isbn10?.let { Text("ISBN-10: $it") }
            }
        }
    }
}

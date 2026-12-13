package com.shelfscout.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.shelfscout.di.ServiceLocator
import com.shelfscout.ui.discover.BookDetailsSheet
import com.shelfscout.ui.discover.DiscoverViewModel

/** Call with a saved book's id from anywhere in the app to show its full details sheet. */
val LocalOpenBookDetails = compositionLocalOf<(Long) -> Unit> { {} }

@Composable
fun BookDetailsHost(content: @Composable () -> Unit) {
    var openId by remember { mutableStateOf<Long?>(null) }
    var state by remember { mutableStateOf<DiscoverViewModel.DetailsState?>(null) }

    LaunchedEffect(openId) {
        val id = openId ?: run { state = null; return@LaunchedEffect }
        val repo = ServiceLocator.bookRepository()
        val book = repo.getBook(id) ?: run { openId = null; return@LaunchedEffect }
        state = DiscoverViewModel.DetailsState(book)
        val pid = book.providerId
        state = if (pid == null) DiscoverViewModel.DetailsState(book, loading = false, error = "No details available")
        else repo.getBookDetails(pid).fold(
            onSuccess = { DiscoverViewModel.DetailsState(book, loading = false, details = it) },
            onFailure = { DiscoverViewModel.DetailsState(book, loading = false, error = "Couldn't load details. Check your connection.") }
        )
    }

    CompositionLocalProvider(LocalOpenBookDetails provides { openId = it }) { content() }
    state?.let { BookDetailsSheet(state = it, added = true, onAdd = {}, onDismiss = { openId = null }) }
}

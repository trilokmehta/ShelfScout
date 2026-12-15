package com.shelfscout.ui.discover

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shelfscout.di.ServiceLocator
import com.shelfscout.domain.freebooks.FreeBook
import com.shelfscout.domain.model.BookDetails
import com.shelfscout.ui.common.BookCover
import com.shelfscout.ui.freebooks.FreeBadge
import com.shelfscout.ui.freebooks.LocalOpenReader
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue

/** Bottom sheet with everything Open Library knows about the tapped book. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookDetailsSheet(
    state: DiscoverViewModel.DetailsState,
    added: Boolean,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
    headline: String? = null,
    extraAction: (@Composable () -> Unit)? = null,
    onShelf: Boolean = false,
    onAddToShelf: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val book = state.book
    val d = state.details
    // Free public domain edition, matched by title and author. Null while loading or when none exists.
    val freeBook by produceState<FreeBook?>(null, book.title, book.authors) {
        value = ServiceLocator.freeBookRepository().findFreeEdition(book.title, book.authors)
    }
    val openReader = LocalOpenReader.current

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 24.dp)
        ) {
            if (freeBook != null) FreeBadge(Modifier.padding(bottom = 8.dp))
            headline?.let {
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.padding(bottom = 12.dp)) {
                    Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
                }
            }
            Row(verticalAlignment = Alignment.Top) {
                BookCover(localPath = null, url = d?.coverUrl ?: book.coverUrl, modifier = Modifier.size(width = 104.dp, height = 152.dp))
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Text(d?.title ?: book.title, style = MaterialTheme.typography.titleLarge)
                    d?.subtitle?.let { Text(it, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    val authors = (d?.authors ?: book.authors).joinToString(", ").ifBlank { "Unknown author" }
                    Text(authors, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
                    if (d?.ratingAverage != null) {
                        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Star, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "%.1f".format(d.ratingAverage) + (d.ratingCount?.let { " ($it ratings)" } ?: ""),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            if (added) {
                FilledTonalButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Check, contentDescription = null); Text("  On your wishlist")
                }
            } else {
                Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) { Text("Add to wishlist") }
            }
            onAddToShelf?.let { addToShelf ->
                Spacer(Modifier.height(8.dp))
                if (onShelf) {
                    FilledTonalButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Check, contentDescription = null); Text("  On your shelf")
                    }
                } else {
                    OutlinedButton(onClick = addToShelf, modifier = Modifier.fillMaxWidth()) { Text("Add to shelf") }
                }
            }
            extraAction?.let { Spacer(Modifier.height(8.dp)); it() }
            freeBook?.let { free ->
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        openReader(free.key)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Read free") }
            }

            when {
                state.loading -> Row(Modifier.fillMaxWidth().padding(vertical = 28.dp), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                }
                d == null -> Text(
                    state.error ?: "No more details available.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
                else -> Details(d, onOpenLink = { url -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Details(d: BookDetails, onOpenLink: (String) -> Unit) {
    d.description?.let { Section("About this book") { com.shelfscout.ui.common.MarkdownText(it, onLink = onOpenLink) } }
    d.firstSentence?.let { Section("First sentence") { Text("\u201C$it\u201D", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } }

    val facts = buildList {
        d.firstPublishYear?.let { add("First published" to it.toString()) }
        d.firstPublishDate?.takeIf { d.firstPublishYear == null }?.let { add("First published" to it) }
        d.publishers.takeIf { it.isNotEmpty() }?.let { add("Publishers" to it.take(4).joinToString(", ") + if (it.size > 4) " +${it.size - 4} more" else "") }
        d.editionCount?.let { add("Editions" to it.toString()) }
        d.pages?.let { add("Pages (typical)" to it.toString()) }
        d.languages.takeIf { it.isNotEmpty() }?.let { add("Languages" to it.take(6).joinToString(", ") + if (it.size > 6) " +${it.size - 6} more" else "") }
        d.isbn13.takeIf { it.isNotEmpty() }?.let { add("ISBN-13" to it.joinToString(", ")) }
        d.isbn10.takeIf { it.isNotEmpty() }?.let { add("ISBN-10" to it.joinToString(", ")) }
    }
    if (facts.isNotEmpty()) {
        Section("Details") {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    facts.forEach { (k, v) ->
                        Row {
                            Text(k, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(120.dp))
                            Text(v, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
    if (d.subjects.isNotEmpty()) {
        Section("Subjects") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                d.subjects.forEach { AssistChip(onClick = {}, label = { Text(it, maxLines = 1) }) }
            }
        }
    }
    d.openLibraryUrl?.let { url ->
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = { onOpenLink(url) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.OpenInNew, contentDescription = null); Text("  View on Open Library")
        }
        Text(
            "Book data and covers courtesy of Open Library (openlibrary.org), shared under open licences by the Internet Archive.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp)
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Spacer(Modifier.height(18.dp))
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp))
    content()
}

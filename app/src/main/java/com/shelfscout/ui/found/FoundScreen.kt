package com.shelfscout.ui.found

import com.shelfscout.ui.common.LocalOpenBookDetails
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shelfscout.ui.common.EmptyState
import com.shelfscout.ui.common.ScreenHeader
import com.shelfscout.ui.common.StatusPill
import java.text.DateFormat
import java.util.Date

@Composable
fun FoundScreen(modifier: Modifier = Modifier, showHeader: Boolean = true) {
    val viewModel = viewModel<FoundViewModel>()
    val records by viewModel.records.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.load() }

    Column(modifier = modifier.fillMaxSize()) {
        if (showHeader) ScreenHeader("Found books", "Books you've spotted on a shelf")
        if (records.isEmpty()) {
            EmptyState(Icons.Filled.CheckCircle, "Nothing found yet", "Books detected by the scanner, or marked found in your wishlist, show up here.")
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(records, key = { it.id }) { r ->
                    val openDetails = LocalOpenBookDetails.current
                    Surface(onClick = { openDetails(r.bookId) },shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
                        Column(Modifier.padding(14.dp)) {
                            Text(r.title, style = MaterialTheme.typography.titleMedium)
                            Text(r.authors.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                "${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(r.foundAt))} · ${r.confidenceScore.toInt()}% · ${r.recognitionMethod}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            Row(Modifier.padding(top = 6.dp)) {
                                StatusPill(if (r.purchaseStatus == "purchased") "purchased" else "found")
                            }
                            Row {
                                if (r.purchaseStatus != "purchased") TextButton(onClick = { viewModel.markPurchased(r) }) { Text("Mark purchased") }
                                TextButton(onClick = { viewModel.remove(r) }) { Text("Not found") }
                            }
                        }
                    }
                }
            }
        }
    }
}

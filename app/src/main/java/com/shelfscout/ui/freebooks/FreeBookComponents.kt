@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.shelfscout.ui.freebooks

import androidx.compose.runtime.Composable

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign

/** Opens the in-app reader for a free book key. Provided by the navigator; a no-op elsewhere. */
val LocalOpenReader = compositionLocalOf<(String) -> Unit> { {} }

/** Small "Free" label shown on books that have a free public domain edition. */
@Composable
fun FreeBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.tertiaryContainer
    ) {
        Text(
            "Free",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            textAlign = TextAlign.Center
        )
    }
}

/** Shown on free-book screens: free means public domain, not necessarily free everywhere. */
const val PublicDomainNote =
    "Free here means public domain. Some books are public domain in the US but may still be under copyright in your country."

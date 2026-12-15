package com.shelfscout.ui.common

import android.content.Intent
import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.shelfscout.data.update.UpdateChecker
import com.shelfscout.data.update.UpdateInfo

/** Checks GitHub for a newer release once per launch and offers to download it. */
@Composable
fun UpdatePrompt() {
    val ctx = LocalContext.current
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var dismissed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val current = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull()
        if (!current.isNullOrBlank()) update = UpdateChecker.check(current)
    }

    val info = update
    if (info != null && !dismissed) {
        AlertDialog(
            onDismissRequest = { dismissed = true },
            title = { Text("Update available: v${info.version}") },
            text = { Text(info.notes.ifBlank { "A new version of ShelfScout is ready to download." }.take(600)) },
            confirmButton = {
                TextButton(onClick = {
                    dismissed = true
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl))) }
                }) { Text("Download") }
            },
            dismissButton = { TextButton(onClick = { dismissed = true }) { Text("Later") } }
        )
    }
}

package com.shelfscout.ui.common

import android.content.Intent
import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.shelfscout.data.update.UpdateChecker
import com.shelfscout.data.update.UpdateInfo
import com.shelfscout.data.update.UpdateInstaller
import java.io.File
import kotlinx.coroutines.launch

private enum class Phase { Available, Downloading, Ready, Failed }

/**
 * Checks GitHub for a newer release once per launch. Download fetches the APK inside the app, then
 * Install opens the system installer. Android still asks the user to confirm the install.
 */
@Composable
fun UpdatePrompt() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var dismissed by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf(Phase.Available) }
    var progress by remember { mutableFloatStateOf(0f) }
    var apk by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(Unit) {
        val current = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull()
        if (!current.isNullOrBlank()) update = UpdateChecker.check(current)
    }

    val info = update
    if (info == null || dismissed) return

    fun startDownload(apkUrl: String) {
        phase = Phase.Downloading
        progress = 0f
        scope.launch {
            runCatching {
                UpdateInstaller.download(ctx, apkUrl, info.version) { progress = it }
            }.onSuccess {
                apk = it
                phase = Phase.Ready
            }.onFailure {
                phase = Phase.Failed
            }
        }
    }

    when (phase) {
        Phase.Available -> AlertDialog(
            onDismissRequest = { dismissed = true },
            title = { Text("Update available: v${info.version}") },
            text = { Text(info.notes.ifBlank { "A new version of ShelfScout is ready to download." }.take(600)) },
            confirmButton = {
                TextButton(onClick = {
                    val apkUrl = info.apkUrl
                    if (apkUrl == null) {
                        dismissed = true
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl))) }
                    } else {
                        startDownload(apkUrl)
                    }
                }) { Text("Download") }
            },
            dismissButton = { TextButton(onClick = { dismissed = true }) { Text("Later") } }
        )

        Phase.Downloading -> AlertDialog(
            // Stays open until the download finishes so the file is not left half-written.
            onDismissRequest = {},
            title = { Text("Downloading v${info.version}") },
            text = {
                if (progress < 0f) LinearProgressIndicator(modifier = androidx.compose.ui.Modifier)
                else LinearProgressIndicator(progress = progress)
            },
            confirmButton = {}
        )

        Phase.Ready -> {
            val allowed = UpdateInstaller.canInstall(ctx)
            AlertDialog(
                onDismissRequest = { dismissed = true },
                title = { Text("Ready to install v${info.version}") },
                text = {
                    Text(
                        if (allowed) "Android will ask you to confirm the install. Your books and settings are kept."
                        else "First allow ShelfScout to install updates, then tap Install again."
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val file = apk ?: return@TextButton
                        // Check at tap time: the user may have just allowed installs in Settings.
                        if (UpdateInstaller.canInstall(ctx)) {
                            dismissed = true
                            runCatching { UpdateInstaller.install(ctx, file) }
                        } else {
                            runCatching { ctx.startActivity(UpdateInstaller.allowInstallsIntent(ctx)) }
                        }
                    }) { Text(if (allowed) "Install" else "Allow installs") }
                },
                dismissButton = { TextButton(onClick = { dismissed = true }) { Text("Later") } }
            )
        }

        Phase.Failed -> AlertDialog(
            onDismissRequest = { dismissed = true },
            title = { Text("Download failed") },
            text = { Text("Could not download the update. Check your connection, or open the release page in your browser.") },
            confirmButton = {
                TextButton(onClick = {
                    dismissed = true
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl))) }
                }) { Text("Open in browser") }
            },
            dismissButton = { TextButton(onClick = { dismissed = true }) { Text("Later") } }
        )
    }
}

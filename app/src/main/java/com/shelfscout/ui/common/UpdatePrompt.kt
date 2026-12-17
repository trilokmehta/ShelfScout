package com.shelfscout.ui.common

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.shelfscout.data.update.UpdateChecker
import com.shelfscout.data.update.UpdateInfo
import com.shelfscout.data.update.UpdateInstaller
import com.shelfscout.data.update.UpdateNotifier
import com.shelfscout.data.update.UpdateRequests
import java.io.File
import kotlinx.coroutines.launch

private enum class Phase { Available, Downloading, Ready, DownloadFailed, InstallFailed }

/**
 * Checks GitHub for a newer release once per launch. Download fetches the APK inside the app, then
 * Install opens the system installer. Android still asks the user to confirm the install.
 */
@Composable
fun UpdatePrompt() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var currentVersion by remember { mutableStateOf<String?>(null) }
    var dismissed by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf(Phase.Available) }
    var progress by remember { mutableFloatStateOf(0f) }
    var apk by remember { mutableStateOf<File?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var signatureMismatch by remember { mutableStateOf(false) }
    // Re-read on every resume, so coming back from Settings updates the button without a restart.
    var installAllowed by remember { mutableStateOf(UpdateInstaller.canInstall(ctx)) }

    LifecycleResumeEffect(Unit) {
        installAllowed = UpdateInstaller.canInstall(ctx)
        onPauseOrDispose {}
    }

    fun present(info: UpdateInfo) {
        update = info
        dismissed = false
        phase = Phase.Available
    }

    // A request that arrives mid-download waits here and is shown once the download ends.
    var pending by remember { mutableStateOf<UpdateInfo?>(null) }

    // Collect before the launch check starts, so its result is never missed.
    LaunchedEffect(Unit) {
        UpdateRequests.requests.collect { info ->
            if (phase == Phase.Downloading) pending = info else present(info)
        }
    }

    LaunchedEffect(phase) {
        val waiting = pending
        if (phase != Phase.Downloading && waiting != null) {
            pending = null
            present(waiting)
        }
    }

    LaunchedEffect(Unit) {
        val current = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull()
        currentVersion = current
        if (!current.isNullOrBlank()) UpdateChecker.check(current)?.let { UpdateRequests.show(it) }
    }

    val info = update
    if (info == null || dismissed) return

    fun openBrowser() {
        dismissed = true
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl))) }
    }

    fun startDownload(apkUrl: String) {
        phase = Phase.Downloading
        progress = 0f
        scope.launch {
            runCatching {
                UpdateInstaller.download(ctx, apkUrl, info.version) {
                    progress = it
                    UpdateNotifier.showProgress(ctx, info.version, it)
                }
            }.onSuccess {
                apk = it
                phase = Phase.Ready
                UpdateNotifier.showReady(ctx, info.version)
            }.onFailure {
                signatureMismatch = it is UpdateInstaller.SignatureMismatchException
                errorText = it.message
                phase = Phase.DownloadFailed
                UpdateNotifier.cancel(ctx)
            }
        }
    }

    fun install(file: File) {
        runCatching { UpdateInstaller.install(ctx, file) }
            .onSuccess {
                UpdateNotifier.cancel(ctx)
                dismissed = true
            }
            .onFailure {
                errorText = it.message
                phase = Phase.InstallFailed
            }
    }

    when (phase) {
        Phase.Available -> AlertDialog(
            onDismissRequest = { dismissed = true },
            icon = { UpdateBadge() },
            title = {
                Text("Update available", fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
                    VersionLine(current = currentVersion, latest = info.version)
                    Spacer(Modifier.height(14.dp))
                    NotesBox(parseNotes(info.notes))
                }
            },
            confirmButton = {
                Button(onClick = {
                    val apkUrl = info.apkUrl
                    if (apkUrl == null) openBrowser() else startDownload(apkUrl)
                }) { Text("Download") }
            },
            dismissButton = { TextButton(onClick = { dismissed = true }) { Text("Later") } }
        )

        Phase.Downloading -> AlertDialog(
            // Stays open until the download finishes so the file is not left half-written.
            onDismissRequest = {},
            icon = { UpdateBadge() },
            title = { Text("Downloading update", fontWeight = FontWeight.Bold) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "v${info.version}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        if (progress <= 0f) "…" else "${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(16.dp))
                    if (progress <= 0f) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            trackColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    } else {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                            trackColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Keep the app open. You can keep using the phone; a notification shows progress.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                    Text(if (progress <= 0f) "Starting…" else "Downloading…")
                }
            }
        )

        Phase.Ready -> AlertDialog(
            onDismissRequest = { dismissed = true },
            icon = { UpdateBadge() },
            title = { Text("Ready to install", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    VersionLine(current = currentVersion, latest = info.version)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (installAllowed) "Android will ask you to confirm. Your books and settings are kept."
                        else "Allow ShelfScout to install updates. You will come back here to finish.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val file = apk ?: return@Button
                    // Check at tap time too: the user may have just allowed installs in Settings.
                    if (UpdateInstaller.canInstall(ctx)) {
                        install(file)
                    } else {
                        runCatching { ctx.startActivity(UpdateInstaller.allowInstallsIntent(ctx)) }
                    }
                }) { Text(if (installAllowed) "Install" else "Allow installs") }
            },
            dismissButton = { TextButton(onClick = { dismissed = true }) { Text("Later") } }
        )

        Phase.DownloadFailed -> if (signatureMismatch) AlertDialog(
            onDismissRequest = { dismissed = true },
            icon = { UpdateBadge(error = true) },
            title = { Text("Can't update this install", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This ShelfScout was installed from a different source (for example a debug build from Android Studio), " +
                        "so Android won't update it in place. Uninstall ShelfScout, then install v${info.version} from the release page. " +
                        "Uninstalling deletes your local books and settings, so back them up first.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = { Button(onClick = { openBrowser() }) { Text("Open release page") } },
            dismissButton = { TextButton(onClick = { dismissed = true }) { Text("Later") } }
        ) else AlertDialog(
            onDismissRequest = { dismissed = true },
            icon = { UpdateBadge(error = true) },
            title = { Text("Download failed", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Could not download the update. Check your connection, or open the release page in your browser.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = { Button(onClick = { openBrowser() }) { Text("Open in browser") } },
            dismissButton = { TextButton(onClick = { dismissed = true }) { Text("Later") } }
        )

        Phase.InstallFailed -> AlertDialog(
            onDismissRequest = { dismissed = true },
            icon = { UpdateBadge(error = true) },
            title = { Text("Could not open the installer", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Android did not open the package installer${errorText?.let { " ($it)" }.orEmpty()}. " +
                        "You can install from the release page instead.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = { Button(onClick = { openBrowser() }) { Text("Open in browser") } },
            dismissButton = { TextButton(onClick = { dismissed = true }) { Text("Later") } }
        )
    }
}

@Composable
private fun UpdateBadge(error: Boolean = false) {
    val color = if (error) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
    val content = if (error) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = color,
        modifier = Modifier.size(52.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(if (error) "!" else "↑", style = MaterialTheme.typography.headlineSmall, color = content, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun VersionLine(current: String?, latest: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!current.isNullOrBlank()) {
            Text("v$current", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
            Text("→", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
        }
        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
            Text(
                "v$latest",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

/** Removes GitHub markup: [text](link) becomes text, bold markers, "by @user", "in <url>" and bare URLs. */
private fun cleanNote(raw: String): String =
    raw.replace(Regex("\\[([^\\]]+)\\]\\([^)]*\\)"), "$1")
        .replace("**", "").replace("__", "").replace("`", "")
        .replace(Regex("\\s+by @\\S+"), "")
        .replace(Regex("\\s+in https?://\\S+"), "")
        .replace(Regex("https?://\\S+"), "")
        .trim()

private data class NoteLine(val text: String, val heading: Boolean = false, val bullet: Boolean = false)

/** Turns release-note markdown into short lines: "#" headings become section labels, "- " items become bullets. */
private fun parseNotes(raw: String): List<NoteLine> {
    val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.contains("Full Changelog", ignoreCase = true) }
        .map { line ->
            when {
                line.startsWith("#") -> NoteLine(cleanNote(line.trimStart('#')), heading = true)
                line.startsWith("- ") || line.startsWith("* ") -> NoteLine(cleanNote(line.drop(2)), bullet = true)
                else -> NoteLine(cleanNote(line))
            }
        }.filter { it.text.isNotEmpty() }
    if (lines.isEmpty()) return listOf(NoteLine("Bug fixes and improvements."))
    return lines.take(40)
}

@Composable
private fun NotesBox(notes: List<NoteLine>) {
    Column {
        Text(
            "What's new",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .heightIn(max = 220.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                notes.forEachIndexed { i, line ->
                    when {
                        line.heading -> Text(
                            line.text,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = if (i == 0) 0.dp else 10.dp, bottom = 2.dp)
                        )
                        line.bullet -> Row(modifier = Modifier.padding(vertical = 2.dp)) {
                            Text(
                                "\u2022",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Text(line.text, style = MaterialTheme.typography.bodyMedium)
                        }
                        else -> Text(line.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

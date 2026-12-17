package com.shelfscout.ui.settings

import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.runtime.remember
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import com.shelfscout.data.local.pref.ScanSpeed
import com.shelfscout.data.local.pref.Sensitivity
import com.shelfscout.data.local.pref.ThemeMode
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shelfscout.ui.common.ScreenHeader

@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    val viewModel = viewModel<SettingsViewModel>()
    val cacheInfo by viewModel.cacheInfo.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "" }

    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenHeader("Settings")
        SettingsCard("Appearance", "Choose how ShelfScout looks.") {
            ChoiceRow(ThemeMode.values().toList(), settings.theme, { it.label }, viewModel::setTheme)
        }
        SettingsCard("Scan speed", "How often Live Scan looks at the camera. Battery saver uses less power and heat.") {
            ChoiceRow(ScanSpeed.values().toList(), settings.scanSpeed, { it.label }, viewModel::setScanSpeed)
        }
        SettingsCard("Match sensitivity", "Strict shows only very sure matches. Relaxed also shows weaker guesses.") {
            ChoiceRow(Sensitivity.values().toList(), settings.sensitivity, { it.label }, viewModel::setSensitivity)
        }
        SettingsCard("Scanning options", null) {
            Column {
                ToggleRow("Read tilted & upside-down books", "Checks every angle. Turn off for faster scans and better battery life.", settings.thoroughAngles, viewModel::setThoroughAngles)
                ToggleRow("Show possible matches", "Also list matches that are likely but not certain.", settings.showPossibleMatches, viewModel::setShowPossible)
                ToggleRow("Vibrate on new match", "A short buzz when Live Scan spots a new book.", settings.vibrateOnMatch, viewModel::setVibrate)
                ToggleRow("Mark found automatically", "Set a wishlist book to Found when it is a strong match.", settings.autoMarkFound, viewModel::setAutoMarkFound)
            }
        }
        SettingsCard("Music", "Study music streams from the internet. Nothing is downloaded or saved on your phone.") {
            ToggleRow("Stream on Wi-Fi only", "Save mobile data: music plays only on Wi-Fi or Ethernet. Off by default.", settings.musicWifiOnly, viewModel::setMusicWifiOnly)
        }
        SettingsCard("Storage", "Cached book covers: $cacheInfo") {
            OutlinedButton(onClick = { viewModel.clearCache() }) { Text("Clear cached covers") }
        }
        SettingsCard("Camera permission", "Needed for Live Scan and Photo Scan.") {
            OutlinedButton(onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                )
            }) { Text("Open app settings") }
        }
        SettingsCard(
            "About & privacy",
            "ShelfScout works offline. Your wishlist, scans and photos never leave your device. The only network use is searching Open Library and Google Books (for book details) and downloading cover images for books you add."
        ) {}
        SettingsCard("Version & updates", "ShelfScout v$version") {
            Column(Modifier.fillMaxWidth()) {
                when (val state = updateState) {
                    UpdateCheckState.Idle -> Unit
                    UpdateCheckState.Checking -> UpdateStatusText("Checking for updates…")
                    UpdateCheckState.UpToDate -> UpdateStatusText("You have the latest version.")
                    UpdateCheckState.Failed -> UpdateStatusText("Couldn't check for updates. Check your connection and try again.", error = true)
                    is UpdateCheckState.Available -> UpdateStatusText("Version ${state.version} is available.")
                }
                val available = updateState as? UpdateCheckState.Available
                if (available != null) {
                    Button(onClick = { viewModel.showAvailableUpdate(available.info) }) { Text("Show update") }
                } else {
                    val checking = updateState == UpdateCheckState.Checking
                    OutlinedButton(
                        onClick = { viewModel.checkForUpdates(version) },
                        enabled = !checking
                    ) { Text(if (checking) "Checking…" else "Check for updates") }
                }
            }
        }
        SettingsCard("Found a bug?", "Tell us what went wrong and what you were doing when it happened. Reports are tracked on GitHub.") {
            val ctx = LocalContext.current
            OutlinedButton(onClick = {
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/trilokmehta/ShelfScout/issues/new"))) }
            }) { Text("Report an issue on GitHub") }
        }
        CreditsCard()
    }
}

@Composable
private fun <T> ChoiceRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(label(o)) })
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun UpdateStatusText(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun SettingsCard(title: String, body: String?, action: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (body != null) {
                Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            }
            Row { action() }
        }
    }
}

@Composable
private fun CreditsCard() {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(20.dp), color = cs.surface, shadowElevation = 1.dp
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Credits", style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)

            // special thanks banner
            Surface(
                onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://erpli.com"))) } },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                shape = RoundedCornerShape(16.dp), color = androidx.compose.ui.graphics.Color.Transparent
            ) {
                Row(
                    Modifier.background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(cs.primaryContainer, cs.primary.copy(alpha = 0.55f))))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(44.dp).clip(androidx.compose.foundation.shape.CircleShape).background(cs.primary),
                        contentAlignment = Alignment.Center
                    ) { Icon(androidx.compose.material.icons.Icons.Filled.Favorite, null, tint = cs.onPrimary) }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text("SPECIAL THANKS", style = MaterialTheme.typography.labelSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = cs.onPrimaryContainer.copy(alpha = 0.75f), letterSpacing = 1.2.sp)
                        Text("Erpli.com", style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = cs.onPrimaryContainer)
                        Text("Powered by Erpli", style = MaterialTheme.typography.bodyMedium, color = cs.onPrimaryContainer.copy(alpha = 0.85f))
                    }
                    Icon(androidx.compose.material.icons.Icons.Filled.ArrowForward, null, tint = cs.onPrimaryContainer.copy(alpha = 0.8f))
                }
            }

            Spacer(Modifier.height(14.dp))
            listOf(
                "Book data & covers" to "Open Library, an Internet Archive project",
                "Extra descriptions" to "Google Books",
                "On-device recognition" to "Google ML Kit",
                "Camera" to "Android CameraX",
                "Interface" to "Jetpack Compose and Material 3"
            ).forEachIndexed { i, (k, v) ->
                if (i > 0) androidx.compose.material3.HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                Column(Modifier.padding(vertical = 9.dp)) {
                    Text(k, style = MaterialTheme.typography.labelMedium, color = cs.primary)
                    Text(v, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                }
            }
        }
    }
}

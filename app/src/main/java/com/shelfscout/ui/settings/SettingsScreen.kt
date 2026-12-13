package com.shelfscout.ui.settings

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
    val context = LocalContext.current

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
        run {
            val ctx = LocalContext.current
            val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
            SettingsCard("Version", "ShelfScout v$version") {}
        }
        SettingsCard(
            "Credits",
            "★ Special thanks to Erpli.com \u2014 powered by Erpli.\n" +
                "• Book data, covers and descriptions: Open Library (openlibrary.org), an Internet Archive project.\n" +
                "• Extra book descriptions when Open Library has none: Google Books.\n" +
                "• Text, barcode and image recognition: Google ML Kit, running on-device.\n" +
                "• Camera: Android CameraX. Interface: Jetpack Compose and Material 3.\n" +
                "• Illustrations and app design: ShelfScout."
        ) {}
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

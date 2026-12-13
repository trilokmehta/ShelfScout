package com.shelfscout.ui.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun ScanScreen(modifier: Modifier = Modifier) {
    val viewModel = viewModel<ScanViewModel>()
    var selected by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(Unit) { viewModel.refreshWishlist() }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        // Only the active mode is composed, so the camera is released when switching.
        if (selected == 0) LiveScannerScreen(Modifier.fillMaxSize()) else PhotoScannerScreen(Modifier.fillMaxSize())
        ScanModeSwitch(
            selected = selected,
            onSelect = { selected = it; viewModel.setMode(if (it == 0) ScanMode.Live else ScanMode.Photo) },
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp)
        )
        com.shelfscout.ui.common.SettingsGear(
            Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 4.dp, end = 12.dp), onDark = true
        )
    }
}



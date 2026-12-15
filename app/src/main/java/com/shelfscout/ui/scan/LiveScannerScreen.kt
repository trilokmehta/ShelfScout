package com.shelfscout.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shelfscout.di.ServiceLocator
import com.shelfscout.recognition.model.MatchResult
import com.shelfscout.theme.PossibleMatchAmber
import com.shelfscout.theme.StrongMatchGreen
import com.shelfscout.ui.common.EmptyState
import com.shelfscout.ui.scan.overlay.MatchOverlay
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun LiveScannerScreen(modifier: Modifier = Modifier) {
    val viewModel = viewModel<ScanViewModel>()
    val wishlistCount by viewModel.wishlistCount.collectAsStateWithLifecycle()
    val ownedIds by viewModel.ownedBookIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var torchOn by remember { mutableStateOf(false) }
    var analysing by remember { mutableStateOf(false) }
    var liveMatches by remember { mutableStateOf<List<MatchResult>>(emptyList()) }
    var shown by remember { mutableStateOf<List<MatchResult>>(emptyList()) }
    var sheetPx by remember { mutableStateOf(0) }
    var lastHit by remember { mutableStateOf(0L) }
    val busy = remember { AtomicBoolean(false) }
    val lastAnalysis = remember { java.util.concurrent.atomic.AtomicLong(0) }
    val executor = remember { Executors.newSingleThreadExecutor() }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasPermission = it }
    LaunchedEffect(Unit) { if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA) }
    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({ cameraProvider = future.get() }, ContextCompat.getMainExecutor(context))
        }
    }
    DisposableEffect(Unit) { onDispose { executor.shutdown(); cameraProvider?.unbindAll() } }

    LaunchedEffect(cameraProvider, previewView) {
        val provider = cameraProvider ?: return@LaunchedEffect
        val pv = previewView ?: return@LaunchedEffect
        val preview = Preview.Builder().build().also { it.setSurfaceProvider(pv.surfaceProvider) }
        // analyse a 1080p frame (the default is only 640x480) so books further away still have enough pixels
        val analysis = ImageAnalysis.Builder()
            .setResolutionSelector(
                androidx.camera.core.resolutionselector.ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        androidx.camera.core.resolutionselector.ResolutionStrategy(
                            android.util.Size(1920, 1080),
                            androidx.camera.core.resolutionselector.ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    ).build()
            )
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        analysis.setAnalyzer(executor) { imageProxy: ImageProxy ->
            val now = System.currentTimeMillis()
            if (now - lastAnalysis.get() < ServiceLocator.settings.value.scanSpeed.intervalMs || !busy.compareAndSet(false, true)) {
                imageProxy.close()
            } else {
                lastAnalysis.set(now)
                val rotation = imageProxy.imageInfo.rotationDegrees
                scope.launch {
                    analysing = true
                    try {
                        val found = viewModel.scanFrame(imageProxy, rotation)
                        if (found.isNotEmpty()) lastHit = System.currentTimeMillis()
                        if (found.isNotEmpty() || System.currentTimeMillis() - lastHit > 1800) liveMatches = found
                    } catch (_: Exception) {
                    } finally {
                        imageProxy.close(); busy.set(false); analysing = false
                    }
                }
            }
        }
        provider.unbindAll()
        camera = provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
    }
    LaunchedEffect(torchOn, camera) { camera?.cameraControl?.enableTorch(torchOn) }

    // keep the last highlight around while it fades out; buzz when a new book is spotted
    LaunchedEffect(liveMatches) { if (liveMatches.isNotEmpty()) shown = liveMatches }
    val seen = remember { mutableSetOf<Long>() }
    LaunchedEffect(liveMatches) {
        val fresh = liveMatches.filter { seen.add(it.bookId) }
        if (fresh.isNotEmpty() && ServiceLocator.settings.value.vibrateOnMatch) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    val overlayAlpha by animateFloatAsState(if (liveMatches.isNotEmpty()) 1f else 0f, tween(350), label = "alpha")

    if (!hasPermission) {
        Column(modifier.fillMaxSize().statusBarsPadding().padding(top = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            EmptyState(Icons.Filled.FlashOn, "Camera access needed", "Allow the camera to scan shelves for your wishlist books.")
            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
        }
        return
    }

    Box(modifier.fillMaxSize().pinchToZoom { camera }) {
        AndroidView(
            factory = { ctx -> PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } },
            modifier = Modifier.fillMaxSize(),
            update = { previewView = it }
        )
        val sheetHeight = with(androidx.compose.ui.platform.LocalDensity.current) { sheetPx.toDp() }
        if (liveMatches.isEmpty()) ScanGuide(Modifier.fillMaxSize(), active = wishlistCount > 0, bottomInset = sheetHeight)
        MatchOverlay(matches = shown, modifier = Modifier.fillMaxSize(), alpha = overlayAlpha)

        ScanTopBar(
            status = when {
                wishlistCount == 0 -> "Add books to your wishlist first"
                analysing -> "Scanning for $wishlistCount book${if (wishlistCount == 1) "" else "s"}…"
                else -> "Looking for $wishlistCount book${if (wishlistCount == 1) "" else "s"}"
            },
            dotColor = if (liveMatches.isNotEmpty()) StrongMatchGreen else PossibleMatchAmber,
            camera = camera,
            busy = analysing,
            torchOn = torchOn,
            onTorch = { torchOn = !torchOn },
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(top = 64.dp)
        )
        val session by viewModel.session.collectAsStateWithLifecycle()
        ResultSheet(
            matches = session,
            heading = "Found this scan (${session.size})",
            onClear = { viewModel.clearSession(); seen.clear() },
            coverFor = viewModel::coverFor,
            ownedIds = ownedIds,
            idleHint = if (wishlistCount == 0) "Your wishlist is empty, so there's nothing to look for yet."
            else "Aim at a cover, a spine or a barcode and hold steady.",
            modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { sheetPx = it.height }
        )
    }
}

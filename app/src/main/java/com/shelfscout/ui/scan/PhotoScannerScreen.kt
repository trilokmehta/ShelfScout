package com.shelfscout.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shelfscout.recognition.model.MatchResult
import com.shelfscout.ui.common.EmptyState
import com.shelfscout.ui.scan.overlay.MatchOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun PhotoScannerScreen(modifier: Modifier = Modifier) {
    val viewModel = viewModel<ScanViewModel>()
    val ownedIds by viewModel.ownedBookIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var camera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var processing by remember { mutableStateOf(false) }
    var resultBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var matches by remember { mutableStateOf<List<MatchResult>>(emptyList()) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasPermission = it }

    fun scan(bitmap: Bitmap) {
        torchOn = false // the photo is already taken: switch the flashlight off to save battery while scanning
        scope.launch {
            processing = true
            try {
                matches = viewModel.scanPhoto(bitmap)
            } catch (_: Exception) {
                matches = emptyList()
            } finally {
                resultBitmap = bitmap
                processing = false
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            torchOn = false
            scope.launch {
                processing = true
                val bmp = withContext(Dispatchers.IO) { decodeUri(context, uri) }
                if (bmp != null) scan(bmp) else processing = false
            }
        }
    }

    LaunchedEffect(Unit) { if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA) }
    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({ cameraProvider = future.get() }, ContextCompat.getMainExecutor(context))
        }
    }
    DisposableEffect(Unit) { onDispose { cameraProvider?.unbindAll() } }

    LaunchedEffect(cameraProvider, previewView, resultBitmap == null) {
        val provider = cameraProvider ?: return@LaunchedEffect
        val pv = previewView ?: return@LaunchedEffect
        if (resultBitmap != null) return@LaunchedEffect
        val preview = Preview.Builder().build().also { it.setSurfaceProvider(pv.surfaceProvider) }
        val capture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build()
        imageCapture = capture
        provider.unbindAll()
        camera = provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
    }
    LaunchedEffect(torchOn, camera) { camera?.cameraControl?.enableTorch(torchOn) }

    fun takePhoto() {
        val capture = imageCapture ?: return
        val dir = File(context.cacheDir, "scans").also { it.mkdirs() }
        val outFile = File(dir, "scan_${System.currentTimeMillis()}.jpg")
        processing = true
        capture.takePicture(
            ImageCapture.OutputFileOptions.Builder(outFile).build(),
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    scope.launch {
                        val bmp = withContext(Dispatchers.IO) { decodeFile(outFile) }
                        outFile.delete()
                        if (bmp != null) scan(bmp) else processing = false
                    }
                }

                override fun onError(exception: ImageCaptureException) { processing = false }
            }
        )
    }

    if (!hasPermission && resultBitmap == null) {
        Column(modifier.fillMaxSize().statusBarsPadding().padding(top = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            EmptyState(Icons.Filled.FlashOn, "Camera access needed", "Allow the camera, or pick a photo from your gallery instead.")
            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
            OutlinedButton(onClick = { galleryLauncher.launch("image/*") }, modifier = Modifier.padding(top = 8.dp)) { Text("Choose from gallery") }
        }
        return
    }

    Box(modifier.fillMaxSize().pinchToZoom { camera }) {
        val bmp = resultBitmap
        if (bmp != null) {
            Image(bitmap = bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            MatchOverlay(
                matches = matches,
                imageAspect = bmp.width.toFloat() / bmp.height,
                fill = false,
                modifier = Modifier.fillMaxSize()
            )
            ResultSheet(
                matches = matches,
                coverFor = viewModel::coverFor,
                ownedIds = ownedIds,
                idleHint = "No wishlist books found in this photo. Get closer, keep the cover or barcode in focus and well lit.",
                modifier = Modifier.align(Alignment.BottomCenter),
                footer = {
                    OutlinedButton(
                        onClick = { resultBitmap = null; matches = emptyList() },
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                        Text("  Scan another photo")
                    }
                }
            )
        } else {
            AndroidView(
                factory = { ctx -> PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } },
                modifier = Modifier.fillMaxSize(),
                update = { previewView = it }
            )
            ScanGuide(Modifier.fillMaxSize(), active = false)
            ScanTopBar(
                status = "Frame the shelf, cover or barcode",
                dotColor = com.shelfscout.theme.StrongMatchGreen,
                camera = camera,
                modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(top = 64.dp)
            )
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 28.dp, start = 32.dp, end = 32.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(Icons.Filled.Image, "Choose from gallery", { galleryLauncher.launch("image/*") })
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(78.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.35f))
                            .clickable(enabled = !processing) { takePhoto() },
                        contentAlignment = Alignment.Center
                    ) { Box(Modifier.size(60.dp).clip(CircleShape).background(Color.White)) }
                }
                if (camera?.cameraInfo?.hasFlashUnit() != false) {
                    GlassIconButton(
                        icon = if (torchOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                        description = "Flashlight",
                        onClick = { torchOn = !torchOn },
                        active = torchOn
                    )
                } else {
                    Box(Modifier.size(44.dp))
                }
            }
        }
        if (processing) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color.White)
                    Text("Reading covers, titles and barcodes…", color = Color.White, modifier = Modifier.padding(top = 14.dp))
                }
            }
        }
    }
}

private fun decodeFile(file: File): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleFor(bounds.outWidth, bounds.outHeight) }
    val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
    val orientation = ExifInterface(file.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    return applyExif(bmp, orientation)
}

private fun decodeUri(context: android.content.Context, uri: Uri): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleFor(bounds.outWidth, bounds.outHeight) }
    val bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
    val orientation = resolver.openInputStream(uri)?.use {
        ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    } ?: ExifInterface.ORIENTATION_NORMAL
    return applyExif(bmp, orientation)
}

private fun sampleFor(w: Int, h: Int, target: Int = 1600): Int {
    var s = 1
    while (maxOf(w, h) / (s * 2) >= target) s *= 2
    return s
}

private fun applyExif(bmp: Bitmap, orientation: Int): Bitmap {
    val m = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
        else -> return bmp
    }
    return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
}

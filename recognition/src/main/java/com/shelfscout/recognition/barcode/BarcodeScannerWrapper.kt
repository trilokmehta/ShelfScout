package com.shelfscout.recognition.barcode

import android.graphics.Bitmap
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.shelfscout.recognition.model.TextBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/** Reads EAN-13 / EAN-8 / UPC barcodes (ISBNs are EAN-13 starting 978 or 979). */
class BarcodeScannerWrapper {
    private val scanner: BarcodeScanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
            .build()
    )

    suspend fun scan(bitmap: Bitmap): List<TextBox> = withContext(Dispatchers.Default) {
        val barcodes = scanner.process(InputImage.fromBitmap(bitmap, 0)).await()
        val width = bitmap.width.toFloat()
        val height = bitmap.height.toFloat()
        barcodes.mapNotNull { barcode ->
            val value = barcode.rawValue ?: return@mapNotNull null
            val box = barcode.boundingBox
            TextBox(
                text = value,
                left = (box?.left ?: 0) / width,
                top = (box?.top ?: 0) / height,
                right = (box?.right ?: 0) / width,
                bottom = (box?.bottom ?: 0) / height
            )
        }
    }
}

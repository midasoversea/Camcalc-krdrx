package com.krdrx.camcalc.data

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.krdrx.camcalc.domain.NumberExtractor
import com.krdrx.camcalc.domain.ScannedItem
import kotlinx.coroutines.tasks.await

class ReceiptScannerProcessor {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun scanBitmap(croppedBitmap: Bitmap): Result<List<ScannedItem>> {
        return try {
            val image = InputImage.fromBitmap(croppedBitmap, 0)
            val visionText = recognizer.process(image).await()
            val items = NumberExtractor.extractFromMlKitText(visionText)
            Result.success(items)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun close() {
        recognizer.close()
    }
}

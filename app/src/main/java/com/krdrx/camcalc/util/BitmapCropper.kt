package com.krdrx.camcalc.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.RectF
import androidx.camera.core.ImageProxy
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object BitmapCropper {

    fun cropToGuideBox(
        imageProxy: ImageProxy,
        previewWidth: Float,
        previewHeight: Float,
        guideBoxInPreview: RectF
    ): Bitmap {
        val rawBitmap = imageProxy.toBitmap()
        val rotationDegrees = imageProxy.imageInfo.rotationDegrees

        val uprightBitmap = if (rotationDegrees != 0) {
            val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            Bitmap.createBitmap(
                rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true
            ).also {
                if (it != rawBitmap) rawBitmap.recycle()
            }
        } else {
            rawBitmap
        }

        val bmpW = uprightBitmap.width.toFloat()
        val bmpH = uprightBitmap.height.toFloat()

        val scale = max(previewWidth / bmpW, previewHeight / bmpH)
        val scaledBmpW = bmpW * scale
        val scaledBmpH = bmpH * scale

        val dx = (scaledBmpW - previewWidth) / 2f
        val dy = (scaledBmpH - previewHeight) / 2f

        val cropLeft = ((guideBoxInPreview.left + dx) / scale).roundToInt()
            .coerceIn(0, uprightBitmap.width - 1)
        val cropTop = ((guideBoxInPreview.top + dy) / scale).roundToInt()
            .coerceIn(0, uprightBitmap.height - 1)
        val cropRight = ((guideBoxInPreview.right + dx) / scale).roundToInt()
            .coerceIn(cropLeft + 1, uprightBitmap.width)
        val cropBottom = ((guideBoxInPreview.bottom + dy) / scale).roundToInt()
            .coerceIn(cropTop + 1, uprightBitmap.height)

        val cropWidth = (cropRight - cropLeft).coerceAtLeast(1)
        val cropHeight = (cropBottom - cropTop).coerceAtLeast(1)

        val cropped = Bitmap.createBitmap(
            uprightBitmap,
            cropLeft,
            cropTop,
            cropWidth,
            cropHeight
        )

        if (cropped != uprightBitmap) {
            uprightBitmap.recycle()
        }

        val binarized = preprocessHandwriting(cropped)
        if (binarized != cropped) {
            cropped.recycle()
        }

        return addQuietZonePadding(binarized, paddingPx = 40)
    }

    /**
     * Pipeline khusus tulisan tangan:
     * 1. Skalakan lebar optimal (~900px) agar kecepatan tinggi & ketebalan goresan seragam.
     * 2. Integral Image Adaptive Thresholding untuk menghapus bayangan kertas.
     * 3. Penebalan tinta (1px dilation) agar lengkungan angka tulisan tangan tidak putus.
     */
    private fun preprocessHandwriting(src: Bitmap): Bitmap {
        val targetWidth = 900
        val working = if (src.width > targetWidth) {
            val ratio = targetWidth.toFloat() / src.width.toFloat()
            val targetHeight = (src.height * ratio).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(src, targetWidth, targetHeight, true)
        } else {
            src
        }

        val w = working.width
        val h = working.height
        val pixels = IntArray(w * h)
        working.getPixels(pixels, 0, w, 0, 0, w, h)

        if (working != src) {
            working.recycle()
        }

        // Konversi ke luminance (0..255) & bangun Integral Image
        val gray = IntArray(w * h)
        val integral = LongArray((w + 1) * (h + 1))

        for (y in 0 until h) {
            var rowSum = 0L
            for (x in 0 until w) {
                val p = pixels[y * w + x]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                val lum = (r * 77 + g * 150 + b * 29) shr 8
                gray[y * w + x] = lum
                rowSum += lum
                integral[(y + 1) * (w + 1) + (x + 1)] =
                    integral[y * (w + 1) + (x + 1)] + rowSum
            }
        }

        // Adaptive Thresholding (jendela lokal ~1/12 lebar gambar, sensitivitas 14%)
        val radius = max(12, w / 24)
        val thresholdFactor = 0.86f
        val binary = BooleanArray(w * h) // true = tinta hitam, false = kertas putih

        for (y in 0 until h) {
            val y1 = max(0, y - radius)
            val y2 = min(h - 1, y + radius)
            for (x in 0 until w) {
                val x1 = max(0, x - radius)
                val x2 = min(w - 1, x + radius)
                val count = (x2 - x1 + 1) * (y2 - y1 + 1)

                val sum = integral[(y2 + 1) * (w + 1) + (x2 + 1)] -
                    integral[y1 * (w + 1) + (x2 + 1)] -
                    integral[(y2 + 1) * (w + 1) + x1] +
                    integral[y1 * (w + 1) + x1]

                val localMean = sum.toFloat() / count
                binary[y * w + x] = gray[y * w + x] < (localMean * thresholdFactor)
            }
        }

        // Penebalan tinta ringan (dilate piksel hitam 4-tetangga) agar goresan tipis menyambung
        val outPixels = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                val isInk = binary[idx] ||
                    (x > 0 && binary[idx - 1]) ||
                    (x < w - 1 && binary[idx + 1]) ||
                    (y > 0 && binary[idx - w]) ||
                    (y < h - 1 && binary[idx + w])

                outPixels[idx] = if (isInk) Color.BLACK else Color.WHITE
            }
        }

        val outBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        outBitmap.setPixels(outPixels, 0, w, 0, 0, w, h)
        return outBitmap
    }

    /**
     * Menambahkan margin putih bersih di keempat sisi gambar agar baris angka
     * yang dekat dengan garis kotak pemandu tetap memiliki ruang baca (quiet zone).
     */
    private fun addQuietZonePadding(src: Bitmap, paddingPx: Int): Bitmap {
        val padded = Bitmap.createBitmap(
            src.width + paddingPx * 2,
            src.height + paddingPx * 2,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(padded)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(src, paddingPx.toFloat(), paddingPx.toFloat(), null)
        src.recycle()
        return padded
    }
}

package com.krdrx.camcalc.util

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import androidx.camera.core.ImageProxy
import kotlin.math.max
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

        return cropped
    }
}

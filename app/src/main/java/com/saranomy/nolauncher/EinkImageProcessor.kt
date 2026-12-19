// molauncher contributors: added Kaleido 3 R3 luminance-only enhancement & monochrome E-Ink bitmap processor, 2026-12-19. SPDX-License-Identifier: AGPL-3.0-or-later
package com.saranomy.nolauncher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import kotlin.math.roundToInt

object EinkImageProcessor {
    /**
     * Applies the Kaleido 3 R3 recipe to an ARGB pixel buffer in-place:
     * contrast 1.20, brightness 0.985, and luminance-only 1.8x sharpening.
     * Cb/Cr chroma channels remain untouched and Y=0 black stays 0 (zero black-level lift).
     */
    fun applyKaleido3R3Pixels(
        pixels: IntArray,
        width: Int,
        height: Int,
        contrast: Float = 1.20f,
        brightness: Float = 0.985f,
        lumaSharpen: Float = 1.8f
    ) {
        val count = width * height
        if (count <= 0 || pixels.size < count) return

        val yArr = FloatArray(count)
        val cbArr = FloatArray(count)
        val crArr = FloatArray(count)
        val wasPureBlack = BooleanArray(count)

        var ySum = 0.0
        for (i in 0 until count) {
            val c = pixels[i]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val y = 0.299f * r + 0.587f * g + 0.114f * b
            val cb = 128f - 0.168736f * r - 0.331264f * g + 0.5f * b
            val cr = 128f + 0.5f * r - 0.418688f * g - 0.081312f * b
            yArr[i] = y
            cbArr[i] = cb
            crArr[i] = cr
            if (r == 0 && g == 0 && b == 0) wasPureBlack[i] = true
            ySum += y
        }

        val meanY = (ySum / count).toFloat()
        val tonedY = FloatArray(count)
        for (i in 0 until count) {
            if (wasPureBlack[i]) {
                tonedY[i] = 0f
                continue
            }
            val contrasted = (meanY + contrast * (yArr[i] - meanY)).coerceIn(0f, 255f)
            tonedY[i] = (contrasted * brightness).coerceIn(0f, 255f)
        }

        // 3x3 SMOOTH kernel matching Pillow ImageFilter.SMOOTH: [1,1,1; 1,5,1; 1,1,1] / 13
        for (row in 0 until height) {
            val rPrev = (row - 1).coerceAtLeast(0)
            val rNext = (row + 1).coerceAtMost(height - 1)
            val rowOff = row * width
            val prevOff = rPrev * width
            val nextOff = rNext * width
            for (col in 0 until width) {
                val idx = rowOff + col
                if (wasPureBlack[idx]) {
                    pixels[idx] = -0x1000000
                    continue
                }
                val cPrev = (col - 1).coerceAtLeast(0)
                val cNext = (col + 1).coerceAtMost(width - 1)
                val smooth = (
                    tonedY[prevOff + cPrev] + tonedY[prevOff + col] + tonedY[prevOff + cNext] +
                        tonedY[rowOff + cPrev] + 5f * tonedY[idx] + tonedY[rowOff + cNext] +
                        tonedY[nextOff + cPrev] + tonedY[nextOff + col] + tonedY[nextOff + cNext]
                    ) / 13f
                val finalY = (smooth + lumaSharpen * (tonedY[idx] - smooth)).coerceIn(0f, 255f)
                val cb = cbArr[idx] - 128f
                val cr = crArr[idx] - 128f
                val r = (finalY + 1.402f * cr).roundToInt().coerceIn(0, 255)
                val g = (finalY - 0.344136f * cb - 0.714136f * cr).roundToInt().coerceIn(0, 255)
                val b = (finalY + 1.772f * cb).roundToInt().coerceIn(0, 255)
                val alpha = pixels[idx] and -0x1000000
                pixels[idx] = alpha or (r shl 16) or (g shl 8) or b
            }
        }
    }

    fun applyKaleido3R3(bitmap: Bitmap): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val mutable = if (bitmap.isMutable && bitmap.config == Bitmap.Config.ARGB_8888) {
            bitmap
        } else {
            bitmap.copy(Bitmap.Config.ARGB_8888, true)
        }
        val pixels = IntArray(w * h)
        mutable.getPixels(pixels, 0, w, 0, 0, w, h)
        applyKaleido3R3Pixels(pixels, w, h)
        mutable.setPixels(pixels, 0, w, 0, 0, w, h)
        return mutable
    }

    fun toGrayscaleBitmap(bitmap: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
        }
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return out
    }
}

package io.github.trick0xc.liquidpanel

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader

object Backdrop {
    private const val NIGHT_MAX = 0.28f
    private const val DAY_MIN = 0.72f

    var sharp: BitmapShader? = null
    var mid: BitmapShader? = null
    var soft: BitmapShader? = null
    var mul = 1f
    var add = 0f
    var generation = 0

    fun set(bitmap: Bitmap, width: Int, height: Int) {
        sharp = shader(bitmap, width, height)
        generation++
    }

    fun clear() {
        sharp = null
        mid = null
        soft = null
        generation++
    }

    fun shader(bitmap: Bitmap, width: Int, height: Int) =
        BitmapShader(bitmap, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR
            setLocalMatrix(Matrix().apply { setScale(width / bitmap.width.toFloat(), height / bitmap.height.toFloat()) })
        }

    fun tone(luminance: Float, night: Boolean, dim: Int) {
        val wanted = 0.6f * dim / 100f
        if (night) {
            mul = minOf(1f - wanted, NIGHT_MAX / luminance.coerceAtLeast(0.001f))
            add = 0f
        } else {
            add = maxOf(if (luminance >= DAY_MIN) 0f else (DAY_MIN - luminance) / (1f - luminance), wanted)
            mul = 1f - add
        }
    }

    fun luminance(bitmap: Bitmap): Float {
        val pixels = IntArray(18 * 40)
        Bitmap.createScaledBitmap(bitmap, 18, 40, true).getPixels(pixels, 0, 18, 0, 0, 18, 40)
        var sum = 0f
        for (c in pixels) sum += 0.2126f * (c shr 16 and 255) + 0.7152f * (c shr 8 and 255) + 0.0722f * (c and 255)
        return sum / pixels.size / 255f
    }

    fun toned(source: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val o = add * 255f
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        paint.colorFilter = ColorMatrixColorFilter(
            ColorMatrix(floatArrayOf(mul, 0f, 0f, 0f, o, 0f, mul, 0f, 0f, o, 0f, 0f, mul, 0f, o, 0f, 0f, 0f, 1f, 0f))
        )
        Canvas(out).drawBitmap(source, 0f, 0f, paint)
        return out
    }
}

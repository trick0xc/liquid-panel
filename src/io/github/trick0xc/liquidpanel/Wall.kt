package io.github.trick0xc.liquidpanel

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.Log

@Suppress("DEPRECATION")
object Wall {
    private var key: String? = null
    var real = false
        private set

    fun ensure(context: Context) {
        try {
            val manager = WallpaperManager.getInstance(context)
            val real = Point().also { context.display!!.getRealSize(it) }
            val now = "${manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)}:${real.x}x${real.y}"
            if (now == key) return
            val own = try {
                (manager.drawable as? BitmapDrawable)?.bitmap
            } catch (t: Throwable) {
                Log.i(TAG, "${context.packageName}: ${t.message}")
                null
            }
            this.real = own != null
            var source = own ?: sample(real.x / 2, real.y / 2)
            if (source.config == Bitmap.Config.HARDWARE) source = source.copy(Bitmap.Config.ARGB_8888, false)
            val k = (if (real.x > real.y) 960f else 540f) / real.x
            fun scaled(f: Float) = fit(source, Math.round(real.x * k * f), Math.round(real.y * k * f))
            Backdrop.soft = Backdrop.shader(blur(scaled(0.4f), 6), real.x, real.y)
            Backdrop.mid = Backdrop.shader(blur(scaled(0.5f), 2), real.x, real.y)
            Backdrop.set(scaled(1f), real.x, real.y)
            key = now
        } catch (t: Throwable) {
            Log.e(TAG, "wallpaper", t)
        }
    }

    private fun sample(w: Int, h: Int): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), 0xFF0B1F16.toInt(), 0xFF101820.toInt(), Shader.TileMode.CLAMP)
        canvas.drawPaint(paint)
        val colors = intArrayOf(0xFF2BD576.toInt(), 0xFF1E8F6A.toInt(), 0xFF39A0FF.toInt())
        for (i in 0 until 9) {
            val x = (i * 211 % w).toFloat()
            val y = (i * 0.12f + 0.03f) * h
            val r = w * (0.18f + 0.05f * (i % 4))
            paint.shader = RadialGradient(x, y, r, colors[i % 3] and 0xFFFFFF or (0x99 shl 24), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            canvas.drawCircle(x, y, r, paint)
        }
        return out
    }

    private fun fit(source: Bitmap, w: Int, h: Int): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val s = maxOf(w / source.width.toFloat(), h / source.height.toFloat())
        val x = (source.width - w / s) / 2f
        val y = (source.height - h / s) / 2f
        val from = Rect(Math.round(x), Math.round(y), Math.round(x + w / s), Math.round(y + h / s))
        Canvas(out).drawBitmap(source, from, RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun blur(bitmap: Bitmap, radius: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val a = IntArray(w * h)
        val b = IntArray(w * h)
        bitmap.getPixels(a, 0, w, 0, 0, w, h)
        repeat(3) {
            pass(a, b, w, h, radius)
            pass(b, a, h, w, radius)
        }
        bitmap.setPixels(a, 0, w, 0, 0, w, h)
        return bitmap
    }

    private fun pass(source: IntArray, out: IntArray, w: Int, h: Int, radius: Int) {
        val n = 2 * radius + 1
        for (y in 0 until h) {
            val row = y * w
            var r = 0
            var g = 0
            var b = 0
            for (i in -radius..radius) {
                val c = source[row + i.coerceIn(0, w - 1)]
                r += c shr 16 and 255
                g += c shr 8 and 255
                b += c and 255
            }
            for (x in 0 until w) {
                out[x * h + y] = 0xFF shl 24 or (r / n shl 16) or (g / n shl 8) or (b / n)
                val p = source[row + minOf(w - 1, x + radius + 1)]
                val m = source[row + maxOf(0, x - radius)]
                r += (p shr 16 and 255) - (m shr 16 and 255)
                g += (p shr 8 and 255) - (m shr 8 and 255)
                b += (p and 255) - (m and 255)
            }
        }
    }

    class Fill(mul: Float) : Drawable() {
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        private val at = IntArray(2)

        init {
            paint.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setScale(mul, mul, mul, 1f) })
        }

        override fun draw(canvas: Canvas) {
            at.fill(0)
            host()?.getLocationOnScreen(at)
            paint.shader = Backdrop.mid
            if (Backdrop.mid == null) paint.color = 0xFF101211.toInt()
            val x = at[0].toFloat()
            val y = at[1].toFloat()
            canvas.save()
            canvas.translate(-x, -y)
            canvas.drawRect(bounds.left + x, bounds.top + y, bounds.right + x, bounds.bottom + y, paint)
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {
            paint.alpha = alpha
        }

        override fun setColorFilter(filter: ColorFilter?) = Unit

        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.OPAQUE
    }
}

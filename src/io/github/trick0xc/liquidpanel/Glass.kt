package io.github.trick0xc.liquidpanel

import android.content.res.ColorStateList
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RuntimeShader
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.widget.ProgressBar
import java.util.Collections
import java.util.WeakHashMap

class Glass(
    private val size: Int,
    radius: Float,
    private var tint: Int,
    private val frosted: Boolean = false,
    private val local: BitmapShader? = null
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val at = IntArray(2)
    private var drawnX = 0
    private var drawnY = 0
    private var drawnGeneration = -1
    private var drawnAt = 0L
    var bottomRadius = -1f
    var topRadius = radius

    init {
        all.add(this)
    }

    private fun locate(view: View) {
        view.getLocationOnScreen(at)
        at[0] += bounds.left
        at[1] += bounds.top
        if (view is ProgressBar) {
            at[0] += view.paddingLeft
            at[1] += view.paddingTop
        }
    }

    private fun refresh() {
        val view = host() ?: return
        if (!view.isShown) return
        locate(view)
        if (drawnGeneration != Backdrop.generation) view.invalidate()
        else if (at[0] != drawnX || at[1] != drawnY) {
            if (SystemClock.uptimeMillis() - drawnAt >= 12) view.invalidate() else view.rootView.postInvalidateOnAnimation()
        }
    }

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0 || h <= 0) return
        val short = minOf(w, h)
        val r = if (topRadius < 0) short / 2f else minOf(topRadius, short / 2f)
        val below = if (bottomRadius < 0) r else minOf(bottomRadius, short / 2f)
        val view = host()
        val source = local ?: if (frosted) Backdrop.soft ?: Backdrop.sharp else Backdrop.sharp
        if (!broken && source != null && view != null && canvas.isHardwareAccelerated) {
            try {
                if (local == null) {
                    track(view)
                    locate(view)
                }
                drawnAt = SystemClock.uptimeMillis()
                drawnX = at[0]
                drawnY = at[1]
                drawnGeneration = Backdrop.generation
                val s = shared ?: RuntimeShader(AGSL).also { shared = it }
                s.setInputShader("bg", source)
                s.setFloatUniform("size", w, h)
                s.setFloatUniform("origin", at[0].toFloat(), at[1].toFloat())
                s.setFloatUniform("radius", r, below)
                s.setFloatUniform("bevel", minOf(short * 0.38f, 60f))
                s.setFloatUniform("refr", minOf(short * 0.75f, 95f) * Cfg.refraction / 100f)
                s.setFloatUniform("tone", Backdrop.mul, Backdrop.add)
                s.setColorUniform("tint", tint)
                paint.shader = s
                val save = canvas.save()
                canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
                canvas.drawRect(0f, 0f, w, h, paint)
                canvas.restoreToCount(save)
                return
            } catch (t: Throwable) {
                broken = true
                Log.e(TAG, "shader", t)
            }
        }
        val alpha = paint.alpha
        paint.shader = null
        paint.color = tint
        paint.alpha = Color.alpha(tint) * alpha / 255
        canvas.drawRoundRect(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat(), r, r, paint)
        paint.color = Color.BLACK
        paint.alpha = alpha
    }

    override fun setTintList(list: ColorStateList?) {
        val c = if (list == null) 0 else glassTint(list.defaultColor)
        if (c != tint) {
            tint = c
            invalidateSelf()
        }
    }

    override fun setAlpha(alpha: Int) {
        if (paint.alpha != alpha) {
            paint.alpha = alpha
            invalidateSelf()
        }
    }

    override fun getAlpha() = paint.alpha

    override fun setColorFilter(filter: ColorFilter?) {
        paint.colorFilter = filter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
    override fun getIntrinsicWidth() = size
    override fun getIntrinsicHeight() = size

    companion object {
        private val all: MutableSet<Glass> = Collections.newSetFromMap(WeakHashMap())
        private val roots: MutableSet<View> = Collections.newSetFromMap(WeakHashMap())
        private var shared: RuntimeShader? = null
        private var broken = false

        fun glassTint(color: Int): Int {
            val a = Color.alpha(color)
            val alpha = if (a == 255) 150 else Math.round(a * 0.6f)
            return color and 0xFFFFFF or (alpha shl 24)
        }

        private fun track(view: View) {
            val root = view.rootView
            if (!view.isAttachedToWindow || !roots.add(root)) return
            root.viewTreeObserver.addOnPreDrawListener {
                try {
                    all.toList().forEach { it?.refresh() }
                } catch (t: Throwable) {
                    Log.e(TAG, "predraw", t)
                }
                true
            }
        }

        private const val AGSL = """
uniform shader bg;
uniform float2 size;
uniform float2 origin;
uniform float2 radius;
uniform float bevel;
uniform float refr;
uniform float2 tone;
layout(color) uniform half4 tint;
float sd(float2 p, float2 b, float2 e) {
  float r = p.y < 0.0 ? e.x : e.y;
  float2 q = abs(p) - b + r;
  return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - r;
}
half4 main(float2 p) {
  float2 c = size * 0.5;
  float2 q = p - c;
  float2 b = c - 0.5;
  float d = sd(q, b, radius);
  float a = clamp(0.5 - d, 0.0, 1.0);
  if (a <= 0.0) return half4(0.0);
  if (d < -bevel) {
    float3 core = float3(bg.eval(p + origin - q * 0.05).rgb);
    float w = dot(core, float3(0.2126, 0.7152, 0.0722));
    core = mix(float3(w), core, 1.30) * tone.x + tone.y;
    return half4(half3(clamp(mix(core, float3(tint.rgb), float(tint.a)), 0.0, 1.0)), 1.0);
  }
  float2 g = float2(sd(q + float2(1.0, 0.0), b, radius) - sd(q - float2(1.0, 0.0), b, radius),
                    sd(q + float2(0.0, 1.0), b, radius) - sd(q - float2(0.0, 1.0), b, radius));
  float2 n = g / max(length(g), 0.0001);
  float t = clamp(1.0 + d / bevel, 0.0, 1.0);
  float k = 1.0 - sqrt(max(0.0, 1.0 - t * t));
  float2 s = p + origin - q * 0.05;
  float2 o = -n * k * refr;
  float3 col = float3(float(bg.eval(s + o * 1.10).r), float(bg.eval(s + o).g), float(bg.eval(s + o * 0.90).b));
  float l = dot(col, float3(0.2126, 0.7152, 0.0722));
  col = mix(float3(l), col, 1.30) * tone.x + tone.y;
  col = mix(col, float3(tint.rgb), float(tint.a));
  float ld = dot(n, float2(-0.6, -0.8));
  float rim = 1.0 - smoothstep(0.0, 2.4, abs(d + 1.4));
  col += rim * (0.12 + 0.50 * ld * ld);
  col += k * 0.10 * (0.5 + 0.5 * ld);
  return half4(half3(clamp(col, 0.0, 1.0)) * half(a), half(a));
}
"""
    }
}

const val TAG = "LiquidPanel"

fun Drawable.host(): View? {
    var c = callback
    while (c is Drawable) c = c.callback
    return c as? View
}

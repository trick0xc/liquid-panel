package io.github.trick0xc.liquidpanel

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView

object StatusHook {
    private const val UI = "com.android.systemui"

    fun install(loader: ClassLoader) {
        step("bateria") { battery(loader.find("$UI.battery.BatteryMeterView")) }
        step("wifi") { tint(loader.find("$UI.statusbar.StatusBarWifiView"), "mWifiIcon", "mWifiActivity") }
        step("sinal") { tint(loader.find("$UI.statusbar.StatusBarMobileView"), "mMobile", "mDataActivity", "mMobileType") }
    }

    fun accent(context: Context, onDark: Boolean) =
        context.getColor(if (onDark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600)

    private fun tint(c: Class<*>, vararg fields: String) {
        val h = after { p ->
            for (name in fields) {
                val view = p.thisObject.field<ImageView?>(name) ?: continue
                val now = view.imageTintList?.defaultColor ?: continue
                val color = accent(view.context, Color.luminance(now) > 0.4f)
                view.imageTintList = ColorStateList.valueOf(color and 0xFFFFFF or (now and -0x1000000))
            }
        }
        c.hook("onDarkChanged", h)
        c.hook("setStaticDrawableColor", h)
    }

    private fun battery(c: Class<*>) {
        c.hookNew(after {
            val icon = it.thisObject.field<ImageView?>("mBatteryIconView") ?: return@after
            if (icon.drawable is Ring) return@after
            val original = it.thisObject.field<Drawable>("mSamsungDrawable")
            val ring = Ring(icon.context, original)
            icon.setImageDrawable(ring)
            original.callback = ring
            resize(it.thisObject, icon)
        })
        c.hook("scaleBatteryMeterViews", after { resize(it.thisObject, it.thisObject.field("mBatteryIconView")) })
        c.hook("updateShowPercent", after { it.thisObject.field<View?>("mBatteryPercentView")?.visibility = View.GONE })
    }

    private fun resize(meter: Any, icon: ImageView) {
        if (icon.drawable !is Ring) return
        val ratio = meter.field<Float>("mIconRatio").let { if (it > 0) it else 1f }
        val params = icon.layoutParams as ViewGroup.MarginLayoutParams
        params.width = Math.round(18 * icon.resources.displayMetrics.density * ratio)
        params.height = params.width
        params.bottomMargin = 0
        icon.layoutParams = params
    }

    private class Ring(private val context: Context, private val original: Drawable) : Drawable(), Drawable.Callback {
        private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        private val bolt = Path()
        private var opacity = 255

        override fun draw(canvas: Canvas) {
            var level = 0
            var charging = false
            var onDark = true
            try {
                val state = original.field<Any>("batteryState")
                level = state.call<Int>("getLevel").coerceIn(0, 100)
                charging = state.call<Boolean>("getPluggedIn") && state.call<Boolean>("getCharging")
                onDark = original.field<Float>("darkIntensity") < 0.5f
            } catch (t: Throwable) {
                Log.e(TAG, "battery", t)
            }
            val s = minOf(bounds.width(), bounds.height()).toFloat()
            val w = s * 0.095f
            val r = (s - w) / 2f - 0.5f
            val x = bounds.exactCenterX()
            val y = bounds.exactCenterY()
            val ink = if (onDark) Color.WHITE else 0xFF1B1D1C.toInt()
            arc.strokeWidth = w
            arc.color = ink
            arc.alpha = 70 * opacity / 255
            canvas.drawCircle(x, y, r, arc)
            arc.color = if (level <= 15 && !charging) 0xFFFF5A5A.toInt() else accent(context, onDark)
            arc.alpha = opacity
            if (level > 0) canvas.drawArc(x - r, y - r, x + r, y + r, -90f, level * 3.6f, false, arc)
            text.color = ink
            text.alpha = opacity
            if (charging) {
                val h = s * 0.56f
                bolt.reset()
                bolt.moveTo(x + 0.12f * h, y - 0.5f * h)
                bolt.lineTo(x - 0.32f * h, y + 0.08f * h)
                bolt.lineTo(x - 0.02f * h, y + 0.08f * h)
                bolt.lineTo(x - 0.12f * h, y + 0.5f * h)
                bolt.lineTo(x + 0.32f * h, y - 0.08f * h)
                bolt.lineTo(x + 0.02f * h, y - 0.08f * h)
                bolt.close()
                canvas.drawPath(bolt, text)
            } else {
                text.textSize = s * if (level == 100) 0.37f else 0.48f
                canvas.drawText(level.toString(), x, y - (text.ascent() + text.descent()) / 2f, text)
            }
        }

        override fun invalidateDrawable(who: Drawable) = invalidateSelf()
        override fun scheduleDrawable(who: Drawable, what: Runnable, at: Long) = scheduleSelf(what, at)
        override fun unscheduleDrawable(who: Drawable, what: Runnable) = unscheduleSelf(what)

        override fun setAlpha(alpha: Int) {
            opacity = alpha
            invalidateSelf()
        }

        override fun setColorFilter(filter: ColorFilter?) = Unit

        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
}

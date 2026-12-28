package io.github.trick0xc.liquidpanel

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.TextView
import java.util.Calendar
import java.util.Collections
import java.util.WeakHashMap

object ClockHook {
    private val time = Regex("\\d{1,2}:\\d{2}(:\\d{2})?")
    private val clocks: MutableSet<TextView> = Collections.newSetFromMap(WeakHashMap())
    private val main = Handler(Looper.getMainLooper())
    private val ticker = Runnable { tick() }
    private var watching = false

    fun install(loader: ClassLoader) = step("relógio") {
        loader.find("com.android.systemui.statusbar.policy.QSClockIndicatorView").hook("notifyTimeChanged", after {
            val view = it.thisObject as TextView
            if (clocks.add(view)) watch(view.context.applicationContext)
            update(view)
            tick()
        })
    }

    private fun watch(context: Context) {
        Hook.readPrefs()
        if (watching) return
        watching = true
        context.contentResolver.registerContentObserver(Settings.Secure.getUriFor(Cfg.REVISION), false, object : ContentObserver(main) {
            override fun onChange(self: Boolean) {
                Hook.readPrefs()
                clocks.toList().forEach(::update)
                tick()
            }
        })
        context.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) = tick()
        }, IntentFilter(Intent.ACTION_SCREEN_ON))
    }

    private fun tick() {
        main.removeCallbacks(ticker)
        if (!Cfg.seconds) return
        val live = clocks.filter { it.isAttachedToWindow }
        live.filter { it.isShown }.forEach(::update)
        val power = live.firstOrNull()?.context?.getSystemService(PowerManager::class.java) ?: return
        if (power.isInteractive) main.postDelayed(ticker, 1000 - System.currentTimeMillis() % 1000)
    }

    private fun update(view: TextView) {
        val text = view.text.toString()
        time.find(text)?.let {
            val pattern = (if (DateFormat.is24HourFormat(view.context)) "HH:mm" else "h:mm") + if (Cfg.seconds) ":ss" else ""
            val now = text.replaceRange(it.range, DateFormat.format(pattern, Calendar.getInstance()))
            if (now.toString() != text) view.text = now
        }
        view.fontFeatureSettings = if (Cfg.seconds) "tnum" else null
        val pill = view.background as? Pill
        if (Cfg.circle) {
            val side = Math.round(8 * view.resources.displayMetrics.density)
            if (pill == null) view.background = Pill(view)
            if (view.paddingStart != side) view.setPaddingRelative(side, view.paddingTop, side, view.paddingBottom)
            view.background.invalidateSelf()
        } else if (pill != null) {
            view.background = null
            view.setPaddingRelative(0, view.paddingTop, 0, view.paddingBottom)
        }
    }

    private class Pill(private val clock: TextView) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val outline = Path()
        private val part = Path()
        private val measure = PathMeasure()

        override fun draw(canvas: Canvas) {
            val w = 1.7f * clock.resources.displayMetrics.density
            val h = minOf(bounds.height().toFloat(), clock.textSize * 1.5f)
            val y = bounds.exactCenterY()
            val l = bounds.left + w / 2
            val r = bounds.right - w / 2
            val t = y - h / 2 + w / 2
            val b = y + h / 2 - w / 2
            val k = (b - t) / 2
            outline.reset()
            outline.moveTo((l + r) / 2, t)
            outline.lineTo(r - k, t)
            outline.arcTo(r - 2 * k, t, r, b, -90f, 180f, false)
            outline.lineTo(l + k, b)
            outline.arcTo(l, t, l + 2 * k, b, 90f, 180f, false)
            outline.close()
            val ink = clock.currentTextColor and 0xFFFFFF
            paint.style = Paint.Style.FILL
            paint.color = ink or 0x14000000
            canvas.drawPath(outline, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = w
            paint.color = ink or 0x46000000
            canvas.drawPath(outline, paint)
            paint.color = StatusHook.accent(clock.context, Color.luminance(ink or -0x1000000) > 0.4f)
            if (!Cfg.seconds) {
                canvas.drawPath(outline, paint)
                return
            }
            measure.setPath(outline, false)
            part.reset()
            val s = Calendar.getInstance().get(Calendar.SECOND).let { if (it == 0) 60 else it }
            measure.getSegment(0f, measure.length * s / 60f, part, true)
            canvas.drawPath(part, paint)
        }

        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(filter: ColorFilter?) = Unit

        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
}

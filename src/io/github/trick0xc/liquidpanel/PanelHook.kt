package io.github.trick0xc.liquidpanel

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Point
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.RoundRectShape
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar

object PanelHook {
    private const val UI = "com.android.systemui"

    fun install(loader: ClassLoader) {
        step("fundo") { background(loader.find("$UI.blur.SecQpBlurCaptureUtils")) }
        step("véu") {
            loader.find("$UI.statusbar.phone.SecQpScrimControlModel").hook("getNotiScrimAlpha", after {
                if (!it.thisObject.call<Boolean>("isReduceTransparencyEnabled")) it.result = 0f
            })
        }
        step("atalhos") {
            loader.find("$UI.qs.tileimpl.SecQSTileBaseView").hookNew(after {
                val icon = it.thisObject.field<ImageView>("mBg")
                val old = icon.drawable
                if (old != null && old !is Glass) icon.setImageDrawable(Glass(old.intrinsicWidth, -1f, 0))
            })
        }
        step("botões") {
            loader.find("$UI.qs.bar.MediaDevicesBar").hook("updateBackground", after {
                it.result = RippleDrawable(
                    ColorStateList.valueOf(0x40FFFFFF),
                    Glass(-1, -1f, 0x1FFFFFFF),
                    ShapeDrawable(RoundRectShape(FloatArray(8) { 1000f }, null, null))
                )
            })
        }
        step("brilho") {
            val c = loader.find("$UI.settings.brightness.BrightnessSliderView")
            val h = after { slider(it.thisObject as View) }
            c.hook("onFinishInflate", h)
            c.hook("setDualSeekBarResources", h)
            c.hook("lambda\$new\$1", h)
        }
    }

    @Suppress("DEPRECATION")
    private fun background(c: Class<*>) {
        c.hook("updateScreenSize", after {
            it.thisObject.field<Point>("mSizePoint").apply {
                x = x * 5 / 3
                y = y * 5 / 3
            }
        })
        c.hook("setBlurEffectOnBitmap", before {
            val raw = it.args[0] as? Bitmap ?: return@before
            val context = it.thisObject.field<Context>("mContext")
            Hook.readPrefs()
            val soft = if (raw.config == Bitmap.Config.HARDWARE) raw.copy(Bitmap.Config.ARGB_8888, false) else raw
            val width = minOf(soft.width, if (soft.width < soft.height) 216 else 480)
            val small = Bitmap.createScaledBitmap(soft, width, maxOf(1, soft.height * width / soft.width), true)
            var blurred = small
            if (Cfg.blur > 0) {
                val filter = it.thisObject.field<Any>("mBlurFilter")
                filter.call<Any?>("setBlurRadius", Cfg.blur.toFloat())
                filter.call<Any?>("setProportionalSaturation", 0.2f)
                filter.call<Any?>("setCurveLevel", 0f)
                filter.call<Any?>("setCurveMinX", 0f)
                filter.call<Any?>("setCurveMaxX", 255f)
                filter.call<Any?>("setCurveMinY", 0f)
                filter.call<Any?>("setCurveMaxY", 255f)
                blurred = filter.call<Bitmap?>("applyToBitmap", small) ?: return@before
                if (blurred.config == Bitmap.Config.HARDWARE) blurred = blurred.copy(Bitmap.Config.ARGB_8888, false)
            }
            val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            Backdrop.tone(Backdrop.luminance(small), night, Cfg.dim)
            val real = Point().also { p -> context.display!!.getRealSize(p) }
            Backdrop.set(raw, real.x, real.y)
            it.result = Backdrop.toned(blurred)
        })
    }

    private fun slider(view: View) {
        val bar = view.field<ProgressBar?>("mSlider") ?: return
        val layers = bar.progressDrawable as? LayerDrawable ?: return
        val back = layers.findDrawableByLayerId(android.R.id.background)
        if (back == null || back is Glass) return
        layers.mutate()
        layers.setDrawableByLayerId(android.R.id.background, Glass(-1, 18f * view.resources.displayMetrics.density, 0x14FFFFFF))
        if (!view.field<Boolean>("mIsSliderWarning")) {
            layers.findDrawableByLayerId(android.R.id.progress)?.setTintList(ColorStateList.valueOf(0x80FFFFFF.toInt()))
        }
        bar.invalidate()
    }
}

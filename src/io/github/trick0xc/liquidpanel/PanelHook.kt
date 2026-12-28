package io.github.trick0xc.liquidpanel

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Point
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.RoundRectShape
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import java.util.WeakHashMap
import java.util.concurrent.Executors
import java.util.function.Supplier

object PanelHook {
    private const val UI = "com.android.systemui"
    private val cards = WeakHashMap<View, Glass>()
    private var locked = false
    private var shots = 0
    private val worker = Executors.newSingleThreadExecutor()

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
        step("privacidade") {
            loader.find("$UI.blur.SecQpBlurController").hook("onStateChanged", after {
                locked = it.args[0] != 0
                shots++
                Backdrop.clear()
            })
        }
        step("notificações") { notifications(loader.find("$UI.statusbar.notification.row.NotificationBackgroundView")) }
        step("volume") { volume(loader.find("$UI.volume.util.BlurEffect")) }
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
            val view = it.thisObject.field<View?>("mPanelBlurView") ?: return@before
            val real = Point().also { p -> context.display!!.getRealSize(p) }
            val dark = night(context)
            val ticket = ++shots
            Backdrop.set(raw, real.x, real.y)
            it.result = raw
            worker.execute {
                val soft = if (raw.config == Bitmap.Config.HARDWARE) raw.copy(Bitmap.Config.ARGB_8888, false) else raw
                val width = minOf(soft.width, if (soft.width < soft.height) 216 else 480)
                val small = Bitmap.createScaledBitmap(soft, width, maxOf(1, soft.height * width / soft.width), true).copy(Bitmap.Config.ARGB_8888, true)
                val light = Backdrop.luminance(small)
                if (Cfg.blur > 0) Wall.blur(small, maxOf(1, Math.round(Cfg.blur * 0.3f)))
                view.post {
                    if (ticket != shots || view.background == null) return@post
                    Backdrop.tone(light, dark, Cfg.dim)
                    Backdrop.soft = Backdrop.shader(small, real.x, real.y)
                    Backdrop.generation++
                    view.background = BitmapDrawable(view.resources, Backdrop.toned(small))
                }
            }
        })
    }

    private fun notifications(c: Class<*>) = c.hook("draw", before {
        if (it.args.size != 2 || it.args[1] == null || Backdrop.soft == null || locked) return@before
        val view = it.thisObject as View
        if (view.field<Boolean>("mIsPinned") || !night(view.context)) return@before
        val glass = cards.getOrPut(view) { Glass(-1, 0f, 0x26000000, true).apply { callback = view } }
        val radii = view.field<FloatArray>("mCornerRadii")
        glass.topRadius = radii[0]
        glass.bottomRadius = radii[4]
        it.args[1] = glass
    })

    private fun volume(c: Class<*>) = c.hook("setCapturedBlur", before {
        val view = it.args[0] as? ImageView ?: return@before
        if (it.thisObject.call<Boolean>("isBlurDisabled")) return@before
        val area = (it.args[1] as Supplier<*>).get() as IntArray
        val shot = it.thisObject.call<Bitmap?>("makeBitmap", view, area) ?: return@before
        view.background = Glass(-1, -1f, 0x33101312, false, Backdrop.shader(shot, view.width, view.height))
        view.foreground?.alpha = 0
        view.visibility = View.VISIBLE
        it.result = null
    })

    private fun night(context: Context) =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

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

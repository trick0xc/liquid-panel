package io.github.trick0xc.liquidpanel

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.content.res.Resources
import android.content.res.TypedArray
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.PixelFormat
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.DrawableContainer
import android.graphics.drawable.DrawableWrapper
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import java.util.WeakHashMap

object SkinHook {
    private val skinned = WeakHashMap<View, Boolean>()
    private val cards = WeakHashMap<View, MutableList<Glass>>()
    private val blueIcons = WeakHashMap<Bitmap, Boolean>()
    private val painted = WeakHashMap<ImageView, Boolean>()
    private var recolor = false
    private val green = ColorMatrixColorFilter(
        floatArrayOf(
            1.016f, 0f, 0f, 0f, -3f,
            0.496f, 0f, 0f, 0f, 129f,
            1.016f, 0f, 0f, 0f, -3f,
            0f, 0f, 0f, 1f, 0f
        )
    )

    fun settings(loader: ClassLoader) {
        Backdrop.mul = 0.8f
        Backdrop.add = 0.02f
        Hook.readPrefs()
        step("config papel") { window(0.7f, true) }
        step("config cartões") { cards(loader.find("androidx.recyclerview.widget.RecyclerView")) }
        step("config apple") { AppleStyle.install(loader) }
        val skip = before { if (night()) it.result = null }
        step("config cantos") {
            loader.find("androidx.appcompat.util.SeslRoundedCorner").hook("drawRoundedCorner", skip)
            loader.find("androidx.appcompat.util.SeslSubheaderRoundedCorner").hook("drawRoundedCorner", skip)
            View::class.java.hook("semSetRoundedCorners", before { if (night()) it.args[0] = 0 })
        }
    }

    fun manager() {
        recolor = true
        Backdrop.mul = 0.8f
        Hook.readPrefs()
        step("mt papel") { window(0.55f, false) }
        step("mt verde") { colors() }
    }

    fun night(context: Context? = null): Boolean {
        val mode = (context?.resources ?: Resources.getSystem()).configuration.uiMode
        return mode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    }

    private fun window(mul: Float, settings: Boolean) = Activity::class.java.hook("onResume", after { p ->
        val activity = p.thisObject as Activity
        val window = activity.window ?: return@after
        if (window.isFloating || settings && !night(activity)) return@after
        val style = activity.obtainStyledAttributes(intArrayOf(android.R.attr.windowIsTranslucent))
        val translucent = style.getBoolean(0, false)
        style.recycle()
        if (translucent) return@after
        Wall.ensure(activity)
        if (Wall.real) {
            window.setBackgroundDrawable(Wall.Fill(mul))
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setFormat(PixelFormat.TRANSLUCENT)
            window.setBackgroundDrawable(ColorDrawable(Color.argb(Math.round(255 * (1.15f - mul)), 0, 0, 0)))
        }
        bars(window)
        val decor = window.decorView
        if (skinned.put(decor, true) != null) return@after
        decor.viewTreeObserver.addOnPreDrawListener {
            try {
                bars(window)
                scan(decor, decor.width * 0.4f)
                if (settings) AppleStyle.header(activity, decor)
            } catch (_: Throwable) {
            }
            true
        }
    })

    private fun bars(window: Window) {
        if (window.statusBarColor != 0) window.statusBarColor = 0
        if (window.navigationBarColor != 0) window.navigationBarColor = 0
        if (window.isNavigationBarContrastEnforced) window.isNavigationBarContrastEnforced = false
    }

    private fun scan(view: View, minWidth: Float) {
        if (view.visibility == View.GONE) return
        if (view.width >= minWidth) {
            val back = view.background
            if (back != null && back.javaClass.name.endsWith("MaterialShapeDrawable")) view.background = null else clear(back)
        }
        if (recolor && view is ImageView) paint(view)
        if (view is ViewGroup) for (i in 0 until view.childCount) scan(view.getChildAt(i), minWidth)
    }

    private fun paint(view: ImageView) {
        val bitmap = (view.drawable as? BitmapDrawable)?.bitmap
        if (bitmap != null && blueIcons.getOrPut(bitmap) { isBlueIcon(bitmap) }) {
            if (painted.put(view, true) == null) view.colorFilter = green
        } else if (painted.remove(view) != null) {
            view.colorFilter = null
        }
    }

    private fun isBlueIcon(bitmap: Bitmap): Boolean {
        val soft = if (bitmap.config == Bitmap.Config.HARDWARE) bitmap.copy(Bitmap.Config.ARGB_8888, false) else bitmap
        val pixels = IntArray(256)
        Bitmap.createScaledBitmap(soft, 16, 16, false).getPixels(pixels, 0, 16, 0, 0, 16, 16)
        var blue = 0
        var other = 0
        for (c in pixels) {
            if (Color.alpha(c) < 128) continue
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)
            when {
                b > r + 60 && b > g + 40 -> blue++
                minOf(r, g, b) < 170 && b <= r + 20 -> other++
            }
        }
        return blue > 60 && other < 12
    }

    private fun clear(d: Drawable?) {
        when (d) {
            null, is Glass, is Wall.Fill -> return
            is ColorDrawable -> if (darkOpaque(d.color)) (d.mutate() as ColorDrawable).color = 0
            is GradientDrawable -> if (d.color?.let { darkOpaque(it.defaultColor) } == true) (d.mutate() as GradientDrawable).setColor(0x18FFFFFF)
            is LayerDrawable -> for (i in 0 until d.numberOfLayers) if (d.getId(i) != android.R.id.mask) clear(d.getDrawable(i))
            is DrawableContainer -> if (d.current !== d) clear(d.current)
            is DrawableWrapper -> clear(d.drawable)
        }
    }

    private fun darkOpaque(c: Int): Boolean {
        val max = maxOf(Color.red(c), Color.green(c), Color.blue(c))
        val min = minOf(Color.red(c), Color.green(c), Color.blue(c))
        return Color.alpha(c) >= 200 && max <= 0x3A && max - min <= 14
    }

    private fun cards(recycler: Class<*>) {
        recycler.hook("onDraw", before {
            val list = it.thisObject as ViewGroup
            val d = list.resources.displayMetrics.density
            if (Backdrop.sharp == null || !night() || list.width < 250 * d) return@before
            if (generateSequence(list.parent) { p -> p.parent }.any(recycler::isInstance)) return@before
            drawCards(list, it.args[0] as Canvas, d)
        })
        recycler.hook("onDraw", after {
            if (Backdrop.sharp != null && night()) AppleStyle.chevrons(it.thisObject as ViewGroup, it.args[0] as Canvas)
        })
        recycler.hook("seslSetFillBottomEnabled", before { if (night()) it.args[0] = false })
    }

    private fun drawCards(list: ViewGroup, canvas: Canvas, d: Float) {
        val pool = cards.getOrPut(list) { ArrayList() }
        val side = Math.round(10 * d)
        val far = Math.round(60 * d)
        var used = 0
        var top: Int? = null
        var bottom = 0
        for (i in 0..list.childCount) {
            val child = list.getChildAt(i)
            if (child != null && child !is TextView && child.visibility == View.VISIBLE && child.height > 24 * d) {
                if (top == null) top = if (i == 0 && child.top < 0) child.top - far else child.top
                bottom = child.bottom
            } else if (top != null && (child == null || child.height > 0)) {
                if (child == null && bottom > list.height) bottom += far
                if (used == pool.size) pool.add(Glass(-1, 22 * d, 0x14FFFFFF, true).apply { callback = list })
                val glass = pool[used++]
                glass.setBounds(side, top, list.width - side, bottom)
                glass.draw(canvas)
                top = null
            }
        }
    }

    private fun colors() {
        val color = after { it.result = toGreen(it.result as Int) }
        val list = after {
            val l = it.result as? ColorStateList ?: return@after
            if (l.isStateful) return@after
            val n = toGreen(l.defaultColor)
            if (n != l.defaultColor) it.result = ColorStateList.valueOf(n)
        }
        TypedArray::class.java.hook("getColor", color)
        Resources::class.java.hook("getColor", color)
        TypedArray::class.java.hook("getColorStateList", list)
        TypedArray::class.java.hook("getComplexColor", list)
        Resources::class.java.hook("getColorStateList", list)
    }

    private fun toGreen(c: Int): Int {
        if (Color.blue(c) <= Color.red(c) + 24 || Color.blue(c) < Color.green(c)) return c
        val hsv = FloatArray(3)
        Color.colorToHSV(c, hsv)
        if (hsv[0] !in 165f..265f || hsv[1] < 0.3f) return c
        hsv[0] = 106f
        hsv[1] = minOf(hsv[1], 0.8f)
        return Color.HSVToColor(Color.alpha(c), hsv)
    }
}

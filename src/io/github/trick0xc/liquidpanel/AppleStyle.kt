package io.github.trick0xc.liquidpanel

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import de.robv.android.xposed.XposedHelpers

object AppleStyle {
    private const val TOP = 0.19f
    private val chevron = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = 0x73FFFFFF
    }

    fun install(loader: ClassLoader) {
        loader.find("com.google.android.material.appbar.AppBarLayout").hook("updateInternalHeight", before {
            for (name in arrayOf("mHeightProportion", "mCustomHeightProportion")) {
                if (it.thisObject.field<Float>(name) > TOP) XposedHelpers.setFloatField(it.thisObject, name, TOP)
            }
        })
        val short = after {
            val row = it.args[0].field<View>("itemView")
            if (isHome(row.context)) row.findViewById<View>(android.R.id.summary)?.visibility = View.GONE
        }
        for (name in arrayOf("HomepagePreference", "RestrictedHomepagePreference")) {
            step("config $name") { loader.find("com.android.settings.widget.$name").hook("onBindViewHolder", short) }
        }
    }

    private fun isHome(context: Context?): Boolean {
        var c = context
        while (c is ContextWrapper && c !is Activity) c = c.baseContext
        return c != null && c.javaClass.simpleName.contains("SettingsHomepageActivity")
    }

    fun header(activity: Activity, decor: View) {
        fun find(name: String): View? {
            val id = activity.resources.getIdentifier(name, "id", activity.packageName)
            return if (id == 0) null else decor.findViewById(id)
        }

        val title = find("collapsing_appbar_extended_title") as? TextView ?: return
        val bar = find("collapsing_appbar") ?: title.parentNamed("CollapsingToolbarLayout") ?: return
        if (bar.call<Any?>("getContentScrim") != null) bar.call<Any?>("setContentScrim", null as Drawable?)
        val holder = find("collapsing_appbar_title_layout_parent") as? LinearLayout ?: return
        val toolbar = find("action_bar") ?: return
        if (toolbar.height == 0) return
        val metrics = activity.resources.displayMetrics
        val size = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 32f, metrics)
        val side = Math.round(20 * metrics.density)
        if (title.currentTextColor != Color.WHITE) title.setTextColor(Color.WHITE)
        if (Math.abs(title.textSize - size) > 1f) title.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
        if (title.gravity and Gravity.HORIZONTAL_GRAVITY_MASK != Gravity.LEFT) {
            title.gravity = Gravity.LEFT or Gravity.CENTER_VERTICAL
            title.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            title.setPadding(side, 0, side, 0)
        }
        if (holder.paddingBottom != toolbar.height) {
            holder.gravity = Gravity.BOTTOM
            holder.setPadding(0, 0, 0, toolbar.height)
        }
        if (isHome(activity)) searchField(toolbar, metrics.density)
    }

    private fun searchField(toolbar: View, d: Float) {
        if (toolbar.background !is InsetDrawable) {
            val x = Math.round(10 * d)
            val y = maxOf(0, Math.round((toolbar.height - 44 * d) / 2f))
            toolbar.background = InsetDrawable(Field(d), x, y, x, y)
            toolbar.setOnClickListener { findSearch(it)?.performClick() }
        }
        val open = toolbar.parentNamed("AppBarLayout")?.let {
            val range = maxOf(1, it.call<Int>("getTotalScrollRange"))
            (1f + it.top / range.toFloat() * 1.6f).coerceIn(0f, 1f)
        } ?: 1f
        val alpha = Math.round(255 * open)
        if (toolbar.background.alpha != alpha) {
            toolbar.background.alpha = alpha
            toolbar.invalidate()
        }
    }

    private class Field(private val density: Float) : LayerDrawable(arrayOf<Drawable>(Glass(-1, -1f, 0x1CFFFFFF, true))) {
        private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16 * density
        }

        override fun draw(canvas: Canvas) {
            super.draw(canvas)
            text.alpha = 150 * alpha / 255
            canvas.drawText("Pesquisar", bounds.left + 18 * density, bounds.exactCenterY() - (text.ascent() + text.descent()) / 2f, text)
        }
    }

    private fun findSearch(view: View): View? {
        if (view.javaClass.simpleName.contains("ActionMenuItemView")) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) findSearch(view.getChildAt(i))?.let { return it }
        return null
    }

    private fun View.parentNamed(name: String): View? =
        generateSequence(this) { it.parent as? View }.firstOrNull { it.javaClass.simpleName == name }

    fun chevrons(list: ViewGroup, canvas: Canvas) {
        val d = list.resources.displayMetrics.density
        if (list.width < 250 * d) return
        chevron.strokeWidth = 1.8f * d
        for (i in 0 until list.childCount) {
            val row = list.getChildAt(i)
            if (row is TextView || !row.isClickable || !row.isEnabled || row.visibility != View.VISIBLE) continue
            if (row.height < 30 * d || busyRight(row, 0, row.width * 0.82f)) continue
            val x = list.width - 27 * d
            val y = row.top + row.height / 2f
            val h = 4.6f * d
            canvas.drawLine(x - h, y - h, x, y, chevron)
            canvas.drawLine(x, y, x - h, y + h, chevron)
        }
    }

    private fun busyRight(view: View, left: Int, limit: Float): Boolean {
        if (view.visibility != View.VISIBLE) return false
        if (view is ViewGroup) return (0 until view.childCount).any { busyRight(view.getChildAt(it), left + view.getChildAt(it).left, limit) }
        val text = view is TextView && view !is Button
        return !text && view.width > 0 && view.height > 4 && left + view.width > limit
    }
}

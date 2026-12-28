package io.github.trick0xc.liquidpanel

import android.app.Activity
import android.graphics.Canvas
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.drawable.InsetDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import java.util.WeakHashMap

object LauncherHook {
    private val folders = WeakHashMap<View, Glass>()

    fun install(loader: ClassLoader) {
        Backdrop.mul = 0.95f
        Backdrop.add = 0.03f
        Hook.readPrefs()
        step("launcher papel") { Activity::class.java.hook("onResume", after { Wall.ensure(it.thisObject as Activity) }) }
        step("launcher pastas") { folderIcons(loader) }
        step("launcher pesquisa") { search(loader.find("com.android.homescreen.apptray.AppsSearchBar")) }
        step("launcher dock") { dock(loader.find("com.android.launcher3.Hotseat")) }
        step("launcher gaveta") { drawer(loader.find("com.android.homescreen.common.CapturedBlur")) }
        step("launcher pasta aberta") { openFolder(loader) }
    }

    private fun folderIcons(loader: ClassLoader) {
        loader.find("com.android.launcher3.folder.PreviewBackground").hook("drawBackground", before {
            if (it.args.size != 2) return@before
            val canvas = it.args[0] as? Canvas ?: return@before
            canvas.drawColor(0, PorterDuff.Mode.CLEAR)
            it.result = null
        })
        loader.find("com.android.homescreen.icon.FolderIconPreviewPainter").hook("drawBackgroundShadow", before { it.result = null })
        val folder = loader.find("com.android.homescreen.icon.FolderIconView")
        val rect = Rect()
        loader.find("com.android.homescreen.icon.IconView").hook("onDraw", before {
            if (!folder.isInstance(it.thisObject) || !it.thisObject.field<Boolean>("mIsIconVisible")) return@before
            val view = it.thisObject as View
            view.call<Any?>("getIconBounds", rect)
            val glass = folders.getOrPut(view) { Glass(-1, rect.width() * 0.42f, 0x26FFFFFF).apply { callback = view } }
            glass.bounds = rect
            glass.draw(it.args[0] as Canvas)
        })
    }

    private fun search(c: Class<*>) = c.hook("onFinishInflate", after {
        val bar = it.thisObject.field<ImageView>("mSearchBarBg")
        val d = bar.resources.displayMetrics.density
        val x = Math.round(10 * d)
        val y = Math.round(6 * d)
        bar.scaleType = ImageView.ScaleType.FIT_XY
        bar.setImageDrawable(null)
        bar.background = InsetDrawable(Glass(-1, -1f, 0x1FFFFFFF, true), x, y, x, y)
    })

    private fun dock(c: Class<*>) = c.hook("onLayout", after {
        val seat = it.thisObject as ViewGroup
        val icon = Rect()
        var top = -1
        val box = seat.getChildAt(0) as? ViewGroup
        for (i in 0 until (box?.childCount ?: 0)) {
            val view = box!!.getChildAt(i)
            if (view.height == 0 || !measurable(view)) continue
            view.call<Any?>("getIconBounds", icon)
            top = box.top + view.top + icon.top
            break
        }
        if (top < 0) {
            if (seat.background is InsetDrawable) seat.background = null
            return@after
        }
        val d = seat.resources.displayMetrics.density
        val pad = Math.round(13 * d)
        val side = Math.round(12 * d)
        seat.background = InsetDrawable(
            Glass(-1, 30 * d, 0x17FFFFFF), side, maxOf(0, top - pad), side, maxOf(0, seat.height - top - icon.height() - pad)
        )
    })

    private fun measurable(view: View) = try {
        view.javaClass.getMethod("getIconBounds", Rect::class.java)
        true
    } catch (e: NoSuchMethodException) {
        false
    }

    private fun drawer(c: Class<*>) {
        c.hook("takeScreenShot", before { it.result = null })
        c.hook("setBitmapBlurFilter", before { it.result = null })
        c.hookNew(after { (it.thisObject as View).setBackgroundColor(0x73000000) })
    }

    private fun openFolder(loader: ClassLoader) {
        loader.find("com.android.homescreen.folder.FolderContainerViewBlurBackground").hook("apply", before {
            val view = it.thisObject as View
            view.background = Glass(-1, view.call<Int>("getCornerRadius").toFloat(), 0x14FFFFFF, true)
            view.alpha = 1f
            view.visibility = View.VISIBLE
            it.result = null
        })
        loader.find("com.android.homescreen.folder.FolderContainerViewColorThemeBackground").hook("apply", before {
            (it.thisObject as View).visibility = View.GONE
            it.result = null
        })
    }
}

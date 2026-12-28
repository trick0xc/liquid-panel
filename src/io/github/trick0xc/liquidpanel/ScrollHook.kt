package io.github.trick0xc.liquidpanel

import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView

object ScrollHook {
    private val recyclers = HashMap<Class<*>, Boolean>()

    fun install() {
        Hook.readPrefs()
        if (Cfg.effect == 0) return
        step("rolagem") {
            ViewGroup::class.java.hook("onViewAdded", after {
                val list = it.thisObject as ViewGroup
                val row = it.args[0] as? View
                if (row != null && isRecycler(list)) animate(list, row)
            })
            AbsListView::class.java.hook("obtainView", after {
                (it.result as? View)?.let { row -> animate(it.thisObject as ViewGroup, row) }
            })
        }
    }

    private fun animate(list: ViewGroup, row: View) {
        if (!Cfg.always && (list.isInLayout || !list.isLaidOut)) return
        ScrollFx.play(row, Cfg.effect, Cfg.duration)
    }

    private fun isRecycler(view: ViewGroup) = recyclers.getOrPut(view.javaClass) {
        generateSequence<Class<*>>(view.javaClass) { it.superclass }.any { it.name.endsWith(".RecyclerView") } || try {
            view.accessibilityClassName.toString() == "androidx.recyclerview.widget.RecyclerView"
        } catch (t: Throwable) {
            false
        }
    }
}

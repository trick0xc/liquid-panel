package io.github.trick0xc.liquidpanel

import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

typealias Param = XC_MethodHook.MethodHookParam

fun step(name: String, block: () -> Unit) {
    try {
        block()
        XposedBridge.log("$TAG: $name ok")
    } catch (t: Throwable) {
        XposedBridge.log("$TAG: $name falhou")
        XposedBridge.log(t)
    }
}

fun before(block: (Param) -> Unit) = object : XC_MethodHook() {
    override fun beforeHookedMethod(p: MethodHookParam) = block(p)
}

fun after(block: (Param) -> Unit) = object : XC_MethodHook() {
    override fun afterHookedMethod(p: MethodHookParam) = block(p)
}

fun Class<*>.hook(method: String, callback: XC_MethodHook) {
    if (XposedBridge.hookAllMethods(this, method, callback).isEmpty()) throw NoSuchMethodError("$name.$method")
}

fun Class<*>.hookNew(callback: XC_MethodHook) {
    XposedBridge.hookAllConstructors(this, callback)
}

fun ClassLoader.find(name: String): Class<*> = XposedHelpers.findClass(name, this)

@Suppress("UNCHECKED_CAST")
fun <T> Any.field(name: String): T = XposedHelpers.getObjectField(this, name) as T

@Suppress("UNCHECKED_CAST")
fun <T> Any.call(name: String, vararg args: Any?): T = XposedHelpers.callMethod(this, name, *args) as T

class Hook : IXposedHookLoadPackage {
    override fun handleLoadPackage(p: XC_LoadPackage.LoadPackageParam) {
        if (installed || p.packageName == "android" || p.packageName == Cfg.PKG) return
        val loader = p.classLoader
        when (p.packageName) {
            "com.android.systemui" -> {
                if (p.processName != p.packageName) return
                installed = true
                PanelHook.install(loader)
                StatusHook.install(loader)
                ClockHook.install(loader)
                LockHook.install(loader)
                return
            }
            "com.sec.android.app.launcher" -> {
                installed = true
                LauncherHook.install(loader)
                return
            }
            "com.android.settings" -> SkinHook.settings(loader)
            "bin.mt.plus", "bin.mt.plus.canary" -> SkinHook.manager()
        }
        installed = true
        ScrollHook.install()
    }

    companion object {
        private var installed = false
        private var prefs: XSharedPreferences? = null

        fun readPrefs() {
            try {
                val p = prefs ?: XSharedPreferences(Cfg.PKG, Cfg.FILE).also { prefs = it }
                if (p.hasFileChanged()) p.reload()
                Cfg.load(p::getInt)
            } catch (t: Throwable) {
                XposedBridge.log(t)
            }
        }
    }
}

package io.github.trick0xc.liquidpanel

import android.app.Activity
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.os.SystemClock

object LockHook {
    fun install(loader: ClassLoader) = step("toque duplo") {
        loader.find("com.android.systemui.SystemUIApplication").hook("onCreate", after {
            (it.thisObject as Application).registerReceiver(object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    resultCode = Activity.RESULT_OK
                    context.getSystemService(PowerManager::class.java).call<Any?>("goToSleep", SystemClock.uptimeMillis())
                }
            }, IntentFilter("io.github.trick0xc.LOCK"), "io.github.trick0xc.permission.LOCK", null, Context.RECEIVER_EXPORTED)
        })
    }
}

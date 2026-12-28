package io.github.trick0xc.liquidpanel

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class SettingsActivity : Activity() {
    private lateinit var prefs: SharedPreferences
    private lateinit var sample: View
    private val allowed get() = checkSelfPermission(SECURE) == PackageManager.PERMISSION_GRANTED

    @Suppress("DEPRECATION")
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val shared = try {
            getSharedPreferences(Cfg.FILE, Context.MODE_WORLD_READABLE)
        } catch (e: SecurityException) {
            null
        }
        prefs = shared ?: getSharedPreferences(Cfg.FILE, MODE_PRIVATE)
        Cfg.load(prefs::getInt)
        Backdrop.mul = 0.85f
        Wall.ensure(this)
        window.setDecorFitsSystemWindows(false)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(56), dp(20), dp(56))
        }
        page.addView(text("Liquid Panel", 26))
        page.addView(
            text(
                if (shared != null) "Mude os ajustes e abra o painel de novo para ver."
                else "Módulo desligado no Vector ou LSPosed. Ative e reabra este app.", 14
            )
        )
        sample = tiles().also(page::addView)
        page.card("Vidro") {
            slider(it, "Desfoque do fundo", Cfg.BLUR, Cfg.blur, 60)
            slider(it, "Escurecer o fundo", Cfg.DIM, Cfg.dim, 100)
            slider(it, "Curvatura do vidro", Cfg.REFRACTION, Cfg.refraction, 100)
        }
        page.card("Relógio da barra") {
            toggle(it, "Círculo em volta da hora", Cfg.CIRCLE)
            toggle(it, "Mostrar os segundos", Cfg.SECONDS)
        }
        page.card("Animação de rolagem", ::scrollFx)
        page.card("Ocultar na barra de status", ::hideList)

        val root = FrameLayout(this)
        root.background = Wall.Fill(0.8f)
        root.addView(ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(page)
        })
        setContentView(root)
    }

    private fun LinearLayout.card(title: String, fill: (LinearLayout) -> Unit) {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(10), dp(18), dp(12))
            background = Glass(-1, dp(24).toFloat(), 0x33000000, true)
        }
        card.addView(text(title, 18))
        fill(card)
        addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
    }

    private fun tiles() = LinearLayout(this).apply {
        gravity = Gravity.CENTER
        for (c in intArrayOf(0xFF48C322.toInt(), 0x33FFFFFF, 0x33FFFFFF, 0xFF48C322.toInt())) {
            val icon = ImageView(context)
            icon.setImageDrawable(Glass(dp(56), -1f, Glass.glassTint(c)))
            addView(icon, LinearLayout.LayoutParams(dp(56), dp(56)).apply { setMargins(dp(12), dp(20), dp(12), dp(12)) })
        }
    }

    private fun slider(parent: LinearLayout, label: String, key: String, value: Int, max: Int) {
        val title = text("$label: $value", 15)
        val bar = SeekBar(this)
        bar.max = max
        bar.progress = value
        bar.progressTintList = ColorStateList.valueOf(GREEN)
        bar.thumbTintList = ColorStateList.valueOf(Color.WHITE)
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, v: Int, user: Boolean) {
                title.text = "$label: $v"
                if (key == Cfg.DURATION) Cfg.duration = v
                if (key == Cfg.REFRACTION) {
                    Cfg.refraction = v
                    Backdrop.generation++
                    sample.invalidate()
                }
            }

            override fun onStartTrackingTouch(s: SeekBar) = Unit
            override fun onStopTrackingTouch(s: SeekBar) = save(key, s.progress)
        })
        parent.addView(title)
        parent.addView(bar)
    }

    private fun toggle(parent: LinearLayout, label: String, key: String) =
        switch(parent, label, prefs.getInt(key, 0) == 1) { save(key, if (it) 1 else 0) }

    private fun switch(parent: LinearLayout, label: String, on: Boolean, change: (Boolean) -> Unit): Switch {
        val s = Switch(this)
        s.text = label
        s.textSize = 16f
        s.setTextColor(Color.WHITE)
        s.setPadding(0, dp(9), 0, dp(9))
        s.isChecked = on
        s.thumbTintList = ColorStateList.valueOf(Color.WHITE)
        s.trackTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(GREEN, 0x66FFFFFF))
        s.setOnCheckedChangeListener { _, checked -> change(checked) }
        parent.addView(s, LinearLayout.LayoutParams(-1, -2))
        return s
    }

    private fun save(key: String, value: Int) {
        prefs.edit().putInt(key, value).commit()
        if (allowed) Settings.Secure.putLong(contentResolver, Cfg.REVISION, System.currentTimeMillis())
    }

    private fun scrollFx(parent: LinearLayout) {
        parent.addView(text("Vale nos apps marcados no escopo do módulo, depois de fechar e abrir cada um.", 13))
        val pick = text("Efeito: ${ScrollFx.names[Cfg.effect]}  ›", 16)
        pick.setPadding(0, dp(12), 0, dp(12))
        pick.setOnClickListener {
            AlertDialog.Builder(this).setTitle("Efeito").setSingleChoiceItems(ScrollFx.names, Cfg.effect) { dialog, which ->
                Cfg.effect = which
                save(Cfg.EFFECT, which)
                pick.text = "Efeito: ${ScrollFx.names[which]}  ›"
                dialog.dismiss()
                demo(parent)
            }.show()
        }
        parent.addView(pick)
        slider(parent, "Duração (ms)", Cfg.DURATION, Cfg.duration, 1250)
        toggle(parent, "Animar também ao abrir telas", Cfg.ALWAYS)
        val show = text("Ver exemplo  ›", 16)
        show.setPadding(0, dp(12), 0, dp(6))
        show.setOnClickListener { demo(parent) }
        parent.addView(show)
    }

    private fun demo(parent: LinearLayout) {
        for (i in 0 until parent.childCount) {
            val row = parent.getChildAt(i)
            row.postDelayed({ ScrollFx.play(row, if (Cfg.effect == 5) 4 else Cfg.effect, Cfg.duration.coerceAtLeast(100)) }, i * 60L)
        }
    }

    private fun hideList(parent: LinearLayout) {
        parent.addView(text(if (allowed) "Vale na hora, sem reiniciar." else "Falta uma permissão. No PC, rode:\nadb shell pm grant ${Cfg.PKG} $SECURE", 13))
        val now = hidden()
        for (icon in ICONS) {
            switch(parent, icon[0], icon[1] in now) { on ->
                val set = hidden()
                if (on) set.addAll(icon.drop(1)) else set.removeAll(icon.drop(1).toSet())
                Settings.Secure.putString(contentResolver, HIDE, set.joinToString(","))
            }.isEnabled = allowed
        }
    }

    private fun hidden() =
        Settings.Secure.getString(contentResolver, HIDE).orEmpty().split(",").filter { it.isNotEmpty() }.toMutableSet()

    private fun text(value: String, size: Int) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(Color.WHITE)
        setPadding(0, dp(8), 0, dp(4))
    }

    private fun dp(v: Int) = Math.round(v * resources.displayMetrics.density)

    private companion object {
        const val SECURE = "android.permission.WRITE_SECURE_SETTINGS"
        const val HIDE = "icon_blacklist"
        const val GREEN = 0xFF48C322.toInt()
        val ICONS = arrayOf(
            listOf("Relógio", "clock"), listOf("Bateria", "battery"), listOf("Wi-Fi", "wifi"), listOf("Sinal do chip", "mobile"),
            listOf("Modo avião", "airplane"), listOf("Alarme", "alarm_clock"), listOf("Som, vibrar e mudo", "volume", "mute"),
            listOf("Bluetooth", "bluetooth", "bluetooth_connected"), listOf("Não perturbar", "zen"), listOf("Localização", "location"),
            listOf("Roteador Wi-Fi", "hotspot"), listOf("VPN", "vpn"), listOf("NFC", "nfc"), listOf("Transmissão de tela", "cast"),
            listOf("Rotação da tela", "rotate"), listOf("Fone de ouvido", "headset"), listOf("Economia de energia", "power_saver")
        )
    }
}

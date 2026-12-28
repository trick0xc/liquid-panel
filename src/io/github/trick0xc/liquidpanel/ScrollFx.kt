package io.github.trick0xc.liquidpanel

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import java.util.WeakHashMap
import kotlin.math.cos
import kotlin.math.exp
import kotlin.random.Random

object ScrollFx {
    const val DEFAULT = 11
    val names = arrayOf(
        "Nenhum", "Surgir", "Virar", "Quicar", "Cor", "Cor permanente", "Glitch", "Hélice",
        "Girar", "Zoom", "Cair", "Esticar", "Deslizar", "Tremer", "Balançar", "Gelatina"
    )

    private val ease = DecelerateInterpolator(1.6f)
    private val linear = LinearInterpolator()
    private val spring = TimeInterpolator { if (it >= 1) 1f else (1 - exp(-6.0 * it) * cos(14.0 * it)).toFloat() }
    private val glitch = TimeInterpolator { if (it >= 1) 1f else (1 - (1 - it) * cos(34.0 * it)).toFloat() }
    private val shake = floatArrayOf(0f, 10f, -10f, 10f, -5f, 5f, -5f, 0f, 0f)
    private val swing = floatArrayOf(0f, 40f, -50f, 30f, 0f)
    private val swingAt = floatArrayOf(0f, 0.16f, 0.5f, 0.83f, 1f)
    private val jiggle = floatArrayOf(0f, -4.3f, 4.3f, -4.3f, 4.3f, 0f)
    private val running = WeakHashMap<View, Run>()

    private class Run(v: View) {
        val alpha = v.alpha
        val scaleX = v.scaleX
        val scaleY = v.scaleY
        val x = v.translationX
        val y = v.translationY
        val rotation = v.rotation
        val rotationX = v.rotationX
        val rotationY = v.rotationY
        val animator: ValueAnimator = ValueAnimator.ofFloat(0f, 1f)
        var color: ColorDrawable? = null

        fun restore(v: View) {
            v.alpha = alpha
            v.scaleX = scaleX
            v.scaleY = scaleY
            v.translationX = x
            v.translationY = y
            v.rotation = rotation
            v.rotationX = rotationX
            v.rotationY = rotationY
            color?.let { v.overlay.remove(it) }
        }
    }

    fun play(v: View, style: Int, millis: Int) {
        if (style !in 1 until names.size) return
        running[v]?.animator?.cancel()
        val run = Run(v)
        val density = v.resources.displayMetrics.density
        if (style == 4 || style == 5) {
            run.color = ColorDrawable(Color.HSVToColor(floatArrayOf(Random.nextInt(360).toFloat(), 0.75f, 0.95f))).also { v.overlay.add(it) }
        }
        run.animator.apply {
            duration = millis.toLong()
            interpolator = when (style) {
                3 -> spring
                6 -> glitch
                5, 9, 13, 14, 15 -> linear
                else -> ease
            }
            if (style == 5) {
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
            }
            addUpdateListener {
                if (style == 5 && !v.isAttachedToWindow) cancel() else frame(v, run, style, it.animatedValue as Float, density)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    run.restore(v)
                    if (running[v] === run) running.remove(v)
                }
            })
        }
        running[v] = run
        frame(v, run, style, 0f, density)
        run.animator.start()
    }

    private fun frame(v: View, run: Run, style: Int, t: Float, density: Float) {
        val left = 1 - t
        when (style) {
            1 -> v.alpha = run.alpha * t
            2 -> v.rotationX = run.rotationX + 180 * left
            3, 11 -> v.scaleX = run.scaleX * maxOf(0.01f, t)
            4, 5 -> run.color?.let {
                it.setBounds(0, 0, v.width, v.height)
                it.alpha = Math.round((if (style == 4) 255 else 120) * left)
            }
            6 -> {
                v.scaleX = run.scaleX * (1 - 0.7f * left)
                v.scaleY = run.scaleY * (1 - 0.5f * left)
            }
            7 -> {
                v.rotationY = run.rotationY + 180 * left
                v.translationY = run.y + v.height / 2f * left
            }
            8 -> v.rotation = run.rotation + 106 * left
            9 -> {
                v.scaleX = run.scaleX * (1 + 4 * left)
                v.scaleY = run.scaleY * (1 + 4 * left)
            }
            10 -> v.translationY = run.y - 150 * density * left
            12 -> v.translationX = run.x + (if (v.width > 0) v.width else v.resources.displayMetrics.widthPixels) * left
            13 -> v.translationX = run.x + density * key(shake, null, t)
            14 -> v.translationX = run.x + density * key(swing, swingAt, t)
            15 -> v.rotation = run.rotation + key(jiggle, null, t)
        }
    }

    private fun key(values: FloatArray, at: FloatArray?, t: Float): Float {
        val last = values.size - 1
        for (i in 0 until last) {
            val a = at?.get(i) ?: (i / last.toFloat())
            val b = at?.get(i + 1) ?: ((i + 1) / last.toFloat())
            if (t <= b) return values[i] + (values[i + 1] - values[i]) * (t - a) / (b - a)
        }
        return values[last]
    }
}

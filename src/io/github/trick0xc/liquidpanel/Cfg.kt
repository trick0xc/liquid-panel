package io.github.trick0xc.liquidpanel

object Cfg {
    const val PKG = "io.github.trick0xc.liquidpanel"
    const val FILE = "vidro"
    const val BLUR = "desfoque"
    const val DIM = "escurecer"
    const val REFRACTION = "refracao"
    const val EFFECT = "efeito"
    const val DURATION = "duracao"
    const val ALWAYS = "sempre"
    const val CIRCLE = "relogio_circulo"
    const val SECONDS = "relogio_segundos"
    const val REVISION = "painel_liquido_rev"

    @Volatile var blur = 14
    @Volatile var dim = 25
    @Volatile var refraction = 60
    @Volatile var effect = ScrollFx.DEFAULT
    @Volatile var duration = 500
    @Volatile var always = false
    @Volatile var circle = false
    @Volatile var seconds = false

    fun load(get: (String, Int) -> Int) {
        blur = get(BLUR, 14)
        dim = get(DIM, 25)
        refraction = get(REFRACTION, 60)
        effect = get(EFFECT, ScrollFx.DEFAULT)
        duration = get(DURATION, 500).coerceAtLeast(100)
        always = get(ALWAYS, 0) == 1
        circle = get(CIRCLE, 0) == 1
        seconds = get(SECONDS, 0) == 1
    }
}

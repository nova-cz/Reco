package com.fcc.reco.domain

/** Reglas de la revisión de anuncios (el servidor aplica las suyas en `moderar_anuncio`). */
object ReglasModeracion {
    const val LARGO_MOTIVO = 200

    private val saltosYControles = Regex("[\\p{Cc}\\s\\u2028\\u2029]+")
    /** Marcas invisibles que cambian el orden o esconden texto (se conserva U+200D, que une emojis). */
    private val invisibles = Regex("[\\u200B\\u200C\\u200E\\u200F\\u202A-\\u202E\\u2060-\\u2069\\uFEFF]")

    /** Texto escrito por un estudiante, tal como se le muestra a quien modera: sin forma de fingir otras líneas. */
    fun enUnaLinea(texto: String): String = texto.replace(invisibles, "").replace(saltosYControles, " ").trim()

    fun motivoValido(motivo: String): Boolean = motivo.isNotBlank() && motivo.trim().length <= LARGO_MOTIVO

    /** Sin servidor no hay cuentas de moderador: la demo los simula en los builds de debug. */
    fun moderaEnDemo(esDebug: Boolean): Boolean = esDebug
}

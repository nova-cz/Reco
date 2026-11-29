package com.fcc.reco.domain

/** Reglas de la revisión de anuncios (el servidor aplica las suyas en `moderar_anuncio`). */
object ReglasModeracion {
    const val LARGO_MOTIVO = 200

    fun motivoValido(motivo: String): Boolean = motivo.isNotBlank() && motivo.trim().length <= LARGO_MOTIVO

    /** Sin servidor no hay cuentas de moderador: la demo los simula en los builds de debug. */
    fun moderaEnDemo(esDebug: Boolean): Boolean = esDebug
}

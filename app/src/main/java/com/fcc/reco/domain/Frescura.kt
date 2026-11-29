package com.fcc.reco.domain

/** Evita volver a pedir los datos del servidor si se acaban de leer (cambiar de pestaña no debe repetir todo). */
class Frescura(private val intervaloMs: Long) {
    private var ultima: Long? = null

    fun hayQueLeer(ahora: Long): Boolean = ultima.let { it == null || ahora - it >= intervaloMs }

    fun leido(ahora: Long) { ultima = ahora }

    fun olvidar() { ultima = null }
}

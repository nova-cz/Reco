package com.fcc.reco.data.model

/** Aviso de un estudiante sobre un anuncio, un perfil o uno de sus pedidos (tabla `reportes`). */
data class Reporte(
    /** Nombre corto del vendedor reportado. */
    val vendedor: String,
    val productoId: Int? = null,
    val pedidoId: Int? = null,
    val motivo: String,
    val comentario: String
) {
    /** A qué apunta: el anuncio (aunque se reporte desde su pedido) o el perfil del vendedor. */
    val objetivo: String get() = productoId?.let { "anuncio:$it" } ?: "perfil:$vendedor"
}

package com.fcc.reco.data.model

/** Lo que ve el moderador de un anuncio en revisión. */
data class AnuncioPorRevisar(
    val id: Int,
    val titulo: String,
    val categoria: Categoria,
    val vendedor: String,
    val precio: Int,
    val precioReferencia: Int,
    val grado: Grado,
    val color: String,
    val saludBateria: Int?,
    /** Últimos 4 dígitos del IMEI o número de serie. */
    val identificador: String,
    val accesorios: String,
    val descripcion: String?,
    val fotos: List<String>,
    /** Precio fuera del 30 %–100 % de la referencia. */
    val revisionManual: Boolean,
    val pideCertificado: Boolean,
    /** Motivos de los reportes pendientes. */
    val reportes: List<String>
)

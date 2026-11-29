package com.fcc.reco.data.model

enum class EstadoPropuesta { PENDIENTE, ACEPTADA, REEMPLAZADA }

/** Cambio de cita que propone una de las dos partes de un pedido. */
data class Propuesta(val punto: String, val horario: String, val estado: EstadoPropuesta)

/** Mensaje de la conversación de un pedido (solo texto; puede llevar una propuesta de cambio). */
data class Mensaje(
    val id: Int,
    val pedidoId: Int,
    val mio: Boolean,
    val autor: String,
    val texto: String,
    val propuesta: Propuesta?,
    val creado: Long
)

/** Conversación con un reporte pendiente, como la ve quien modera. */
data class ConversacionReportada(
    val pedidoId: Int,
    val equipo: String,
    val comprador: String,
    val vendedor: String,
    /** "Comprador · motivo: comentario" por cada reporte. */
    val motivos: List<String>,
    /** En los mensajes, `mio` indica que los escribió quien compró. */
    val mensajes: List<Mensaje>
)

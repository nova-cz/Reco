package com.fcc.reco.domain

import com.fcc.reco.data.model.EstadoPedido
import com.fcc.reco.data.model.EstadoPropuesta
import com.fcc.reco.data.model.Mensaje

/** Reglas de la conversación de un pedido (la base aplica las mismas en `enviar_mensaje`, `proponer_cambio` y `aceptar_cambio`). */
object ReglasChat {
    const val LARGO_MAXIMO = 300

    enum class ErrorPropuesta { INCOMPLETA, NO_PERMITIDA, IGUAL }

    fun textoValido(texto: String): Boolean = texto.trim().length in 1..LARGO_MAXIMO

    /** Se puede escribir hasta que el pedido se confirma o se cancela; después queda de solo lectura. */
    fun abierto(estado: EstadoPedido): Boolean = estado != EstadoPedido.LIBERADO && estado != EstadoPedido.CANCELADO

    /** Cambiar punto u hora solo tiene sentido antes de la entrega. */
    fun puedeProponer(estado: EstadoPedido): Boolean = estado == EstadoPedido.PAGADO_RETENIDO

    fun puedeAceptar(mensaje: Mensaje, estado: EstadoPedido): Boolean =
        puedeProponer(estado) && !mensaje.mio && mensaje.propuesta?.estado == EstadoPropuesta.PENDIENTE

    /** Null si la propuesta se puede enviar. */
    fun errorDePropuesta(
        punto: String?, horario: String?, puntos: List<String>, horarios: List<String>, puntoActual: String, horarioActual: String
    ): ErrorPropuesta? = when {
        punto == null || horario == null -> ErrorPropuesta.INCOMPLETA
        punto !in puntos || horario !in horarios -> ErrorPropuesta.NO_PERMITIDA
        punto == puntoActual && horario == horarioActual -> ErrorPropuesta.IGUAL
        else -> null
    }
}

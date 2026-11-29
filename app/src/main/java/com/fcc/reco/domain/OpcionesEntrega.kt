package com.fcc.reco.domain

import com.fcc.reco.data.model.PuntoEntrega

/** Qué se le ofrece al comprador: lo que eligió el vendedor y, si no ha elegido nada, todo. */
object OpcionesEntrega {
    fun puntos(todos: List<PuntoEntrega>, delVendedor: List<String>): List<PuntoEntrega> =
        todos.filter { it.nombre in delVendedor }.ifEmpty { todos }

    fun horarios(delVendedor: List<String>, porDefecto: List<String>): List<String> = delVendedor.ifEmpty { porDefecto }
}

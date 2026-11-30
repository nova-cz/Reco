package com.fcc.reco.ui.comprador

import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import com.fcc.reco.data.Repositorios
import com.fcc.reco.data.model.Producto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine

class DetalleViewModel(handle: SavedStateHandle) : ViewModel() {

    val producto: Producto? = Repositorios.productos.obtenerPorId(handle.get<Int>("productoId") ?: -1)

    val favoritos: StateFlow<Set<Int>> = Repositorios.favoritos.ids

    /** Se vuelve a revisar cuando cambian los pedidos o llegan datos nuevos del servidor. */
    val vendido: Flow<Boolean> = combine(Repositorios.pedidos.pedidos, Repositorios.version) { _, _ ->
        producto != null && Repositorios.productos.estaVendido(producto.id)
    }

    fun alternarFavorito() = producto?.let { Repositorios.favoritos.alternar(it.id) }
}

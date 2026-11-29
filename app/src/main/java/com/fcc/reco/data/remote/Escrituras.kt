package com.fcc.reco.data.remote

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Escrituras que la app guarda en segundo plano (la pantalla ya muestra el cambio). Quien vuelve a leer del servidor
 * espera a que terminen para no pisar el cambio con datos viejos.
 */
class Escrituras(private val alcance: CoroutineScope) {
    private val activas: MutableSet<Job> = ConcurrentHashMap.newKeySet()

    /** Cambia con cada escritura nueva: sirve para saber si hubo alguna mientras se leía. */
    @Volatile
    var marca: Int = 0
        private set

    fun lanzar(accion: suspend () -> Unit) {
        marca++
        val trabajo = alcance.launch { accion() }
        activas += trabajo
        trabajo.invokeOnCompletion { activas -= trabajo }
    }

    suspend fun esperar() = activas.toList().joinAll()
}

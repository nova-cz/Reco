package com.fcc.reco.data.remote

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class EscriturasTest {

    @Test fun esperarNoTerminaHastaQueSeGuardaLoPendiente() = runBlocking {
        val escrituras = Escrituras(CoroutineScope(Dispatchers.Unconfined))
        val servidor = CompletableDeferred<Unit>()
        val pasos = mutableListOf<String>()
        escrituras.lanzar { servidor.await(); pasos += "guardado" }
        val lectura = launch(start = CoroutineStart.UNDISPATCHED) { escrituras.esperar(); pasos += "lectura" }
        assertEquals(emptyList<String>(), pasos)
        servidor.complete(Unit)
        lectura.join()
        assertEquals(listOf("guardado", "lectura"), pasos)
    }

    @Test fun cadaEscrituraCambiaLaMarca() = runBlocking {
        val escrituras = Escrituras(CoroutineScope(Dispatchers.Unconfined))
        val antes = escrituras.marca
        escrituras.lanzar { }
        assertEquals(antes + 1, escrituras.marca)
    }
}

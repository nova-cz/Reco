package com.fcc.reco.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrescuraTest {

    @Test fun laPrimeraVezSiempreSeLee() {
        assertTrue(Frescura(intervaloMs = 3_000).hayQueLeer(ahora = 10))
    }

    @Test fun reciénLeidoNoSeRepiteHastaQuePaseElIntervalo() {
        val frescura = Frescura(intervaloMs = 3_000)
        frescura.leido(ahora = 10_000)
        assertFalse(frescura.hayQueLeer(ahora = 11_000))
        assertTrue(frescura.hayQueLeer(ahora = 13_000))
    }

    @Test fun alOlvidarSeVuelveALeer() {
        val frescura = Frescura(intervaloMs = 3_000)
        frescura.leido(ahora = 10_000)
        frescura.olvidar()
        assertTrue(frescura.hayQueLeer(ahora = 10_001))
    }
}

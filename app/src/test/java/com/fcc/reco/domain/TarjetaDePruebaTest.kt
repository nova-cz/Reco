package com.fcc.reco.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** El pago es simulado: solo se acepta la tarjeta de prueba, para que nadie escriba una tarjeta real. */
class TarjetaDePruebaTest {
    @Test fun soloLaTarjetaDePrueba() {
        assertTrue(ValidadorPago.numeroValido("4242 4242 4242 4242"))
        assertTrue(ValidadorPago.numeroValido("4242424242424242"))
        // Pasa Luhn, pero no es la de prueba.
        assertFalse(ValidadorPago.numeroValido("4111 1111 1111 1111"))
        assertFalse(ValidadorPago.numeroValido("4242 4242 4242 424"))
        assertFalse(ValidadorPago.numeroValido("4242-4242-4242-4242a"))
    }
}

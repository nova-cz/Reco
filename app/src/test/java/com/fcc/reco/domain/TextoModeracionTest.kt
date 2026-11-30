package com.fcc.reco.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TextoModeracionTest {
    @Test fun unMotivoNoPuedeFingirOtrasLineas() {
        assertEquals("Otro: hola • Vendedor · inventado", ReglasModeracion.enUnaLinea("Otro: hola\n\n• Vendedor · inventado"))
        assertEquals("a b c", ReglasModeracion.enUnaLinea("  a\r\n\tb c  "))
    }

    @Test fun quitaCaracteresQueCambianElOrdenDelTexto() {
        assertEquals("pago por fuera", ReglasModeracion.enUnaLinea("pago ‮por​ fuera\u0000"))
        assertEquals("¿Todo bien? 👍", ReglasModeracion.enUnaLinea("¿Todo bien? 👍"))
    }
}

package com.fcc.reco.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModeracionTest {
    @Test fun elRechazoNecesitaMotivo() {
        assertFalse(ReglasModeracion.motivoValido("   "))
        assertTrue(ReglasModeracion.motivoValido("Fotos borrosas"))
        assertFalse(ReglasModeracion.motivoValido("a".repeat(201)))
    }

    @Test fun enLaDemoSoloSeModeraEnDebug() {
        assertTrue(ReglasModeracion.moderaEnDemo(esDebug = true))
        assertFalse(ReglasModeracion.moderaEnDemo(esDebug = false))
    }
}

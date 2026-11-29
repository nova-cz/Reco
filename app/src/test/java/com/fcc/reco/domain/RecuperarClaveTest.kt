package com.fcc.reco.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecuperarClaveTest {

    @Test fun sinSmtpNoSeOfrece() {
        assertFalse(ValidadorAcceso.ofreceRecuperarClave(smtpActivo = false, usaNube = true, esRegistro = false))
    }

    @Test fun soloAlIniciarSesionConCuentaReal() {
        assertTrue(ValidadorAcceso.ofreceRecuperarClave(smtpActivo = true, usaNube = true, esRegistro = false))
        assertFalse(ValidadorAcceso.ofreceRecuperarClave(smtpActivo = true, usaNube = true, esRegistro = true))
        // La demo no tiene contraseñas que recuperar.
        assertFalse(ValidadorAcceso.ofreceRecuperarClave(smtpActivo = true, usaNube = false, esRegistro = false))
    }
}

package com.fcc.reco.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class FalloCuentaTest {
    @Test fun traduceLosCodigosDeSupabaseAuth() {
        assertEquals(FalloCuenta.CODIGO, FalloCuenta.de("otp_expired"))
        assertEquals(FalloCuenta.ESPERA, FalloCuenta.de("over_email_send_rate_limit"))
        assertEquals(FalloCuenta.YA_EXISTE, FalloCuenta.de("user_already_exists"))
        assertEquals(FalloCuenta.YA_EXISTE, FalloCuenta.de("email_exists"))
        assertEquals(FalloCuenta.DATOS, FalloCuenta.de("invalid_credentials"))
        assertEquals(FalloCuenta.SIN_CONFIRMAR, FalloCuenta.de("email_not_confirmed"))
        assertEquals(FalloCuenta.MISMA_CLAVE, FalloCuenta.de("same_password"))
        assertEquals(FalloCuenta.CLAVE_DEBIL, FalloCuenta.de("weak_password"))
        // Sin código (sin internet) o uno que no se espera.
        assertEquals(FalloCuenta.RED, FalloCuenta.de(null))
        assertEquals(FalloCuenta.RED, FalloCuenta.de("otro_error"))
    }

    @Test fun distingueElEnfriamientoDelLimiteGeneral() {
        // Hace un momento se le mandó un código a esa cuenta: el que llegó sigue sirviendo.
        assertEquals(FalloCuenta.ESPERA, FalloCuenta.de("over_email_send_rate_limit",
            "For security purposes, you can only request this after 59 seconds."))
        // Se acabaron los correos o los intentos: no se creó la cuenta ni salió ningún código.
        assertEquals(FalloCuenta.LIMITE, FalloCuenta.de("over_email_send_rate_limit", "email rate limit exceeded"))
        assertEquals(FalloCuenta.LIMITE, FalloCuenta.de("over_request_rate_limit"))
    }
}

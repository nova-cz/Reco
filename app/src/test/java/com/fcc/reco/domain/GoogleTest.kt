package com.fcc.reco.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleTest {

    @Test fun elBotonSoloSaleConSupabaseYGoogleActivado() {
        assertTrue(ValidadorAcceso.ofreceGoogle(googleActivo = true, usaNube = true))
        assertFalse(ValidadorAcceso.ofreceGoogle(googleActivo = false, usaNube = true))
        assertFalse(ValidadorAcceso.ofreceGoogle(googleActivo = true, usaNube = false))
    }

    @Test fun elNombreDeGoogleQuedaEnNombreYPrimerApellido() {
        assertEquals("Miguel Cruz", ValidadorAcceso.nombreDeCuenta("Miguel Angel Cruz Reyes", "x858@gmail.com"))
        assertEquals("Ana Paz", ValidadorAcceso.nombreDeCuenta("Ana Paz Ríos", "x@gmail.com"))
        assertEquals("Ana Paz", ValidadorAcceso.nombreDeCuenta("  Ana   Paz ", "x@gmail.com"))
        assertEquals("Ana", ValidadorAcceso.nombreDeCuenta("Ana", "x@gmail.com"))
    }

    @Test fun sinNombreDeGoogleSaleDelCorreo() {
        assertEquals("Miguel Cruz", ValidadorAcceso.nombreDeCuenta(null, "miguel.cruzre@alumno.buap.mx"))
        assertEquals("Miguel Cruz", ValidadorAcceso.nombreDeCuenta("   ", "miguel.cruzre@alumno.buap.mx"))
    }
}

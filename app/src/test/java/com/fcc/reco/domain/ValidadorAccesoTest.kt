package com.fcc.reco.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidadorAccesoTest {
    private val dominios = listOf("alumno.buap.mx")

    @Test fun correoValido_aceptaCorreosNormales() {
        assertTrue(ValidadorAcceso.correoValido("miguel.cruz@alumno.buap.mx"))
        assertTrue(ValidadorAcceso.correoValido("  ana@gmail.com "))
    }

    @Test fun correoValido_rechazaMalFormados() {
        assertFalse(ValidadorAcceso.correoValido(""))
        assertFalse(ValidadorAcceso.correoValido("sin-arroba"))
        assertFalse(ValidadorAcceso.correoValido("a@b"))
    }

    @Test fun esInstitucional_validaElDominio() {
        assertTrue(ValidadorAcceso.esInstitucional("a@alumno.buap.mx", dominios))
        assertTrue(ValidadorAcceso.esInstitucional("A@ALUMNO.BUAP.MX", dominios))
        assertFalse(ValidadorAcceso.esInstitucional("a@gmail.com", dominios))
        assertFalse(ValidadorAcceso.esInstitucional("a@otro.alumno.buap.mx.falso.com", dominios))
        assertFalse(ValidadorAcceso.esInstitucional("alumno.buap.mx", dominios))
    }

    @Test fun nombreDesdeCorreo_capitalizaPartes() {
        assertEquals("Miguel Cruz", ValidadorAcceso.nombreDesdeCorreo("miguel.cruz@alumno.buap.mx"))
        assertEquals("Estudiante", ValidadorAcceso.nombreDesdeCorreo("@x.com"))
    }

    @Test fun nombreDesdeCorreo_buapQuitaLasLetrasDelSegundoApellido() {
        assertEquals("Miguel Cruz", ValidadorAcceso.nombreDesdeCorreo("miguel.cruzre@alumno.buap.mx"))
        assertEquals("Juan Perez", ValidadorAcceso.nombreDesdeCorreo(" Juan.PerezLo@Alumno.BUAP.mx "))
        assertEquals("Ana Paz", ValidadorAcceso.nombreDesdeCorreo("ana.pazre@alumno.buap.mx"))
        assertEquals("Miguel Cruz", ValidadorAcceso.nombreDesdeCorreo("miguel.cruzre2@alumno.buap.mx"))
    }

    @Test fun nombreDesdeCorreo_soloNombreYPrimerApellido() {
        assertEquals("Juan Perez", ValidadorAcceso.nombreDesdeCorreo("juan.perez.lopez@gmail.com"))
        // Fuera de la BUAP el apellido no se recorta.
        assertEquals("Miguel Cruzre", ValidadorAcceso.nombreDesdeCorreo("miguel.cruzre@gmail.com"))
        // Un nombre solo lleva letras: con la matrícula no hay nombre que sacar.
        assertEquals("Estudiante", ValidadorAcceso.nombreDesdeCorreo("202012345@alumno.buap.mx"))
        assertEquals("Ana Paz", ValidadorAcceso.nombreDesdeCorreo("ana99.paz+uni@gmail.com"))
    }

    @Test fun nombreDeCuenta_dejaSoloLetras() {
        assertEquals("Juan Pérez", ValidadorAcceso.nombreDeCuenta("\"Juan\" Pérez 😀", "jp@gmail.com"))
        listOf("Juan (JP) \"Pérez\" 😀", "12345", "   ", "Ana-María O'Neil").forEach {
            val nombre = ValidadorAcceso.nombreDeCuenta(it, "ana.paz@gmail.com")
            assertTrue(nombre, nombre.all { c -> c.isLetter() || c == ' ' } && nombre.isNotBlank())
        }
    }

    @Test fun nombreCorregido_arreglaElNombreGuardadoConElFormatoAnterior() {
        assertEquals("Miguel Cruz", ValidadorAcceso.nombreCorregido("Miguel Cruzre", "miguel.cruzre@alumno.buap.mx"))
        // Un nombre que no salió del correo se respeta.
        assertEquals("Miguel Ángel Cruz", ValidadorAcceso.nombreCorregido("Miguel Ángel Cruz", "miguel.cruzre@alumno.buap.mx"))
        assertEquals("Miguel Cruz", ValidadorAcceso.nombreCorregido("Miguel Cruz", "miguel.cruzre@alumno.buap.mx"))
    }

    @Test
    fun correoInstitucionalConFormatoBuap() {
        assertTrue(ValidadorAcceso.correoInstitucionalValido("miguel.cruzre@alumno.buap.mx"))
        assertTrue(ValidadorAcceso.correoInstitucionalValido("202012345@alumno.buap.mx"))
        assertTrue(ValidadorAcceso.correoInstitucionalValido("  Miguel.Cruzre@Alumno.BUAP.mx "))
        assertFalse(ValidadorAcceso.correoInstitucionalValido("miguel..cruzre@alumno.buap.mx"))
        assertFalse(ValidadorAcceso.correoInstitucionalValido(".miguel@alumno.buap.mx"))
        assertFalse(ValidadorAcceso.correoInstitucionalValido("miguel.@alumno.buap.mx"))
        assertFalse(ValidadorAcceso.correoInstitucionalValido("miguel_cruz@alumno.buap.mx"))
        assertFalse(ValidadorAcceso.correoInstitucionalValido("miguel@gmail.com"))
        assertFalse(ValidadorAcceso.correoInstitucionalValido("miguel@alumno.buap.mx.falso.com"))
        assertFalse(ValidadorAcceso.correoInstitucionalValido("@alumno.buap.mx"))
    }
}

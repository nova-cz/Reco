package com.fcc.reco.domain

import com.fcc.reco.data.model.PuntoEntrega
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EntregaVendedorTest {

    @Test fun combinaDiasYHorasEnOrdenDeLaSemana() {
        assertEquals(
            listOf("Lun 11:00", "Lun 16:00", "Mié 11:00", "Mié 16:00"),
            HorariosEntrega.combinar(setOf("Mié", "Lun"), setOf("16:00", "11:00"))
        )
        assertEquals(emptyList<String>(), HorariosEntrega.combinar(emptySet(), setOf("11:00")))
    }

    @Test fun separaLosHorariosGuardados() {
        val slots = listOf("Lun 11:00", "Mié 16:00")
        assertEquals(setOf("Lun", "Mié"), HorariosEntrega.dias(slots))
        assertEquals(setOf("11:00", "16:00"), HorariosEntrega.horas(slots))
    }

    @Test fun lasFranjasDelRegistroSeVuelvenHoras() {
        assertEquals(listOf("Lun 11:00", "Lun 16:00"), HorariosEntrega.porFranjas(listOf("Lun"), listOf("Mañana", "Tarde")))
        assertEquals(listOf("Vie 16:00"), HorariosEntrega.porFranjas(listOf("Vie"), listOf("Tarde")))
    }

    @Test fun respuestasDeLasPreguntasRapidas() {
        assertEquals("En Biblioteca Central", HorariosEntrega.textoPuntos(listOf("Biblioteca Central")))
        assertEquals(
            "En Biblioteca Central, Cafetería FCC o Comedor universitario",
            HorariosEntrega.textoPuntos(listOf("Biblioteca Central", "Cafetería FCC", "Comedor universitario"))
        )
        assertEquals("Lun y Mié: 11:00 y 16:00", HorariosEntrega.texto(listOf("Lun 11:00", "Lun 16:00", "Mié 11:00", "Mié 16:00")))
        // Si no es la misma hora todos los días, se listan tal cual.
        assertEquals("Lun 11:00 y Mar 13:00", HorariosEntrega.texto(listOf("Lun 11:00", "Mar 13:00")))
    }

    @Test fun enComprarSoloSalenLosPuntosYHorariosDelVendedor() {
        val todos = listOf(PuntoEntrega("A", ""), PuntoEntrega("B", ""), PuntoEntrega("C", ""))
        assertEquals(listOf("B", "C"), OpcionesEntrega.puntos(todos, listOf("C", "B")).map { it.nombre }.sorted())
        assertEquals(3, OpcionesEntrega.puntos(todos, emptyList()).size)
        assertEquals(3, OpcionesEntrega.puntos(todos, listOf("Punto que ya no existe")).size)
        assertEquals(listOf("Mar 12:00"), OpcionesEntrega.horarios(listOf("Mar 12:00"), listOf("Lun 11:00")))
        assertEquals(listOf("Lun 11:00"), OpcionesEntrega.horarios(emptyList(), listOf("Lun 11:00")))
    }

    @Test fun nombreYTelefonoDeMisDatos() {
        assertTrue(ValidadorVendedor.nombreValido("Miguel Cruz"))
        assertTrue(ValidadorVendedor.nombreValido("  María José Ñúñez  "))
        assertFalse(ValidadorVendedor.nombreValido("  "))
        assertFalse(ValidadorVendedor.nombreValido("Al"))
        assertFalse(ValidadorVendedor.nombreValido("12345"))
        assertFalse(ValidadorVendedor.nombreValido("a".repeat(61)))
        // El teléfono es obligatorio solo para quien vende.
        assertTrue(ValidadorVendedor.telefonoDePerfilValido("", esVendedor = false))
        assertFalse(ValidadorVendedor.telefonoDePerfilValido("", esVendedor = true))
        assertFalse(ValidadorVendedor.telefonoDePerfilValido("12345", esVendedor = false))
        assertTrue(ValidadorVendedor.telefonoDePerfilValido("222 123 4567", esVendedor = true))
    }

    @Test fun clabeDeDieciochoDigitos() {
        assertTrue(ValidadorVendedor.clabeValida("012 180 01234567891 4"))
        assertFalse(ValidadorVendedor.clabeValida("01218001234567891"))
        assertFalse(ValidadorVendedor.clabeValida("0121800123456789145"))
        assertFalse(ValidadorVendedor.clabeValida("01218001234567891X"))
    }
}

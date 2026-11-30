package com.fcc.reco.domain

import com.fcc.reco.data.model.Calificacion
import com.fcc.reco.data.model.Reputacion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalificacionTest {

    @Test
    fun conTresEstrellasOMenosElComentarioEsObligatorio() {
        assertFalse(Calificacion.comentarioValido(3, ""))
        assertFalse(Calificacion.comentarioValido(1, "   "))
        assertTrue(Calificacion.comentarioValido(2, "No llegó a la hora"))
    }

    @Test
    fun conCuatroOMasEstrellasElComentarioEsOpcional() {
        assertTrue(Calificacion.comentarioValido(4, ""))
        assertTrue(Calificacion.comentarioValido(5, ""))
    }

    @Test
    fun elComentarioEscritoTieneDeCincoADoscientos() {
        assertFalse(Calificacion.comentarioValido(2, "mal"))
        assertFalse(Calificacion.comentarioValido(5, "ok"))
        assertFalse(Calificacion.comentarioValido(5, "a".repeat(201)))
        assertTrue(Calificacion.comentarioValido(5, "Muy bien"))
    }

    @Test
    fun sinCalificacionesNoHayPromedioQueMostrar() {
        assertEquals(null, Reputacion.visible(null))
        assertEquals(null, Reputacion.visible(0.0))
        assertEquals(4.5, Reputacion.visible(4.5))
    }
}

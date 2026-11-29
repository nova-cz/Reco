package com.fcc.reco.ui

import com.fcc.reco.ui.comun.mostrarCompleta
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EncajeFotoTest {

    @Test
    fun una_foto_vertical_en_la_tarjeta_se_muestra_completa() {
        assertTrue(mostrarCompleta(anchoFoto = 710, altoFoto = 1280, anchoVista = 400, altoVista = 320))
    }

    @Test
    fun una_foto_muy_ancha_se_muestra_completa() {
        assertTrue(mostrarCompleta(anchoFoto = 1280, altoFoto = 440, anchoVista = 400, altoVista = 320))
    }

    @Test
    fun una_foto_de_proporcion_parecida_llena_el_recuadro() {
        assertFalse(mostrarCompleta(anchoFoto = 1280, altoFoto = 960, anchoVista = 400, altoVista = 320))
        assertFalse(mostrarCompleta(anchoFoto = 1280, altoFoto = 960, anchoVista = 190, altoVista = 190))
    }

    @Test
    fun sin_medidas_llena_el_recuadro() {
        assertFalse(mostrarCompleta(anchoFoto = 710, altoFoto = 1280, anchoVista = 0, altoVista = 0))
    }
}

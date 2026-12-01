package com.fcc.reco.ui

import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import com.fcc.reco.ui.comun.CuadriculaProductos
import org.junit.Assert.assertEquals
import org.junit.Test

class CuadriculaTest {
    @Test fun dosTarjetasSeIgualanDeAltura() {
        assertEquals(MATCH_PARENT, CuadriculaProductos.altoDeColumna(igualarAlturas = true, enLaFila = 2))
        assertEquals(WRAP_CONTENT, CuadriculaProductos.altoDeColumna(igualarAlturas = false, enLaFila = 2))
    }

    /** Sola en su fila no tiene con quién igualarse: con MATCH_PARENT la fila toma el alto del hueco y desaparece. */
    @Test fun unaTarjetaSolaMideLoQueSuContenido() {
        assertEquals(WRAP_CONTENT, CuadriculaProductos.altoDeColumna(igualarAlturas = true, enLaFila = 1))
    }
}

package com.fcc.reco.domain

import com.fcc.reco.data.model.VendedorResumen
import org.junit.Assert.assertEquals
import org.junit.Test

class SobreVendedorTest {
    private val vendedor = VendedorResumen("Bruno S.", "Ing. Mecatrónica", "BUAP", 0.0, 0)

    @Test fun muestraLoQueEscribioElVendedor() {
        assertEquals("Vendo lo que ya no uso.", vendedor.copy(acerca = "Vendo lo que ya no uso.").sobre("plantilla"))
    }

    @Test fun siNoEscribioNadaNoSeInventaUnTexto() {
        assertEquals("", vendedor.copy(acerca = "").sobre("plantilla"))
    }

    @Test fun losVendedoresSimuladosUsanLaPlantilla() {
        assertEquals("plantilla", vendedor.sobre("plantilla"))
    }
}

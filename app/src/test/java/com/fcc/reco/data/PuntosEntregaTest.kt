package com.fcc.reco.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** La app, la demo y el seed usan la misma lista de puntos seguros. */
class PuntosEntregaTest {
    private val nombres = DatosSimulados.puntosEntrega.map { it.nombre }

    @Test fun sonLasFacultadesDeCiudadUniversitariaYElCcu() {
        assertEquals(15, nombres.size)
        assertEquals(14, nombres.count { it.startsWith("Facultad de ") })
        assertTrue("Facultad de Ciencias de la Computación" in nombres)
        assertEquals("Complejo Cultural Universitario (CCU)", nombres.last())
        assertEquals(nombres.size, nombres.toSet().size)
    }

    @Test fun elSeedYElCatalogoUsanSoloEsosPuntos() {
        val base = File("../scripts/seed_base.sql").readText()
        DatosSimulados.puntosEntrega.forEach { assertTrue(it.nombre, "('${it.nombre}'" in base) }
        CatalogoAssets.leerCatalogo(File("src/main/assets/${CatalogoAssets.CATALOGO}").readText()).vendedores.forEach { v ->
            assertTrue(v.nombre, v.puntos.isNotEmpty() && v.puntos.all { it in nombres })
        }
    }
}

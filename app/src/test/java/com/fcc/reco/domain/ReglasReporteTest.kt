package com.fcc.reco.domain

import com.fcc.reco.data.model.Reporte
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReglasReporteTest {

    private fun reporte(producto: Int? = null, pedido: Int? = null, vendedor: String = "Vale O.") =
        Reporte(vendedor = vendedor, productoId = producto, pedidoId = pedido, motivo = "Otro", comentario = "x")

    @Test fun hayQueElegirMotivoYOtroPideComentario() {
        assertFalse(ReglasReporte.completo(null, "algo"))
        assertTrue(ReglasReporte.completo("Parece robado o falso", ""))
        assertFalse(ReglasReporte.completo(ReglasReporte.OTRO, "   "))
        assertTrue(ReglasReporte.completo(ReglasReporte.OTRO, "Me pidió pagar por fuera"))
        assertFalse(ReglasReporte.completo(ReglasReporte.OTRO, "feo"))
        assertFalse(ReglasReporte.completo("Parece robado o falso", "Dice \"nuevo\" y no lo es"))
        assertFalse(ReglasReporte.completo("Parece robado o falso", "a".repeat(501)))
    }

    @Test fun unReportePorPersonaYObjetivo() {
        assertEquals(reporte(producto = 5).objetivo, reporte(producto = 5, pedido = 9).objetivo)
        assertFalse(reporte(producto = 5).objetivo == reporte(producto = 6).objetivo)
        assertFalse(reporte(vendedor = "Vale O.").objetivo == reporte(producto = 5).objetivo)
    }

    @Test fun conTresPersonasDistintasElAnuncioVuelveARevision() {
        assertFalse(ReglasReporte.vuelveARevision(listOf("a", "b")))
        assertFalse(ReglasReporte.vuelveARevision(listOf("a", "a", "b")))
        assertTrue(ReglasReporte.vuelveARevision(listOf("a", "b", "c")))
    }
}

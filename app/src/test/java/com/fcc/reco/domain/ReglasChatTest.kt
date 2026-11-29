package com.fcc.reco.domain

import com.fcc.reco.data.model.EstadoPedido
import com.fcc.reco.data.model.EstadoPropuesta
import com.fcc.reco.data.model.Mensaje
import com.fcc.reco.data.model.Propuesta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReglasChatTest {

    private fun propuesta(mio: Boolean, estado: EstadoPropuesta = EstadoPropuesta.PENDIENTE) =
        Mensaje(1, 7, mio, "Vale O.", "Propongo…", Propuesta("Cafetería FCC", "Mar 13:00", estado), 0)

    @Test fun textoDeUnoATrescientosCaracteres() {
        assertFalse(ReglasChat.textoValido("   "))
        assertTrue(ReglasChat.textoValido("¿Llevas el cargador?"))
        assertTrue(ReglasChat.textoValido("  " + "a".repeat(300) + "  "))
        assertFalse(ReglasChat.textoValido("a".repeat(301)))
    }

    @Test fun seCierraAlConfirmarOCancelar() {
        assertTrue(ReglasChat.abierto(EstadoPedido.PAGADO_RETENIDO))
        assertTrue(ReglasChat.abierto(EstadoPedido.ENTREGADO))
        assertTrue(ReglasChat.abierto(EstadoPedido.EN_RECLAMO))
        assertFalse(ReglasChat.abierto(EstadoPedido.LIBERADO))
        assertFalse(ReglasChat.abierto(EstadoPedido.CANCELADO))
    }

    @Test fun laCitaSoloCambiaAntesDeEntregar() {
        assertTrue(ReglasChat.puedeProponer(EstadoPedido.PAGADO_RETENIDO))
        assertFalse(ReglasChat.puedeProponer(EstadoPedido.ENTREGADO))
        assertFalse(ReglasChat.puedeProponer(EstadoPedido.LIBERADO))
    }

    @Test fun soloLaOtraPersonaAceptaUnaPropuestaPendiente() {
        val estado = EstadoPedido.PAGADO_RETENIDO
        assertTrue(ReglasChat.puedeAceptar(propuesta(mio = false), estado))
        assertFalse(ReglasChat.puedeAceptar(propuesta(mio = true), estado))
        assertFalse(ReglasChat.puedeAceptar(propuesta(mio = false, EstadoPropuesta.REEMPLAZADA), estado))
        assertFalse(ReglasChat.puedeAceptar(propuesta(mio = false, EstadoPropuesta.ACEPTADA), estado))
        assertFalse(ReglasChat.puedeAceptar(propuesta(mio = false), EstadoPedido.ENTREGADO))
        assertFalse(ReglasChat.puedeAceptar(Mensaje(2, 7, false, "x", "hola", null, 0), estado))
    }

    @Test fun laPropuestaDebeEstarEntreLasOpcionesYSerDistinta() {
        val puntos = listOf("Biblioteca Central", "Cafetería FCC")
        val horarios = listOf("Lun 11:00", "Mar 13:00")
        fun error(punto: String?, hora: String?) = ReglasChat.errorDePropuesta(punto, hora, puntos, horarios, "Biblioteca Central", "Lun 11:00")
        assertEquals(null, error("Cafetería FCC", "Lun 11:00"))
        assertEquals(null, error("Biblioteca Central", "Mar 13:00"))
        assertEquals(ReglasChat.ErrorPropuesta.INCOMPLETA, error(null, "Mar 13:00"))
        assertEquals(ReglasChat.ErrorPropuesta.NO_PERMITIDA, error("Comedor universitario", "Lun 11:00"))
        assertEquals(ReglasChat.ErrorPropuesta.NO_PERMITIDA, error("Cafetería FCC", "Vie 10:00"))
        assertEquals(ReglasChat.ErrorPropuesta.IGUAL, error("Biblioteca Central", "Lun 11:00"))
    }
}

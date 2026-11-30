package com.fcc.reco.domain

import com.fcc.reco.domain.ErrorCampo.CARACTERES
import com.fcc.reco.domain.ErrorCampo.CORTO
import com.fcc.reco.domain.ErrorCampo.DIGITOS
import com.fcc.reco.domain.ErrorCampo.DOS_PALABRAS
import com.fcc.reco.domain.ErrorCampo.ESPACIOS
import com.fcc.reco.domain.ErrorCampo.FORMATO
import com.fcc.reco.domain.ErrorCampo.FUERA_DE_RANGO
import com.fcc.reco.domain.ErrorCampo.LARGO
import com.fcc.reco.domain.ErrorCampo.NO_COINCIDE
import com.fcc.reco.domain.ErrorCampo.NO_INSTITUCIONAL
import com.fcc.reco.domain.ErrorCampo.VACIO
import org.junit.Assert.assertEquals
import org.junit.Test

class CamposTest {
    private fun sirve(vararg errores: ErrorCampo?) = errores.forEach { assertEquals(null, it) }

    @Test fun correoConFormatoValidoYSinEspacios() {
        sirve(Campos.correo("miguel.cruz@alumno.buap.mx"), Campos.correo("Ana+uni@Gmail.com"), Campos.correo("202012345@alumno.buap.mx"))
        assertEquals(VACIO, Campos.correo(""))
        assertEquals(ESPACIOS, Campos.correo(" ana@gmail.com"))
        assertEquals(ESPACIOS, Campos.correo("ana@gmail.com "))
        listOf("ana", "a@b", "ana@@gmail.com", "ana perez@gmail.com", "ana..p@gmail.com", ".ana@gmail.com",
            "ana.@gmail.com", "ana@gmail..com", "ana@-gmail.com", "\"ana\"@gmail.com", "añá@gmail.com", "ana😀@gmail.com")
            .forEach { assertEquals(it, FORMATO, Campos.correo(it)) }
        assertEquals(LARGO, Campos.correo("a".repeat(64) + "@" + "b".repeat(186) + ".com"))
    }

    @Test fun contrasenaDeSeisASetentaYDosSinEspaciosEnLasOrillas() {
        sirve(Campos.clave("secreta1"), Campos.clave("con espacio dentro"), Campos.clave("¡Ñandú!9"))
        assertEquals(VACIO, Campos.clave(""))
        assertEquals(CORTO, Campos.clave("12345"))
        assertEquals(LARGO, Campos.clave("a".repeat(73)))
        assertEquals(ESPACIOS, Campos.clave(" secreta1"))
        assertEquals(ESPACIOS, Campos.clave("secreta1 "))
        sirve(Campos.confirmacion("secreta1", "secreta1"))
        assertEquals(VACIO, Campos.confirmacion("secreta1", ""))
        assertEquals(NO_COINCIDE, Campos.confirmacion("secreta1", "secreta2"))
    }

    @Test fun codigoDeSeisDigitos() {
        sirve(Campos.codigo("012345"))
        assertEquals(VACIO, Campos.codigo(""))
        listOf("12345", "1234567", "12a456", "123 56").forEach { assertEquals(it, DIGITOS, Campos.codigo(it)) }
    }

    @Test fun nombreSoloLetrasYEspaciosConDosPalabras() {
        sirve(Campos.nombre("Miguel Cruz"), Campos.nombre("María José Ñúñez"))
        assertEquals(VACIO, Campos.nombre(""))
        assertEquals(DOS_PALABRAS, Campos.nombre("Miguel"))
        assertEquals(DOS_PALABRAS, Campos.nombre("Miguel "))
        assertEquals(ESPACIOS, Campos.nombre(" Miguel Cruz"))
        assertEquals(ESPACIOS, Campos.nombre("Miguel Cruz "))
        assertEquals(ESPACIOS, Campos.nombre("Miguel  Cruz"))
        listOf("Miguel Cruz2", "Miguel \"Mike\" Cruz", "O'Neil Cruz", "Miguel_Cruz Reyes", "Miguel Cruz 😀", "Miguel\nCruz")
            .forEach { assertEquals(it, CARACTERES, Campos.nombre(it)) }
        assertEquals(LARGO, Campos.nombre("Ana " + "a".repeat(57)))
    }

    @Test fun apodoOpcionalSinSignosRaros() {
        sirve(Campos.apodo(""), Campos.apodo("Vale Tech"), Campos.apodo("Andy_Retro"), Campos.apodo("DiegoGadgets"), Campos.apodo("J.R-99"))
        assertEquals(CORTO, Campos.apodo("a"))
        assertEquals(LARGO, Campos.apodo("a".repeat(25)))
        assertEquals(ESPACIOS, Campos.apodo("Vale "))
        listOf("Va\"le", "Vale😀", "<Vale>", "Vale!", "Va'le", "   x@y").map { it.trim() }
            .forEach { assertEquals(it, CARACTERES, Campos.apodo(it)) }
    }

    @Test fun acercaDeOpcionalYCorto() {
        sirve(Campos.acerca(""), Campos.acerca("Vendo lo que ya no uso. ¡Todo probado!"))
        assertEquals(LARGO, Campos.acerca("a".repeat(161)))
        assertEquals(CARACTERES, Campos.acerca("Hola\u0007"))
    }

    @Test fun telefonoDeDiezDigitos() {
        sirve(Campos.telefono("2221234567"), Campos.telefono("", obligatorio = false))
        assertEquals(VACIO, Campos.telefono(""))
        listOf("222123456", "22212345678", "222 123 4567", "222-123-4567", "222123456a")
            .forEach { assertEquals(it, DIGITOS, Campos.telefono(it)) }
        assertEquals(DIGITOS, Campos.telefono("12345", obligatorio = false))
    }

    @Test fun clabeDeDieciochoDigitos() {
        sirve(Campos.clabe("012180012345678914"))
        assertEquals(VACIO, Campos.clabe(""))
        listOf("01218001234567891", "0121800123456789145", "012 180 012345678914", "01218001234567891X")
            .forEach { assertEquals(it, DIGITOS, Campos.clabe(it)) }
    }

    @Test fun precioNumericoDentroDelRango() {
        val rango = 300..1000
        sirve(Campos.precio("300", rango), Campos.precio("1000", rango))
        assertEquals(VACIO, Campos.precio("", rango))
        listOf("30a", "3.5", "-400", " 400", "1,000").forEach { assertEquals(it, DIGITOS, Campos.precio(it, rango)) }
        assertEquals(FUERA_DE_RANGO, Campos.precio("299", rango))
        assertEquals(FUERA_DE_RANGO, Campos.precio("1001", rango))
        assertEquals(FUERA_DE_RANGO, Campos.precio("99999999999", rango))
    }

    @Test fun bateriaDeUnoACien() {
        sirve(Campos.bateria("1"), Campos.bateria("100"))
        assertEquals(VACIO, Campos.bateria(""))
        assertEquals(DIGITOS, Campos.bateria("9a"))
        assertEquals(FUERA_DE_RANGO, Campos.bateria("0"))
        assertEquals(FUERA_DE_RANGO, Campos.bateria("101"))
    }

    @Test fun descripcionObligatoriaDeVeinteAQuinientos() {
        sirve(Campos.descripcion("a".repeat(20)), Campos.descripcion("a".repeat(500)),
            Campos.descripcion("Laptop usada un año.\nIncluye cargador original."), Campos.descripcion("  Funciona perfecto, sin detalles.  "))
        assertEquals(VACIO, Campos.descripcion("    "))
        assertEquals(CORTO, Campos.descripcion("a".repeat(19)))
        assertEquals(CORTO, Campos.descripcion("   corta      " + " ".repeat(20)))
        assertEquals(LARGO, Campos.descripcion("a".repeat(501)))
        assertEquals(CARACTERES, Campos.descripcion("a".repeat(25) + "\u0000"))
    }

    @Test fun comentarioDeCalificacion() {
        sirve(Campos.comentario("", obligatorio = false), Campos.comentario("Todo bien", obligatorio = true))
        assertEquals(VACIO, Campos.comentario("  ", obligatorio = true))
        assertEquals(CORTO, Campos.comentario("mal", obligatorio = true))
        assertEquals(CORTO, Campos.comentario("ok", obligatorio = false))
        assertEquals(LARGO, Campos.comentario("a".repeat(201), obligatorio = false))
    }

    @Test fun motivoSinComillasSignosRarosNiEmojis() {
        sirve(Campos.motivo("Las fotos están borrosas (2 de 3); súbelas otra vez, ¿sí?"), Campos.motivo("Pide $200 + envío: 50% antes."))
        assertEquals(VACIO, Campos.motivo("  "))
        assertEquals(CORTO, Campos.motivo("mal"))
        assertEquals(LARGO, Campos.motivo("a".repeat(201)))
        listOf("Dice \"nuevo\" y no", "No es 'original'", "Muy mal 😡 equipo", "<script>alert</script>", "Malo {x} equipo", "Dice “nuevo”")
            .forEach { assertEquals(it, CARACTERES, Campos.motivo(it)) }
    }

    @Test fun comentarioDeReporteSigueLasReglasDelMotivo() {
        sirve(Campos.reporte("", obligatorio = false), Campos.reporte("Me pidió pagar por fuera.\nNo acepté.", obligatorio = true))
        assertEquals(VACIO, Campos.reporte("", obligatorio = true))
        assertEquals(CORTO, Campos.reporte("feo", obligatorio = false))
        assertEquals(LARGO, Campos.reporte("a".repeat(501), obligatorio = false))
        assertEquals(CARACTERES, Campos.reporte("Me dijo \"paga ya\"", obligatorio = false))
    }

    @Test fun mensajeDeUnoATrescientos() {
        sirve(Campos.mensaje("Va 👍"), Campos.mensaje("  " + "a".repeat(300) + "  "))
        assertEquals(VACIO, Campos.mensaje("   "))
        assertEquals(LARGO, Campos.mensaje("a".repeat(301)))
    }

    @Test fun correoInstitucionalDelPortal() {
        sirve(Campos.correoInstitucional("miguel.cruzre@alumno.buap.mx"), Campos.correoInstitucional("Miguel.Cruz@Alumno.BUAP.mx"))
        assertEquals(VACIO, Campos.correoInstitucional(""))
        assertEquals(ESPACIOS, Campos.correoInstitucional("ana.paz@alumno.buap.mx "))
        assertEquals(FORMATO, Campos.correoInstitucional("ana.paz"))
        assertEquals(NO_INSTITUCIONAL, Campos.correoInstitucional("ana.paz@gmail.com"))
        assertEquals(NO_INSTITUCIONAL, Campos.correoInstitucional("ana_paz@alumno.buap.mx"))
    }

    @Test fun tarjetaDePruebaFechaFuturaYCvc() {
        sirve(Campos.tarjeta("4242424242424242"), Campos.tarjeta("4242 4242 4242 4242"))
        assertEquals(VACIO, Campos.tarjeta(""))
        assertEquals(FORMATO, Campos.tarjeta("4111111111111111"))
        sirve(Campos.vencimiento("12/30", 2026, 11), Campos.vencimiento("11/26", 2026, 11))
        assertEquals(VACIO, Campos.vencimiento("", 2026, 11))
        assertEquals(FORMATO, Campos.vencimiento("13/30", 2026, 11))
        assertEquals(FORMATO, Campos.vencimiento("1230", 2026, 11))
        assertEquals(FUERA_DE_RANGO, Campos.vencimiento("10/26", 2026, 11))
        sirve(Campos.cvc("123"))
        assertEquals(VACIO, Campos.cvc(""))
        assertEquals(DIGITOS, Campos.cvc("12"))
    }
}

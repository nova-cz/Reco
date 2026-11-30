package com.fcc.reco.data.repository

import com.fcc.reco.data.CatalogoModelos
import com.fcc.reco.data.model.Anuncio
import com.fcc.reco.data.model.Categoria
import com.fcc.reco.data.model.EstadoAnuncio
import com.fcc.reco.data.model.VendedorResumen
import com.fcc.reco.domain.AnuncioBuilder
import com.fcc.reco.domain.ValidadorPublicacion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Lo que se revisa antes de enviar un anuncio (igual con datos simulados y con Supabase). */
class RevisionDeAnuncioTest {
    private val modelo = CatalogoModelos.modelos.first { it.categoria == Categoria.LAPTOPS }
    private val rango = ValidadorPublicacion.rangoPermitido(modelo.precioReferencia)

    private fun borrador(): AnuncioBuilder = AnuncioBuilder().modelo(modelo)
        .identificador("c02 fq6lr9abc").saludBateria(90).precio(rango.last)
        .descripcion("  Laptop cuidada, con su cargador original.  ")
        .agregarFoto("a.jpg").agregarFoto("b.jpg")

    private fun anuncio(b: AnuncioBuilder): Anuncio =
        b.construir("ana@alumno.buap.mx", VendedorResumen("Ana P.", "", "BUAP", 0.0, 0), "Facultad de Ingeniería", EstadoAnuncio.EN_REVISION, 0L)

    private fun revisar(cambio: AnuncioBuilder.() -> AnuncioBuilder) = revisarAnuncio(anuncio(borrador().cambio()), emptySet())

    @Test fun uncompletoPasa() = assertNull(revisarAnuncio(anuncio(borrador()), emptySet()))

    @Test fun laDescripcionEsObligatoriaDeVeinteAQuinientos() {
        assertEquals(ErrorEnvio.DESCRIPCION, revisar { descripcion("") })
        assertEquals(ErrorEnvio.DESCRIPCION, revisar { descripcion("muy corta") })
        assertEquals(ErrorEnvio.DESCRIPCION, revisar { descripcion("a".repeat(501)) })
    }

    @Test fun elPrecioDebeEstarEnElRango() {
        assertEquals(ErrorEnvio.PRECIO, revisar { precio(rango.first - 1) })
        assertEquals(ErrorEnvio.PRECIO, revisar { precio(rango.last + 1) })
        assertEquals(ErrorEnvio.PRECIO, revisar { precio(0) })
        assertNull(revisar { precio(rango.first) })
    }

    @Test fun bateriaFotosEIdentificador() {
        assertEquals(ErrorEnvio.BATERIA, revisar { saludBateria(null) })
        assertEquals(ErrorEnvio.BATERIA, revisar { saludBateria(101) })
        assertEquals(ErrorEnvio.FOTOS, revisar { quitarFoto("a.jpg") })
        assertEquals(ErrorEnvio.ID_FORMATO, revisar { identificador("ab!") })
        assertEquals(ErrorEnvio.ID_DUPLICADO, revisarAnuncio(anuncio(borrador()), setOf("C02FQ6LR9ABC")))
    }

    @Test fun laDescripcionLlegaAlDetalleYSeRetomaDelBorrador() {
        val a = anuncio(borrador())
        assertEquals("Laptop cuidada, con su cargador original.", a.descripcion)
        assertEquals("Laptop cuidada, con su cargador original.", a.comoProducto(esPropio = false).descripcionVendedor)
        assertEquals(a.descripcion, AnuncioBuilder.desde(a).borrador.descripcion)
        assertNull(a.copy(descripcion = "").comoProducto(esPropio = false).descripcionVendedor)
    }
}

package com.fcc.reco.data

import com.fcc.reco.data.model.Categoria
import com.fcc.reco.domain.ValidadorPublicacion
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Publicar ofrece los mismos 48 modelos que el catálogo de prueba, con su precio de referencia. */
class CatalogoModelosTest {

    private val fichas = Json.parseToJsonElement(File("../scripts/catalogo/productos.json").readText()).jsonArray.map { it.jsonObject }

    private fun texto(f: Map<String, kotlinx.serialization.json.JsonElement>, clave: String) = f.getValue(clave).jsonPrimitive.contentOrNull

    @Test fun estanLos48ConSuReferencia() {
        assertEquals(48, CatalogoModelos.modelos.size)
        Categoria.entries.forEach { assertEquals(it.name, 8, CatalogoModelos.deCategoria(it).size) }
        fichas.forEach { f ->
            val m = CatalogoModelos.buscar(texto(f, "marca")!!, texto(f, "modelo")!!)
            assertTrue("falta ${texto(f, "modelo")}", m != null)
            assertEquals(m!!.modelo, f.getValue("referencia").jsonPrimitive.int, m.precioReferencia)
            assertEquals(m.modelo, f.getValue("anio").jsonPrimitive.int, m.anio)
            assertEquals(m.modelo, texto(f, "categoria"), m.categoria.name.lowercase())
            assertEquals(m.modelo, texto(f, "procesador"), m.procesador)
            assertEquals(m.modelo, texto(f, "pantalla"), m.pantalla)
        }
    }

    @Test fun lasOpcionesIncluyenLoQueSePublicaDeCadaModelo() {
        CatalogoAssets.leerCatalogo(File("src/main/assets/${CatalogoAssets.CATALOGO}").readText()).productos.forEach { p ->
            val m = CatalogoModelos.buscar(p.marca, p.modelo)!!
            assertTrue("${p.modelo}: color ${p.color}", p.color in m.colores)
            p.almacenamiento?.let { assertTrue("${p.modelo}: $it", it in m.almacenamientos) }
            p.ram?.let { assertTrue("${p.modelo}: $it", it in m.rams) }
            assertEquals(p.modelo, ValidadorPublicacion.ResultadoPrecio.DENTRO_DE_RANGO, ValidadorPublicacion.evaluarPrecio(p.precio, m.precioReferencia))
        }
    }
}

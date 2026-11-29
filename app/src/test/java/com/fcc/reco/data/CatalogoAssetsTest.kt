package com.fcc.reco.data

import com.fcc.reco.data.model.Categoria
import com.fcc.reco.domain.ValidadorPublicacion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Revisa el catálogo que viaja dentro de la app (lo genera scripts/seed_catalogo.py). */
class CatalogoAssetsTest {

    private val assets = File("src/main/assets")
    private val catalogo = CatalogoAssets.leerCatalogo(File(assets, CatalogoAssets.CATALOGO).readText())
    private val creditos = CatalogoAssets.leerCreditos(File(assets, CatalogoAssets.CREDITOS).readText())

    @Test
    fun hay_ocho_productos_por_categoria() {
        assertEquals(48, catalogo.productos.size)
        Categoria.entries.forEach { c -> assertEquals(c.name, 8, catalogo.productos.count { it.categoria == c }) }
    }

    @Test
    fun los_ids_no_chocan_con_los_anuncios_del_usuario() {
        val ids = catalogo.productos.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all { it in 101..999 })
    }

    @Test
    fun cada_producto_trae_fotos_dentro_de_la_app() {
        catalogo.productos.forEach { p ->
            assertTrue(p.modelo, p.fotos.size in 1..4)
            p.fotos.forEach { ruta ->
                assertTrue(ruta, ruta.startsWith(CatalogoAssets.PREFIJO_FOTO))
                assertTrue(ruta, File(assets, ruta.removePrefix("file:///android_asset/")).isFile)
            }
        }
    }

    @Test
    fun cada_foto_tiene_autor_licencia_permitida_y_origen() {
        assertEquals(catalogo.productos.size, creditos.size)
        val fotosPorProducto = catalogo.productos.associate { "${it.marca} ${it.modelo}" to it.fotos.size }
        val permitida = Regex("(?i)(cc0.*|cc[ -]by([ -]sa)?[ -]\\d.*|public domain|pd.*)")
        creditos.forEach { c ->
            assertEquals(c.producto, fotosPorProducto[c.producto], c.fotos.size)
            c.fotos.forEach { f ->
                assertTrue(c.producto, f.autor.isNotBlank())
                assertTrue(f.licencia, permitida.matches(f.licencia))
                assertTrue(f.origen, f.origen.startsWith("https://commons.wikimedia.org/"))
            }
        }
    }

    @Test
    fun bateria_imei_y_descripcion_segun_el_equipo() {
        val conBateria = setOf(Categoria.LAPTOPS, Categoria.CELULARES, Categoria.TABLETS, Categoria.AUDIO)
        catalogo.productos.forEach { p ->
            assertEquals(p.modelo, p.categoria in conBateria, p.saludBateria != null)
            assertEquals(p.modelo, ValidadorPublicacion.requiereImei(p.categoria), p.imeiUltimos4 != null)
            assertTrue(p.modelo, !p.descripcionVendedor.isNullOrBlank())
            assertEquals(p.descripcionVendedor, p.descripcion)
            assertTrue(p.modelo, p.especificaciones.isNotEmpty())
        }
    }

    @Test
    fun se_reparten_entre_cuatro_vendedores_y_sus_puntos() {
        assertEquals(4, catalogo.vendedores.size)
        catalogo.vendedores.forEach { v -> assertEquals(v.nombre, 12, catalogo.productos.count { it.vendedor == v }) }
        assertEquals(4, catalogo.productos.map { it.puntoEntrega }.toSet().size)
    }

    @Test
    fun el_destacado_es_una_laptop_certificada() {
        assertTrue(catalogo.productos.any { it.categoria == Categoria.LAPTOPS && it.certificado })
    }
}

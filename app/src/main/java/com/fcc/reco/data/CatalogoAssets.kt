package com.fcc.reco.data

import com.fcc.reco.data.model.Categoria
import com.fcc.reco.data.model.Grado
import com.fcc.reco.data.model.Producto
import com.fcc.reco.data.model.VendedorResumen
import com.fcc.reco.data.model.especificacionesDe
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class CatalogoSimulado(val vendedores: List<VendedorResumen>, val productos: List<Producto>)

/** Autor, licencia y página de origen de una foto de Wikimedia Commons. */
@Serializable
data class CreditoFoto(val autor: String, val licencia: String, val licenciaUrl: String = "", val origen: String)

/** Créditos de las fotos de un equipo; [generica] = la foto es del mismo tipo de equipo, no del modelo exacto. */
@Serializable
data class CreditoProducto(val producto: String, val generica: Boolean = false, val fotos: List<CreditoFoto>)

@Serializable
private data class VendedorAsset(
    val nombre: String,
    val carrera: String,
    val reputacion: Double,
    val ventas: Int,
    val dondeEntregas: String,
    val horario: String,
    val aceptaTarjeta: Boolean,
    val puntoEntrega: String,
    val puntos: List<String>,
    val horarios: List<String>
)

@Serializable
private data class ProductoAsset(
    val id: Int,
    val categoria: Categoria,
    val marca: String,
    val modelo: String,
    val anio: Int,
    val almacenamiento: String? = null,
    val ram: String? = null,
    val color: String,
    val grado: Grado,
    val saludBateria: Int? = null,
    val precio: Int,
    val certificado: Boolean,
    val vendedor: Int,
    val procesador: String? = null,
    val pantalla: String? = null,
    val accesorios: String,
    val descripcion: String,
    val imeiUltimos4: String? = null,
    val dias: Int,
    val fotos: List<String>
)

@Serializable
private data class CatalogoAsset(val vendedores: List<VendedorAsset>, val productos: List<ProductoAsset>)

/**
 * Catálogo de la demo sin internet: los mismos equipos que se cargan en Supabase, con sus fotos dentro de la app.
 * Lo genera scripts/seed_catalogo.py en assets/catalogo.
 */
object CatalogoAssets {
    const val CATALOGO = "catalogo/catalogo.json"
    const val CREDITOS = "catalogo/creditos.json"
    const val PREFIJO_FOTO = "file:///android_asset/catalogo/"

    private val json = Json { ignoreUnknownKeys = true }

    fun leerCatalogo(texto: String): CatalogoSimulado {
        val asset = json.decodeFromString<CatalogoAsset>(texto)
        val vendedores = asset.vendedores.map {
            VendedorResumen(
                it.nombre, it.carrera, "BUAP", it.reputacion, it.ventas, it.dondeEntregas, it.horario, it.aceptaTarjeta,
                it.puntos, it.horarios
            )
        }
        val productos = asset.productos.map { p ->
            Producto(
                id = p.id, categoria = p.categoria, marca = p.marca, modelo = p.modelo, anio = p.anio,
                almacenamiento = p.almacenamiento, ram = p.ram, color = p.color, grado = p.grado,
                saludBateria = p.saludBateria, precio = p.precio, certificado = p.certificado,
                vendedor = vendedores[p.vendedor],
                especificaciones = especificacionesDe(p.categoria, p.procesador, p.ram, p.almacenamiento, p.pantalla),
                accesorios = p.accesorios, imeiUltimos4 = p.imeiUltimos4,
                puntoEntrega = asset.vendedores[p.vendedor].puntoEntrega, diasPublicado = p.dias,
                fotos = p.fotos.map { PREFIJO_FOTO + it }, descripcionVendedor = p.descripcion
            )
        }
        return CatalogoSimulado(vendedores, productos)
    }

    fun leerCreditos(texto: String): List<CreditoProducto> = json.decodeFromString(texto)
}

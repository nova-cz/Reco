package com.fcc.reco.data.model

enum class Grado(val letra: String, val etiqueta: String) {
    A("A", "Excelente"),
    B("B", "Muy bueno"),
    C("C", "Bueno")
}

data class VendedorResumen(
    val nombre: String,
    val carrera: String,
    val facultad: String,
    val reputacion: Double,
    val ventas: Int,
    /** Respuestas del vendedor a las preguntas rápidas del Detalle (null = respuesta de plantilla). */
    val dondeEntregas: String? = null,
    val horario: String? = null,
    val aceptaTarjeta: Boolean? = null,
    /** Dónde y cuándo entrega (vacío: Comprar ofrece todos los puntos y horarios). */
    val puntos: List<String> = emptyList(),
    val horarios: List<String> = emptyList(),
    /** Foto de perfil (URL o archivo interno); null = iniciales. */
    val foto: String? = null,
    /** "Acerca de" de su cuenta (vacío si no escribió); null en los vendedores simulados. */
    val acerca: String? = null
) {
    /** Texto de "Sobre ..." en su perfil; [plantilla] solo vale para los vendedores simulados. */
    fun sobre(plantilla: String): String = acerca ?: plantilla

    val iniciales: String
        get() = nombre.split(" ").filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }
}

data class Especificacion(val etiqueta: String, val valor: String)

/** Ficha técnica que se muestra en el Detalle. En audio, gaming y calculadoras el primer dato es el tipo de equipo. */
fun especificacionesDe(categoria: Categoria, procesador: String?, ram: String?, almacenamiento: String?, pantalla: String?): List<Especificacion> {
    val sinProcesador = categoria == Categoria.AUDIO || categoria == Categoria.GAMING || categoria == Categoria.CALCULADORAS
    return listOfNotNull(
        procesador?.let { Especificacion(if (sinProcesador) "Tipo" else "Procesador", it) },
        ram?.let { Especificacion("Memoria", it) },
        almacenamiento?.let { Especificacion("Almacenamiento", it) },
        pantalla?.let { Especificacion("Pantalla", it) }
    )
}

/** Anuncio de un equipo. Cada equipo es pieza única (sin cantidades). */
data class Producto(
    val id: Int,
    val categoria: Categoria,
    val marca: String,
    val modelo: String,
    val anio: Int,
    val almacenamiento: String?,
    val ram: String?,
    val color: String,
    val grado: Grado,
    val saludBateria: Int?,
    val precio: Int,
    val certificado: Boolean,
    val vendedor: VendedorResumen,
    val especificaciones: List<Especificacion>,
    val accesorios: String,
    val imeiUltimos4: String?,
    val puntoEntrega: String,
    val diasPublicado: Int,
    /** Fotos: URL de Storage, archivo del anuncio o foto incluida en la app. Vacío = ícono de la categoría. */
    val fotos: List<String> = emptyList(),
    /** Anuncio del propio usuario: no puede comprarlo. */
    val esPropio: Boolean = false,
    /** Lo que escribió el vendedor (null = texto armado a partir del grado). */
    val descripcionVendedor: String? = null
) {
    /** Título corto para tarjetas: "MacBook Air M1 · 256 GB". */
    val titulo: String get() = if (almacenamiento != null) "$modelo · $almacenamiento" else modelo

    val tituloDetalle: String get() = "$modelo · $anio"

    val descripcion: String
        get() = descripcionVendedor ?: "${grado.etiqueta}: ${descripcionGrado(grado)} Incluye $accesorios. Entrega en $puntoEntrega."

    private fun descripcionGrado(grado: Grado) = when (grado) {
        Grado.A -> "sin marcas visibles y funciona perfecto."
        Grado.B -> "con marcas leves de uso y funciona perfecto."
        Grado.C -> "con rayones visibles, pero funciona perfecto."
    }
}

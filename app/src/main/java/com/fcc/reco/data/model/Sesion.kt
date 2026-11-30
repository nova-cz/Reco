package com.fcc.reco.data.model

import com.fcc.reco.domain.HorariosEntrega

/** Sesión del estudiante (simulada en el dispositivo hasta conectar Supabase). */
data class Sesion(
    val correo: String,
    val nombre: String,
    val verificado: Boolean = false,
    val universidad: String? = null,
    val carrera: String? = null,
    /** Datos de vendedor; null mientras el estudiante no se haya unido como vendedor. */
    val vendedor: PerfilVendedor? = null,
    /** Cuándo se creó la cuenta (para "Miembro desde"). */
    val creado: Long = 0L,
    /** Teléfono de "Mis datos" (obligatorio para quien vende). */
    val telefono: String = "",
    /** Foto de perfil: URL (Storage o Google) o archivo interno en la demo. */
    val foto: String? = null
) {
    val esVendedor: Boolean get() = vendedor != null

    /** "Miguel C.": el nombre con el que aparece como vendedor y en las reseñas. */
    val nombreCorto: String
        get() {
            val partes = nombre.trim().split(" ").filter { it.isNotEmpty() }
            return if (partes.size >= 2) "${partes.first()} ${partes.last().first().uppercase()}." else nombre
        }

    /** Cómo aparece este estudiante cuando vende, con sus puntos, horarios y respuestas rápidas. */
    fun comoVendedor(reputacion: Double = 5.0, ventas: Int = 0): VendedorResumen {
        val puntos = vendedor?.puntosElegidos.orEmpty()
        val horarios = vendedor?.horariosElegidos.orEmpty()
        return VendedorResumen(
            nombreCorto, carrera.orEmpty(), universidad ?: "BUAP", reputacion, ventas,
            dondeEntregas = HorariosEntrega.textoPuntos(puntos).ifEmpty { null },
            horario = HorariosEntrega.texto(horarios).ifEmpty { null },
            puntos = puntos, horarios = horarios, foto = foto
        )
    }

    /** Ya verificado y con carrera: puede entrar directo a la app. */
    val completa: Boolean get() = verificado && carrera != null

    val iniciales: String
        get() = nombre.trim().split(" ").filter { it.isNotEmpty() }
            .take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
}

/** Lo que se pide para unirse como vendedor. La CLABE es simulada. */
data class PerfilVendedor(
    val telefono: String,
    val puntoEntrega: String,
    val dias: List<String>,
    val franjas: List<String>,
    val clabe: String,
    /** Apodo con el que te conocen en el campus (opcional). */
    val apodo: String = "",
    /** "Acerca de ti" (opcional). */
    val acerca: String = "",
    /** Puntos del campus donde entrega (vacío: solo [puntoEntrega]). */
    val puntos: List<String> = emptyList(),
    /** Horarios "Lun 11:00" en los que entrega (vacío: salen de [dias] y [franjas]). */
    val horarios: List<String> = emptyList()
) {
    val puntosElegidos: List<String>
        get() = puntos.ifEmpty { listOf(puntoEntrega.substringBefore(" ·").trim()).filter { it.isNotEmpty() } }

    val horariosElegidos: List<String>
        get() = horarios.ifEmpty { HorariosEntrega.porFranjas(dias, franjas) }
}

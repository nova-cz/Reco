package com.fcc.reco.data.repository

import com.fcc.reco.data.local.SesionLocal
import com.fcc.reco.data.model.PerfilVendedor
import com.fcc.reco.data.model.Sesion
import com.fcc.reco.domain.HorariosEntrega

/** El vendedor con sus puntos y horarios nuevos; el primer punto queda como principal. */
internal fun PerfilVendedor.conEntrega(puntos: List<String>, horarios: List<String>) = copy(
    puntoEntrega = "${puntos.first()} · CU", puntos = puntos, horarios = horarios,
    dias = HorariosEntrega.dias(horarios).toList()
)

interface PerfilRepository {
    fun obtenerPerfil(): Sesion?
    suspend fun guardarCarrera(carrera: String)
    /** Une al estudiante como vendedor con los datos de "Vende en Reco". */
    suspend fun activarVendedor(datos: PerfilVendedor)
    /** "Mis datos". */
    suspend fun actualizarDatos(nombre: String, carrera: String, telefono: String)
    /** "Puntos de entrega": el primero de la lista queda como punto principal. */
    suspend fun actualizarEntrega(puntos: List<String>, horarios: List<String>)
    /** "Datos de cobro". */
    suspend fun actualizarClabe(clabe: String)
    /** Foto de perfil: ruta de un archivo ya reducido, o null para quitarla. */
    suspend fun actualizarFoto(archivo: String?)
}

class PerfilRepositorySimulado(
    private val local: SesionLocal,
    /** Se llama si cambia el nombre con el que aparece al vender (para mover sus reseñas y ventas). */
    private val alRenombrar: (antes: String, ahora: String) -> Unit = { _, _ -> }
) : PerfilRepository {

    override fun obtenerPerfil(): Sesion? = local.leer()

    override suspend fun guardarCarrera(carrera: String) {
        local.leer()?.let { local.guardar(it.copy(carrera = carrera)) }
    }

    override suspend fun activarVendedor(datos: PerfilVendedor) {
        local.leer()?.let { local.guardar(it.copy(vendedor = datos, telefono = datos.telefono)) }
    }

    override suspend fun actualizarDatos(nombre: String, carrera: String, telefono: String) {
        val antes = local.leer() ?: return
        val despues = antes.copy(
            nombre = nombre, carrera = carrera, telefono = telefono,
            vendedor = antes.vendedor?.copy(telefono = telefono)
        )
        local.guardar(despues)
        if (antes.nombreCorto != despues.nombreCorto) alRenombrar(antes.nombreCorto, despues.nombreCorto)
    }

    override suspend fun actualizarEntrega(puntos: List<String>, horarios: List<String>) {
        val s = local.leer() ?: return
        val vendedor = s.vendedor ?: return
        local.guardar(s.copy(vendedor = vendedor.conEntrega(puntos, horarios)))
    }

    override suspend fun actualizarFoto(archivo: String?) {
        local.leer()?.let { local.guardar(it.copy(foto = archivo)) }
    }

    override suspend fun actualizarClabe(clabe: String) {
        val s = local.leer() ?: return
        val vendedor = s.vendedor ?: return
        local.guardar(s.copy(vendedor = vendedor.copy(clabe = clabe)))
    }
}

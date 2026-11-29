package com.fcc.reco.data.repository

import com.fcc.reco.data.local.AlmacenJson
import com.fcc.reco.data.model.Reporte
import com.fcc.reco.data.remote.IdMapa
import com.fcc.reco.data.remote.Nube
import com.fcc.reco.data.remote.NubeDatos
import com.fcc.reco.domain.ReglasReporte
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.json.JSONArray
import org.json.JSONObject

/** Ya existe un reporte pendiente de este estudiante sobre lo mismo. */
class ReporteDuplicado : Exception()

interface ReporteRepository {
    suspend fun reportar(reporte: Reporte): Result<Unit>
}

/** Reportes de la demo, en un JSON interno. Aplica la regla de los 3 reportes a los anuncios del teléfono. */
class ReporteRepositorySimulado(
    private val almacen: AlmacenJson,
    private val correoActual: () -> String?,
    private val alVolverARevision: (productoId: Int) -> Unit
) : ReporteRepository {

    /** Motivos de los reportes pendientes de un anuncio (los ve quien modera). */
    fun motivosDe(productoId: Int): List<String> {
        val json = almacen.leer()
        return (0 until json.length()).map { json.getJSONObject(it) }
            .filter { it.getString("objetivo") == "anuncio:$productoId" }
            .map { o -> listOf(o.getString("motivo"), o.optString("comentario")).filter { it.isNotBlank() }.joinToString(": ") }
    }

    /** Conversaciones con reportes pendientes: id del pedido y sus motivos. */
    fun conversacionesReportadas(): Map<Int, List<String>> {
        val json = almacen.leer()
        return (0 until json.length()).map { json.getJSONObject(it) }
            .filter { it.getString("objetivo").startsWith(Reporte.CHAT) }
            .groupBy({ it.getString("objetivo").removePrefix(Reporte.CHAT).toInt() }) { o ->
                listOf(o.getString("motivo"), o.optString("comentario")).filter { it.isNotBlank() }.joinToString(": ")
            }
    }

    /** El anuncio ya se revisó: sus reportes dejan de contar. */
    fun resolver(productoId: Int) = quitar("anuncio:$productoId")

    fun resolverConversacion(pedidoId: Int) = quitar("${Reporte.CHAT}$pedidoId")

    private fun quitar(objetivo: String) {
        val json = almacen.leer()
        val quedan = JSONArray()
        (0 until json.length()).map { json.getJSONObject(it) }
            .filter { it.getString("objetivo") != objetivo }
            .forEach { quedan.put(it) }
        almacen.guardar(quedan)
    }

    override suspend fun reportar(reporte: Reporte): Result<Unit> {
        val correo = correoActual() ?: return Result.failure(IllegalStateException("sesion"))
        val json = almacen.leer()
        val anteriores = (0 until json.length()).map { json.getJSONObject(it) }.filter { it.getString("objetivo") == reporte.objetivo }
        if (anteriores.any { it.getString("correo") == correo }) return Result.failure(ReporteDuplicado())
        json.put(JSONObject().apply {
            put("objetivo", reporte.objetivo); put("correo", correo); put("motivo", reporte.motivo)
            put("comentario", reporte.comentario); put("creado", System.currentTimeMillis())
        })
        almacen.guardar(json)
        val reportantes = anteriores.map { it.getString("correo") } + correo
        reporte.productoId?.takeIf { ReglasReporte.vuelveARevision(reportantes) }?.let(alVolverARevision)
        return Result.success(Unit)
    }
}

/** Inserta en `reportes`; el servidor completa a quién apunta y devuelve a revisión con 3 reportes. */
class ReporteRepositorySupabase(
    private val datos: NubeDatos,
    private val alReportar: suspend () -> Unit
) : ReporteRepository {

    override suspend fun reportar(reporte: Reporte): Result<Unit> = runCatching {
        val uid = Nube.cliente.auth.currentUserOrNull()?.id ?: error("Sin sesión")
        Nube.cliente.from("reportes").insert(buildJsonObject {
            put("usuario_id", uid)
            put("motivo", reporte.motivo)
            reporte.comentario.trim().takeIf { it.isNotEmpty() }?.let { put("comentario", it) }
            if (reporte.conversacion) put("conversacion", true)
            when {
                reporte.pedidoId != null -> put("pedido_id", IdMapa.uuid(reporte.pedidoId) ?: error("Pedido desconocido"))
                reporte.productoId != null -> put("producto_id", IdMapa.uuid(reporte.productoId) ?: error("Equipo desconocido"))
                else -> put("vendedor_id", datos.uuidDeVendedor(reporte.vendedor) ?: error("Vendedor desconocido"))
            }
        })
        runCatching { alReportar() }   // el anuncio pudo salir del catálogo
        Unit
    }.recoverCatching { e -> if ("duplicate key" in e.message.orEmpty()) throw ReporteDuplicado() else throw e }
}

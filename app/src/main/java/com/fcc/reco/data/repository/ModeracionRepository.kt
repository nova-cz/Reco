package com.fcc.reco.data.repository

import com.fcc.reco.data.model.AnuncioPorRevisar
import com.fcc.reco.data.model.ConversacionReportada
import com.fcc.reco.data.model.EstadoAnuncio
import com.fcc.reco.data.remote.ConversacionDto
import com.fcc.reco.data.remote.IdMapa
import com.fcc.reco.data.remote.MensajeDto
import com.fcc.reco.data.remote.aMensaje
import com.fcc.reco.data.remote.Nube
import com.fcc.reco.data.remote.NubeDatos
import com.fcc.reco.data.remote.ProductoDto
import com.fcc.reco.data.remote.ReporteDto
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Revisión de anuncios: solo la usa quien es moderador. */
interface ModeracionRepository {
    val esModerador: Boolean
    val pendientes: StateFlow<List<AnuncioPorRevisar>>
    suspend fun refrescar(): Result<Unit>
    suspend fun aprobar(id: Int): Result<Unit>
    suspend fun rechazar(id: Int, motivo: String): Result<Unit>
    /** Conversaciones reportadas pendientes de revisar. */
    val conversaciones: StateFlow<List<ConversacionReportada>>
    suspend fun revisarConversacion(pedidoId: Int): Result<Unit>
}

/** Demo sin internet: los anuncios del teléfono que están en revisión. */
class ModeracionRepositorySimulado(
    override val esModerador: Boolean,
    private val anuncios: AnuncioRepository,
    private val reportes: ReporteRepositorySimulado,
    private val pedidos: PedidoRepository,
    private val chat: ChatRepository,
    private val equipoDe: (Int) -> String
) : ModeracionRepository {

    private val _conversaciones = MutableStateFlow<List<ConversacionReportada>>(emptyList())
    override val conversaciones: StateFlow<List<ConversacionReportada>> = _conversaciones.asStateFlow()

    override suspend fun revisarConversacion(pedidoId: Int): Result<Unit> = runCatching {
        reportes.resolverConversacion(pedidoId)
        refrescar().getOrThrow()
    }

    private fun leerConversaciones(): List<ConversacionReportada> =
        reportes.conversacionesReportadas().mapNotNull { (pedidoId, motivos) ->
            val p = pedidos.obtener(pedidoId) ?: return@mapNotNull null
            val soyComprador = p.comprador.isEmpty()
            ConversacionReportada(
                pedidoId = pedidoId, equipo = p.productoIds.firstOrNull()?.let(equipoDe).orEmpty(),
                comprador = p.comprador.ifEmpty { "Tú" }, vendedor = p.vendedor.nombre, motivos = motivos,
                mensajes = chat.mensajes.value[pedidoId].orEmpty().map { it.copy(mio = it.mio == soyComprador) }
            )
        }

    private val _pendientes = MutableStateFlow<List<AnuncioPorRevisar>>(emptyList())
    override val pendientes: StateFlow<List<AnuncioPorRevisar>> = _pendientes.asStateFlow()

    override suspend fun refrescar(): Result<Unit> = runCatching {
        _conversaciones.value = leerConversaciones()
        _pendientes.value = anuncios.anuncios.value.filter { it.estado == EstadoAnuncio.EN_REVISION }.map { a ->
            AnuncioPorRevisar(
                id = a.id, titulo = "${a.marca} ${a.titulo}", categoria = a.categoria, vendedor = a.vendedor.nombre,
                precio = a.precio, precioReferencia = a.precioReferencia, grado = a.grado, color = a.color,
                saludBateria = a.saludBateria, identificador = a.identificador.takeLast(4),
                accesorios = a.accesorios.joinToString(", "), descripcion = a.descripcion.ifBlank { null }, fotos = a.fotos,
                revisionManual = a.revisionManual, pideCertificado = a.certificar, reportes = reportes.motivosDe(a.id)
            )
        }
    }

    override suspend fun aprobar(id: Int): Result<Unit> = decidir(id) { anuncios.aprobar(id) }

    override suspend fun rechazar(id: Int, motivo: String): Result<Unit> = decidir(id) { anuncios.rechazar(id, motivo.trim()) }

    private suspend fun decidir(id: Int, accion: () -> Unit): Result<Unit> = runCatching {
        accion()
        reportes.resolver(id)
        refrescar().getOrThrow()
    }
}

/** Con Supabase: el servidor decide quién modera (RLS y la función `moderar_anuncio`). */
class ModeracionRepositorySupabase(
    private val datos: NubeDatos,
    private val alDecidir: suspend () -> Unit
) : ModeracionRepository {

    override var esModerador: Boolean = false
        private set

    private val _pendientes = MutableStateFlow<List<AnuncioPorRevisar>>(emptyList())
    override val pendientes: StateFlow<List<AnuncioPorRevisar>> = _pendientes.asStateFlow()

    private val _conversaciones = MutableStateFlow<List<ConversacionReportada>>(emptyList())
    override val conversaciones: StateFlow<List<ConversacionReportada>> = _conversaciones.asStateFlow()

    override suspend fun revisarConversacion(pedidoId: Int): Result<Unit> {
        val resultado = runCatching {
            val uuid = IdMapa.uuid(pedidoId) ?: error("Pedido desconocido")
            Nube.cliente.postgrest.rpc("revisar_conversacion", buildJsonObject { put("p_pedido", uuid) })
            Unit
        }
        refrescar()
        return resultado
    }

    private suspend fun leerConversaciones(): List<ConversacionReportada> =
        Nube.cliente.postgrest.rpc("conversaciones_reportadas").decodeList<ConversacionDto>().map { c ->
            val mensajes = Nube.cliente.from("mensajes").select {
                filter { eq("pedido_id", c.pedidoId) }
                order("creado", Order.ASCENDING)
            }.decodeList<MensajeDto>().map { m ->
                val delComprador = m.autorId == c.compradorId
                m.aMensaje(datos, mio = delComprador).copy(autor = NubeDatos.corto(if (delComprador) c.comprador else c.vendedor))
            }
            ConversacionReportada(
                IdMapa.id(c.pedidoId), c.producto, NubeDatos.corto(c.comprador), NubeDatos.corto(c.vendedor), c.motivos, mensajes
            )
        }

    /** Se pregunta al abrir la app; si falla, simplemente no aparece "Revisión". */
    suspend fun cargarPermiso() {
        esModerador = runCatching { Nube.cliente.postgrest.rpc("es_moderador").decodeAs<Boolean>() }.getOrDefault(esModerador)
    }

    override suspend fun refrescar(): Result<Unit> = runCatching {
        // Si ya no hay permiso (o no se pudo leer), no se deja a la vista lo que se había leído antes.
        _conversaciones.value = runCatching { leerConversaciones() }
            .onFailure { _conversaciones.value = emptyList(); _pendientes.value = emptyList() }
            .getOrThrow()
        val filas = Nube.cliente.from("productos").select(ProductoRepositorySupabase.COLUMNAS) {
            filter { eq("estado", "en_revision") }
            order("creado", Order.ASCENDING)
        }.decodeList<ProductoDto>()
        datos.cargarReferencias()   // puede haber vendedores nuevos
        val reportes = if (filas.isEmpty()) emptyList() else Nube.cliente.from("reportes").select {
            filter { isIn("producto_id", filas.map { it.id }); eq("resuelto", false) }
        }.decodeList<ReporteDto>()
        _pendientes.value = filas.mapNotNull { d ->
            val m = d.modelos ?: return@mapNotNull null
            AnuncioPorRevisar(
                id = IdMapa.id(d.id), titulo = "${m.marca} ${m.modelo}" + d.almacenamiento?.let { " · $it" }.orEmpty(),
                categoria = ProductoRepositorySupabase.aCategoria(m.categoria), vendedor = datos.nombreCorto(d.vendedorId),
                precio = d.precio, precioReferencia = m.precioReferencia,
                grado = runCatching { com.fcc.reco.data.model.Grado.valueOf(d.grado) }.getOrDefault(com.fcc.reco.data.model.Grado.B),
                color = d.color, saludBateria = d.saludBateria, identificador = d.imeiUltimos4.orEmpty(),
                accesorios = d.accesorios.joinToString(", "), descripcion = d.descripcion?.takeIf { it.isNotBlank() },
                fotos = d.fotos.sortedWith(compareByDescending<com.fcc.reco.data.remote.FotoDto> { it.esPortada }.thenBy { it.orden }).map { it.url },
                revisionManual = d.revisionManual, pideCertificado = d.certificar,
                reportes = reportes.filter { it.productoId == d.id }.map { r -> listOfNotNull(r.motivo, r.comentario).joinToString(": ") }
            )
        }
    }

    override suspend fun aprobar(id: Int): Result<Unit> = moderar(id, aprobar = true, motivo = null)

    override suspend fun rechazar(id: Int, motivo: String): Result<Unit> = moderar(id, aprobar = false, motivo = motivo.trim())

    private suspend fun moderar(id: Int, aprobar: Boolean, motivo: String?): Result<Unit> {
        val resultado = runCatching {
            val uuid = IdMapa.uuid(id) ?: error("Anuncio desconocido")
            Nube.cliente.postgrest.rpc("moderar_anuncio", buildJsonObject {
                put("p_producto", uuid)
                put("p_aprobar", aprobar)
                motivo?.let { put("p_motivo", it) }
            })
            Unit
        }
        // Aun si falló (otro moderador ya decidió), la lista se vuelve a leer.
        runCatching { alDecidir() }
        refrescar()
        return resultado
    }
}

package com.fcc.reco.data.repository

import com.fcc.reco.data.local.AlmacenJson
import com.fcc.reco.data.model.EstadoPropuesta
import com.fcc.reco.data.model.Mensaje
import com.fcc.reco.data.model.Pedido
import com.fcc.reco.data.model.Propuesta
import com.fcc.reco.domain.ReglasChat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Puntos y horarios entre los que se puede mover la cita de un pedido (los del vendedor). */
data class OpcionesCita(val puntos: List<String>, val horarios: List<String>)

/** La regla de la base (o su copia local) no permitió la acción. */
class AccionNoPermitida(motivo: String) : Exception(motivo)

/** Conversación de cada pedido: solo texto y propuestas de cambio de cita. */
interface ChatRepository {
    /** Mensajes por pedido, del más antiguo al más nuevo. */
    val mensajes: StateFlow<Map<Int, List<Mensaje>>>
    suspend fun cargar(pedidoId: Int): Result<Unit>
    /** Avisa de cada cambio hasta que se cancele la corrutina (Realtime). Sin servidor no hay nada que escuchar. */
    suspend fun escuchar(pedidoId: Int, alCambiar: suspend () -> Unit) {}
    suspend fun enviar(pedidoId: Int, texto: String): Result<Unit>
    suspend fun proponer(pedidoId: Int, punto: String, horario: String): Result<Unit>
    suspend fun aceptar(pedidoId: Int, mensajeId: Int): Result<Unit>
}

/** Conversaciones de la demo, en un JSON interno. La otra persona responde con [simularRespuesta] (solo debug). */
class ChatRepositorySimulado(
    private val almacen: AlmacenJson,
    private val pedidos: PedidoRepositorySimulado,
    private val opciones: (Pedido) -> OpcionesCita
) : ChatRepository {

    private val _mensajes = MutableStateFlow(leer())
    override val mensajes: StateFlow<Map<Int, List<Mensaje>>> = _mensajes.asStateFlow()

    override suspend fun cargar(pedidoId: Int): Result<Unit> = Result.success(Unit)

    override suspend fun enviar(pedidoId: Int, texto: String): Result<Unit> = runCatching {
        abierto(pedidoId)
        if (!ReglasChat.textoValido(texto)) throw AccionNoPermitida("texto")
        agregar(pedidoId, mio = true, texto.trim(), null)
    }

    override suspend fun proponer(pedidoId: Int, punto: String, horario: String): Result<Unit> = runCatching {
        proponer(abierto(pedidoId), punto, horario, mio = true)
    }

    override suspend fun aceptar(pedidoId: Int, mensajeId: Int): Result<Unit> = runCatching {
        val pedido = abierto(pedidoId)
        val mensaje = _mensajes.value[pedidoId].orEmpty().firstOrNull { it.id == mensajeId } ?: throw AccionNoPermitida("mensaje")
        if (!ReglasChat.puedeAceptar(mensaje, pedido.estado)) throw AccionNoPermitida("propuesta")
        aplicar(pedido, mensaje)
    }

    /**
     * Lo que haría la otra persona: si hay una propuesta tuya pendiente, la acepta; si no, propone otro horario (para
     * poder probar "Aceptar") o, si ya no se puede cambiar la cita, contesta con un mensaje.
     */
    suspend fun simularRespuesta(pedidoId: Int): Result<Unit> = runCatching {
        val pedido = abierto(pedidoId)
        val pendiente = _mensajes.value[pedidoId].orEmpty()
            .lastOrNull { it.mio && it.propuesta?.estado == EstadoPropuesta.PENDIENTE }
        val posibles = opciones(pedido)
        val otroHorario = posibles.horarios.firstOrNull { it != pedido.horario }
        when {
            pendiente != null && ReglasChat.puedeProponer(pedido.estado) -> {
                aplicar(pedido, pendiente)
                agregar(pedidoId, mio = false, "Va, ahí nos vemos.", null)
            }
            ReglasChat.puedeProponer(pedido.estado) && otroHorario != null &&
                _mensajes.value[pedidoId].orEmpty().none { !it.mio && it.propuesta?.estado == EstadoPropuesta.PENDIENTE } ->
                proponer(pedido, pedido.puntoEntrega.takeIf { it in posibles.puntos } ?: posibles.puntos.first(), otroHorario, mio = false)
            else -> agregar(pedidoId, mio = false, "Perfecto, gracias.", null)
        }
    }

    private fun abierto(pedidoId: Int): Pedido {
        val pedido = pedidos.obtener(pedidoId) ?: throw AccionNoPermitida("pedido")
        if (!ReglasChat.abierto(pedido.estado)) throw AccionNoPermitida("cerrado")
        return pedido
    }

    private fun proponer(pedido: Pedido, punto: String, horario: String, mio: Boolean) {
        if (!ReglasChat.puedeProponer(pedido.estado)) throw AccionNoPermitida("entregado")
        val posibles = opciones(pedido)
        ReglasChat.errorDePropuesta(punto, horario, posibles.puntos, posibles.horarios, pedido.puntoEntrega, pedido.horario)
            ?.let { throw AccionNoPermitida(it.name) }
        cambiarPropuestas(pedido.id) { if (it == EstadoPropuesta.PENDIENTE) EstadoPropuesta.REEMPLAZADA else it }
        agregar(pedido.id, mio, "Propongo entregar en $punto, $horario.", Propuesta(punto, horario, EstadoPropuesta.PENDIENTE))
    }

    private fun aplicar(pedido: Pedido, mensaje: Mensaje) {
        val propuesta = mensaje.propuesta ?: throw AccionNoPermitida("propuesta")
        val posibles = opciones(pedido)
        if (propuesta.punto !in posibles.puntos || propuesta.horario !in posibles.horarios) throw AccionNoPermitida("opciones")
        pedidos.cambiarCita(pedido.id, propuesta.punto, propuesta.horario)
        _mensajes.value = _mensajes.value + (pedido.id to _mensajes.value[pedido.id].orEmpty().map {
            if (it.id == mensaje.id) it.copy(propuesta = propuesta.copy(estado = EstadoPropuesta.ACEPTADA)) else it
        })
        guardar()
    }

    private fun cambiarPropuestas(pedidoId: Int, cambio: (EstadoPropuesta) -> EstadoPropuesta) {
        _mensajes.value = _mensajes.value + (pedidoId to _mensajes.value[pedidoId].orEmpty().map { m ->
            m.copy(propuesta = m.propuesta?.let { it.copy(estado = cambio(it.estado)) })
        })
    }

    private fun agregar(pedidoId: Int, mio: Boolean, texto: String, propuesta: Propuesta?) {
        val pedido = pedidos.obtener(pedidoId) ?: return
        val otro = pedido.comprador.ifEmpty { pedido.vendedor.nombre }
        val id = (_mensajes.value.values.flatten().maxOfOrNull { it.id } ?: 0) + 1
        val nuevo = Mensaje(id, pedidoId, mio, if (mio) "Tú" else otro, texto, propuesta, System.currentTimeMillis())
        _mensajes.value = _mensajes.value + (pedidoId to _mensajes.value[pedidoId].orEmpty() + nuevo)
        guardar()
    }

    private fun guardar() {
        val json = JSONArray()
        _mensajes.value.values.flatten().forEach { m ->
            json.put(JSONObject().apply {
                put("id", m.id); put("pedido", m.pedidoId); put("mio", m.mio); put("autor", m.autor)
                put("texto", m.texto); put("creado", m.creado)
                m.propuesta?.let { put("punto", it.punto); put("horario", it.horario); put("estado", it.estado.name) }
            })
        }
        almacen.guardar(json)
    }

    private fun leer(): Map<Int, List<Mensaje>> {
        val json = almacen.leer()
        return (0 until json.length()).mapNotNull { i ->
            runCatching {
                val o = json.getJSONObject(i)
                val propuesta = if (o.has("estado")) {
                    Propuesta(o.getString("punto"), o.getString("horario"), EstadoPropuesta.valueOf(o.getString("estado")))
                } else null
                Mensaje(
                    o.getInt("id"), o.getInt("pedido"), o.getBoolean("mio"), o.getString("autor"), o.getString("texto"),
                    propuesta, o.getLong("creado")
                )
            }.getOrNull()
        }.groupBy { it.pedidoId }
    }
}

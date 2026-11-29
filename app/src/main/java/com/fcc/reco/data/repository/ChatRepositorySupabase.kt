package com.fcc.reco.data.repository

import com.fcc.reco.data.model.Mensaje
import com.fcc.reco.data.remote.IdMapa
import com.fcc.reco.data.remote.MensajeDto
import com.fcc.reco.data.remote.Nube
import com.fcc.reco.data.remote.NubeDatos
import com.fcc.reco.data.remote.aMensaje
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Tabla `mensajes`: se lee con RLS (solo las dos partes del pedido) y se escribe con `enviar_mensaje`,
 * `proponer_cambio` y `aceptar_cambio`. Los cambios llegan por Realtime.
 */
class ChatRepositorySupabase(private val datos: NubeDatos) : ChatRepository {

    private val _mensajes = MutableStateFlow<Map<Int, List<Mensaje>>>(emptyMap())
    override val mensajes: StateFlow<Map<Int, List<Mensaje>>> = _mensajes.asStateFlow()

    override suspend fun cargar(pedidoId: Int): Result<Unit> = runCatching {
        val uuid = IdMapa.uuid(pedidoId) ?: error("Pedido desconocido")
        val filas = Nube.cliente.from("mensajes").select {
            filter { eq("pedido_id", uuid) }
            order("creado", Order.ASCENDING)
        }.decodeList<MensajeDto>()
        val lista = filas.map { it.aMensaje(datos, mio = it.autorId == datos.miUid) }
        _mensajes.update { it + (pedidoId to lista) }
    }

    override suspend fun escuchar(pedidoId: Int, alCambiar: suspend () -> Unit) {
        val uuid = IdMapa.uuid(pedidoId) ?: return
        val canal = Nube.cliente.channel("chat-$uuid")
        try {
            coroutineScope {
                val cambios = canal.postgresChangeFlow<PostgresAction>("public") {
                    table = "mensajes"
                    filter("pedido_id", FilterOperator.EQ, uuid)
                }
                launch { cambios.collect { alCambiar() } }
                canal.subscribe(blockUntilSubscribed = true)
                alCambiar()   // lo que llegó mientras se conectaba
            }
        } finally {
            withContext(NonCancellable) { runCatching { Nube.cliente.realtime.removeChannel(canal) } }
        }
    }

    override suspend fun enviar(pedidoId: Int, texto: String): Result<Unit> = llamar(pedidoId, "enviar_mensaje") { uuid ->
        put("p_pedido", uuid)
        put("p_texto", texto)
    }

    override suspend fun proponer(pedidoId: Int, punto: String, horario: String): Result<Unit> =
        llamar(pedidoId, "proponer_cambio") { uuid ->
            put("p_pedido", uuid)
            put("p_punto", datos.puntoPorNombre(punto)?.id ?: error("Punto desconocido"))
            put("p_horario", horario)
        }

    override suspend fun aceptar(pedidoId: Int, mensajeId: Int): Result<Unit> = llamar(pedidoId, "aceptar_cambio") {
        put("p_mensaje", IdMapa.uuid(mensajeId) ?: error("Mensaje desconocido"))
    }

    private suspend fun llamar(
        pedidoId: Int, funcion: String, argumentos: kotlinx.serialization.json.JsonObjectBuilder.(String) -> Unit
    ): Result<Unit> {
        val resultado = runCatching {
            val uuid = IdMapa.uuid(pedidoId) ?: error("Pedido desconocido")
            Nube.cliente.postgrest.rpc(funcion, buildJsonObject { argumentos(uuid) })
            Unit
        }
        cargar(pedidoId)   // también si falló: puede que el pedido o la propuesta ya hayan cambiado
        return resultado
    }
}

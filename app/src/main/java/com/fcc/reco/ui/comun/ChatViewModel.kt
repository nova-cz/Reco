package com.fcc.reco.ui.comun

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fcc.reco.R
import com.fcc.reco.data.Repositorios
import com.fcc.reco.data.model.EstadoPropuesta
import com.fcc.reco.data.model.Mensaje
import com.fcc.reco.data.model.Pedido
import com.fcc.reco.data.repository.ChatRepositorySimulado
import com.fcc.reco.data.repository.OpcionesCita
import com.fcc.reco.domain.ReglasChat
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EstadoChat(
    val pedido: Pedido? = null,
    /** Con quién se habla. */
    val persona: String = "",
    val equipo: String = "",
    val mensajes: List<Mensaje> = emptyList(),
    val enviando: Boolean = false
) {
    val abierto: Boolean get() = pedido != null && ReglasChat.abierto(pedido.estado)
    val puedeProponer: Boolean get() = pedido != null && ReglasChat.puedeProponer(pedido.estado)
}

/** Conversación de un pedido. El id llega como argumento `pedidoId`. */
class ChatViewModel(handle: SavedStateHandle) : ViewModel() {

    val pedidoId: Int = handle.get<Int>("pedidoId") ?: -1
    private val enviando = MutableStateFlow(false)

    val estado: StateFlow<EstadoChat> = combine(
        Repositorios.chat.mensajes, Repositorios.pedidos.pedidos, enviando, Repositorios.version
    ) { mensajes, _, ocupado, _ -> armar(mensajes[pedidoId].orEmpty(), ocupado) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, armar(Repositorios.chat.mensajes.value[pedidoId].orEmpty(), false))

    /** Textos para avisos. */
    private val _avisos = Channel<Int>(Channel.BUFFERED)
    val avisos = _avisos.receiveAsFlow()

    /** Verdadero cada vez que un texto se envió y el campo se puede vaciar. */
    private val _enviado = Channel<Unit>(Channel.BUFFERED)
    val enviado = _enviado.receiveAsFlow()

    private fun armar(mensajes: List<Mensaje>, ocupado: Boolean): EstadoChat {
        val pedido = Repositorios.pedidos.obtener(pedidoId) ?: return EstadoChat()
        return EstadoChat(
            pedido = pedido,
            persona = pedido.comprador.ifEmpty { pedido.vendedor.nombre },
            equipo = pedido.productoIds.firstOrNull()?.let { Repositorios.productos.obtenerPorId(it)?.titulo }.orEmpty(),
            mensajes = mensajes, enviando = ocupado
        )
    }

    fun opciones(): OpcionesCita? = estado.value.pedido?.let(Repositorios::opcionesDeCita)

    /** Al abrir y al volver a la app: mensajes y estado del pedido. */
    fun recargar() {
        viewModelScope.launch {
            runCatching { Repositorios.pedidos.refrescar() }
            if (Repositorios.chat.cargar(pedidoId).isFailure) _avisos.send(R.string.chat_error_leer)
        }
    }

    /** Se cancela al salir de la pantalla. */
    suspend fun escuchar() {
        runCatching {
            Repositorios.chat.escuchar(pedidoId) {
                Repositorios.chat.cargar(pedidoId)
                // Si se aceptó una propuesta, el pedido cambió.
                val aceptada = Repositorios.chat.mensajes.value[pedidoId].orEmpty()
                    .lastOrNull { it.propuesta?.estado == EstadoPropuesta.ACEPTADA }?.propuesta
                val pedido = Repositorios.pedidos.obtener(pedidoId)
                if (aceptada != null && pedido != null && (aceptada.punto != pedido.puntoEntrega || aceptada.horario != pedido.horario)) {
                    runCatching { Repositorios.pedidos.refrescar() }
                }
            }
        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
    }

    fun enviar(texto: String) {
        if (!ReglasChat.textoValido(texto)) return
        hacer(R.string.chat_error_enviar) {
            Repositorios.chat.enviar(pedidoId, texto).onSuccess { _enviado.send(Unit) }
        }
    }

    fun proponer(punto: String, horario: String) = hacer(R.string.chat_error_proponer) {
        Repositorios.chat.proponer(pedidoId, punto, horario)
    }

    fun aceptar(mensajeId: Int) = hacer(R.string.chat_error_aceptar) {
        Repositorios.chat.aceptar(pedidoId, mensajeId).onSuccess {
            runCatching { Repositorios.pedidos.refrescar() }
            _avisos.send(R.string.chat_cita_actualizada)
        }
    }

    /** Solo en la demo: lo que haría la otra persona. */
    fun simularRespuesta() = hacer(R.string.chat_error_enviar) {
        (Repositorios.chat as? ChatRepositorySimulado)?.simularRespuesta(pedidoId) ?: Result.success(Unit)
    }

    private fun hacer(siFalla: Int, accion: suspend () -> Result<Unit>) {
        if (enviando.value) return
        viewModelScope.launch {
            enviando.value = true
            val resultado = accion()
            if (resultado.isFailure) {
                runCatching { Repositorios.pedidos.refrescar() }   // quizá el pedido ya se cerró
                _avisos.send(siFalla)
            }
            enviando.value = false
        }
    }
}

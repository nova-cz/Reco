package com.fcc.reco.ui.comun

import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.text.InputFilter
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fcc.reco.R
import com.fcc.reco.data.Repositorios
import com.fcc.reco.data.model.EstadoPedido
import com.fcc.reco.data.model.EstadoPropuesta
import com.fcc.reco.data.model.Mensaje
import com.fcc.reco.databinding.FragmentChatBinding
import com.fcc.reco.databinding.ItemMensajeBinding
import com.fcc.reco.domain.ReglasChat
import kotlinx.coroutines.launch

/** Mensajes de un pedido, solo para coordinar la entrega. */
class ChatFragment : Fragment(R.layout.fragment_chat) {

    private val viewModel: ChatViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentChatBinding.bind(view)
        // Arriba la barra de estado; abajo, lo que ocupe más: la barra de navegación o el teclado.
        ViewCompat.setOnApplyWindowInsetsListener(b.raiz) { v, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val teclado = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.updatePadding(top = barras.top, bottom = maxOf(barras.bottom, teclado.bottom))
            insets
        }
        b.botonAtras.setOnClickListener { findNavController().popBackStack() }
        val adaptador = MensajesAdapter { viewModel.aceptar(it.id) }
        b.lista.layoutManager = LinearLayoutManager(requireContext()).apply { stackFromEnd = true }
        b.lista.adapter = adaptador

        b.campo.filters = arrayOf(InputFilter.LengthFilter(ReglasChat.LARGO_MAXIMO))
        b.campo.doAfterTextChanged { texto ->
            val largo = texto?.length ?: 0
            b.contador.text = getString(R.string.chat_contador, largo, ReglasChat.LARGO_MAXIMO)
            b.botonEnviar.isEnabled = ReglasChat.textoValido(texto?.toString().orEmpty()) && !viewModel.estado.value.enviando
        }
        b.contador.text = getString(R.string.chat_contador, b.campo.text.length, ReglasChat.LARGO_MAXIMO)
        b.botonEnviar.setOnClickListener { viewModel.enviar(b.campo.text.toString()) }
        b.botonProponer.setOnClickListener {
            val pedido = viewModel.estado.value.pedido ?: return@setOnClickListener
            val opciones = viewModel.opciones() ?: return@setOnClickListener
            ProponerBottomSheet.mostrar(childFragmentManager, opciones.puntos, opciones.horarios, pedido.puntoEntrega, pedido.horario)
        }
        childFragmentManager.setFragmentResultListener(ProponerBottomSheet.RESULTADO, viewLifecycleOwner) { _, r ->
            viewModel.proponer(r.getString(ProponerBottomSheet.PUNTO).orEmpty(), r.getString(ProponerBottomSheet.HORARIO).orEmpty())
        }
        b.botonReportar.setOnClickListener {
            val e = viewModel.estado.value
            if (e.pedido != null) ReporteBottomSheet.deUnaConversacion(childFragmentManager, e.persona, viewModel.pedidoId)
        }
        val simulable = !Repositorios.usaNube && (requireContext().applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        b.botonDebug.setOnClickListener { viewModel.simularRespuesta() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.recargar()
                launch { viewModel.escuchar() }
                launch { viewModel.estado.collect { pintar(b, adaptador, it, simulable) } }
                launch { viewModel.enviado.collect { b.campo.text.clear() } }
                launch { viewModel.avisos.collect { Toast.makeText(requireContext(), it, Toast.LENGTH_SHORT).show() } }
            }
        }
    }

    private fun pintar(b: FragmentChatBinding, adaptador: MensajesAdapter, e: EstadoChat, simulable: Boolean) {
        val pedido = e.pedido
        if (pedido == null) {
            findNavController().popBackStack()
            return
        }
        b.persona.text = e.persona
        b.equipo.text = getString(R.string.chat_subtitulo, pedido.codigo, e.equipo)
        b.cita.text = getString(R.string.chat_cita, pedido.puntoEntrega, pedido.horario)
        b.vacio.visibility = if (e.mensajes.isEmpty()) View.VISIBLE else View.GONE
        val nuevos = e.mensajes.size > adaptador.itemCount
        adaptador.poner(e.mensajes, pedido.estado)
        if (nuevos) b.lista.scrollToPosition(adaptador.itemCount - 1)
        b.barraEscribir.visibility = if (e.abierto) View.VISIBLE else View.GONE
        b.cerrado.visibility = if (e.abierto) View.GONE else View.VISIBLE
        b.botonProponer.visibility = if (e.puedeProponer) View.VISIBLE else View.GONE
        b.botonProponer.isEnabled = !e.enviando
        b.botonEnviar.isEnabled = ReglasChat.textoValido(b.campo.text.toString()) && !e.enviando
        b.botonDebug.visibility = if (simulable && e.abierto) View.VISIBLE else View.GONE
    }
}

private class MensajesAdapter(private val alAceptar: (Mensaje) -> Unit) : RecyclerView.Adapter<MensajesAdapter.Holder>() {

    class Holder(val b: ItemMensajeBinding) : RecyclerView.ViewHolder(b.root)

    private var mensajes: List<Mensaje> = emptyList()
    private var estado = EstadoPedido.PAGADO_RETENIDO

    fun poner(nuevos: List<Mensaje>, estadoPedido: EstadoPedido) {
        if (nuevos == mensajes && estadoPedido == estado) return
        mensajes = nuevos
        estado = estadoPedido
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(padre: ViewGroup, tipo: Int) =
        Holder(ItemMensajeBinding.inflate(LayoutInflater.from(padre.context), padre, false))

    override fun onBindViewHolder(h: Holder, posicion: Int) {
        val m = mensajes[posicion]
        val ctx = h.b.root.context
        (h.b.burbuja.layoutParams as FrameLayout.LayoutParams).gravity = if (m.mio) Gravity.END else Gravity.START
        h.b.burbuja.setBackgroundResource(if (m.mio) R.drawable.bg_nota_azul else R.drawable.bg_tarjeta)
        h.b.autor.text = ctx.getString(R.string.chat_autor_hora, m.autor, m.creado.comoFechaHora())
        h.b.texto.text = m.texto
        val propuesta = m.propuesta
        h.b.propuestaEstado.visibility = if (propuesta == null) View.GONE else View.VISIBLE
        if (propuesta != null) {
            h.b.propuestaEstado.setText(
                when (propuesta.estado) {
                    EstadoPropuesta.PENDIENTE ->
                        if (!ReglasChat.puedeProponer(estado)) R.string.chat_propuesta_sin_efecto
                        else if (m.mio) R.string.chat_propuesta_esperando else R.string.chat_propuesta_pendiente
                    EstadoPropuesta.ACEPTADA -> R.string.chat_propuesta_aceptada
                    EstadoPropuesta.REEMPLAZADA -> R.string.chat_propuesta_reemplazada
                }
            )
        }
        h.b.botonAceptar.visibility = if (ReglasChat.puedeAceptar(m, estado)) View.VISIBLE else View.GONE
        h.b.botonAceptar.setOnClickListener { alAceptar(m) }
    }

    override fun getItemCount() = mensajes.size
}

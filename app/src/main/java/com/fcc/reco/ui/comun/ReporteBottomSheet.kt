package com.fcc.reco.ui.comun

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import com.fcc.reco.R
import com.fcc.reco.data.Repositorios
import com.fcc.reco.data.model.Reporte
import com.fcc.reco.data.repository.ReporteDuplicado
import com.fcc.reco.databinding.SheetReporteBinding
import com.fcc.reco.domain.Campos
import com.fcc.reco.domain.ReglasReporte
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class ReporteViewModel : ViewModel() {
    var motivo: String? = null
    /** Anuncio elegido; null = el perfil en general. */
    var anuncio: Int? = null

    private val _enviando = MutableStateFlow(false)
    val enviando: StateFlow<Boolean> = _enviando.asStateFlow()

    /** Mensaje a mostrar y si ya se puede cerrar la hoja. */
    private val _eventos = Channel<Pair<Int, Boolean>>(Channel.BUFFERED)
    val eventos = _eventos.receiveAsFlow()

    fun enviar(vendedor: String, pedidoId: Int?, comentario: String, conversacion: Boolean) {
        val elegido = motivo
        if (elegido == null || !ReglasReporte.completo(elegido, comentario)) return
        if (_enviando.value) return
        viewModelScope.launch {
            _enviando.value = true
            val resultado = Repositorios.reportes.reportar(
                Reporte(vendedor, anuncio, pedidoId, elegido, comentario.trim(), conversacion)
            )
            _enviando.value = false
            _eventos.send(
                resultado.fold(
                    onSuccess = { R.string.reporte_enviado to true },
                    onFailure = { if (it is ReporteDuplicado) R.string.reporte_duplicado to true else R.string.reporte_error to false }
                )
            )
        }
    }
}

/** Formulario corto de reporte: motivo y comentario. Desde un pedido o desde el perfil de un vendedor. */
class ReporteBottomSheet : BottomSheetDialogFragment() {

    private val viewModel: ReporteViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, contenedor: ViewGroup?, estado: Bundle?): View {
        val b = SheetReporteBinding.inflate(inflater, contenedor, false)
        val vendedor = requireArguments().getString(VENDEDOR).orEmpty()
        val pedidoId = requireArguments().getInt(PEDIDO, -1).takeIf { it >= 0 }
        val delPedido = requireArguments().getInt(PRODUCTO, -1).takeIf { it >= 0 }
        val anuncios = requireArguments().getIntArray(ANUNCIOS)?.toList().orEmpty()
        if (delPedido != null) viewModel.anuncio = delPedido

        val conversacion = requireArguments().getBoolean(CONVERSACION)
        val motivos = if (conversacion) ReglasReporte.MOTIVOS_CONVERSACION else ReglasReporte.MOTIVOS
        b.titulo.text = when {
            conversacion -> getString(R.string.reporte_conversacion, vendedor)
            pedidoId != null -> getString(R.string.reportar_problema)
            else -> getString(R.string.reporte_a, vendedor)
        }

        // Desde el perfil se puede señalar un anuncio concreto (así cuenta para su revisión).
        val elegibles = if (pedidoId == null) anuncios.mapNotNull { Repositorios.productos.obtenerPorId(it) } else emptyList()
        b.bloqueAnuncios.visibility = if (elegibles.isEmpty()) View.GONE else View.VISIBLE
        if (elegibles.isNotEmpty()) {
            val opciones = listOf<Pair<Int?, String>>(null to getString(R.string.reporte_perfil_general)) + elegibles.map { it.id to it.titulo }
            chipsUnicos(b.grupoAnuncios, opciones.map { it.second }, opciones.indexOfFirst { it.first == viewModel.anuncio }) {
                viewModel.anuncio = opciones[it].first
            }
        }
        var enviando = false
        // "Enviar" se habilita con un motivo y un comentario que sirva (obligatorio con "Otro").
        fun revisar() {
            val comentario = b.comentario.text.toString()
            val otro = viewModel.motivo == ReglasReporte.OTRO
            val error = Campos.reporte(comentario, obligatorio = otro)
            val texto = requireContext().textoDeError(Dato.REPORTE, error)
            b.errorComentario.isVisible = error != null && (comentario.isNotEmpty() || otro)
            b.errorComentario.text = texto
            b.botonEnviar.isEnabled = !enviando && ReglasReporte.completo(viewModel.motivo, comentario)
        }
        chipsUnicos(b.grupoMotivos, motivos, motivos.indexOf(viewModel.motivo)) { viewModel.motivo = motivos[it]; revisar() }
        b.comentario.limitarA(Dato.REPORTE)
        b.comentario.doAfterTextChanged { revisar() }
        revisar()
        // Con el teclado abierto la hoja deja ese espacio abajo: el botón queda justo encima.
        b.root.dejarSitioAlTeclado()
        b.botonEnviar.setOnClickListener { viewModel.enviar(vendedor, pedidoId, b.comentario.text.toString(), conversacion) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.enviando.collect { enviando = it; revisar() } }
                launch {
                    viewModel.eventos.collect { (mensaje, cerrar) ->
                        Toast.makeText(requireContext(), mensaje, Toast.LENGTH_LONG).show()
                        if (cerrar) dismiss()
                    }
                }
            }
        }
        return b.root
    }

    /** Completa desde el inicio, para que se vea el botón de enviar. */
    override fun onStart() {
        super.onStart()
        expandirHoja()
    }

    private fun chipsUnicos(grupo: ChipGroup, textos: List<String>, elegido: Int, alElegir: (Int) -> Unit) {
        val chips = textos.mapIndexed { i, texto ->
            ChipFiltro(requireContext()).apply {
                text = texto
                cerrarAlActivar = false
                activo = i == elegido
                grupo.addView(this)
            }
        }
        chips.forEachIndexed { i, chip ->
            chip.setOnClickListener {
                chips.forEachIndexed { j, otro -> otro.activo = i == j }
                alElegir(i)
            }
        }
    }

    companion object {
        private const val VENDEDOR = "vendedor"
        private const val PEDIDO = "pedidoId"
        private const val PRODUCTO = "productoId"
        private const val ANUNCIOS = "anuncios"
        private const val CONVERSACION = "conversacion"
        private const val TAG = "reporte_sheet"

        fun deUnPedido(fm: FragmentManager, vendedor: String, pedidoId: Int, productoId: Int) =
            mostrar(fm, Bundle().apply { putString(VENDEDOR, vendedor); putInt(PEDIDO, pedidoId); putInt(PRODUCTO, productoId) })

        fun deUnaConversacion(fm: FragmentManager, persona: String, pedidoId: Int) =
            mostrar(fm, Bundle().apply { putString(VENDEDOR, persona); putInt(PEDIDO, pedidoId); putBoolean(CONVERSACION, true) })

        fun deUnPerfil(fm: FragmentManager, vendedor: String, anuncios: List<Int>) =
            mostrar(fm, Bundle().apply { putString(VENDEDOR, vendedor); putIntArray(ANUNCIOS, anuncios.toIntArray()) })

        private fun mostrar(fm: FragmentManager, argumentos: Bundle) {
            if (fm.findFragmentByTag(TAG) == null) ReporteBottomSheet().apply { arguments = argumentos }.show(fm, TAG)
        }
    }
}

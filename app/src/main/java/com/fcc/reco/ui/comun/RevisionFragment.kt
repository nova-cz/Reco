package com.fcc.reco.ui.comun

import android.os.Bundle
import android.text.InputFilter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.fragment.findNavController
import com.fcc.reco.R
import com.fcc.reco.data.Repositorios
import com.fcc.reco.data.model.AnuncioPorRevisar
import com.fcc.reco.data.model.ConversacionReportada
import com.fcc.reco.databinding.FragmentRevisionBinding
import com.fcc.reco.databinding.ItemConversacionBinding
import com.fcc.reco.databinding.ItemRevisionBinding
import com.fcc.reco.domain.ReglasModeracion
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class RevisionViewModel : ViewModel() {
    private val repo = Repositorios.moderacion
    val pendientes = repo.pendientes
    val conversaciones = repo.conversaciones

    /** Verdadero mientras se lee la lista o se guarda una decisión. */
    private val _ocupado = MutableStateFlow(false)
    val ocupado: StateFlow<Boolean> = _ocupado.asStateFlow()

    private val _mensajes = Channel<Int>(Channel.BUFFERED)
    val mensajes = _mensajes.receiveAsFlow()

    fun refrescar() = ejecutar(R.string.revision_error_leer, null) { repo.refrescar() }
    fun aprobar(id: Int) = ejecutar(R.string.revision_error, R.string.revision_aprobado) { repo.aprobar(id) }
    fun rechazar(id: Int, motivo: String) = ejecutar(R.string.revision_error, R.string.revision_rechazado) { repo.rechazar(id, motivo) }

    fun revisarConversacion(pedidoId: Int) =
        ejecutar(R.string.revision_error, R.string.revision_conversacion_lista) { repo.revisarConversacion(pedidoId) }

    private fun ejecutar(siFalla: Int, siSale: Int?, accion: suspend () -> Result<Unit>) {
        if (_ocupado.value) return
        viewModelScope.launch {
            _ocupado.value = true
            val resultado = accion()
            _ocupado.value = false
            (if (resultado.isSuccess) siSale else siFalla)?.let { _mensajes.send(it) }
        }
    }
}

/** Cuenta → Revisión (moderador): anuncios en revisión con sus fotos y datos; aprobar o rechazar con motivo. */
class RevisionFragment : Fragment(R.layout.fragment_revision) {

    private val viewModel: RevisionViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentRevisionBinding.bind(view)
        b.raiz.ajustarPorBarrasDelSistema(arriba = true, abajo = true)
        b.botonAtras.setOnClickListener { findNavController().popBackStack() }
        viewModel.refrescar()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.pendientes.collect { pintar(b, it, viewModel.ocupado.value) } }
                launch { viewModel.ocupado.collect { pintar(b, viewModel.pendientes.value, it) } }
                launch { viewModel.conversaciones.collect { pintar(b, viewModel.pendientes.value, viewModel.ocupado.value) } }
                launch { viewModel.mensajes.collect { Toast.makeText(requireContext(), it, Toast.LENGTH_SHORT).show() } }
            }
        }
    }

    private fun pintar(b: FragmentRevisionBinding, pendientes: List<AnuncioPorRevisar>, ocupado: Boolean) {
        val conversaciones = viewModel.conversaciones.value
        b.estado.visibility = if (pendientes.isEmpty() && conversaciones.isEmpty()) View.VISIBLE else View.GONE
        b.tituloConversaciones.visibility = if (conversaciones.isEmpty()) View.GONE else View.VISIBLE
        b.conversaciones.removeAllViews()
        conversaciones.forEach { b.conversaciones.addView(tarjetaConversacion(it, b.conversaciones, ocupado)) }
        b.estado.setText(if (ocupado) R.string.revision_cargando else R.string.revision_vacia)
        b.lista.removeAllViews()
        val inflater = LayoutInflater.from(requireContext())
        pendientes.forEach { b.lista.addView(tarjeta(inflater, b.lista, it, ocupado)) }
    }

    private fun tarjetaConversacion(c: ConversacionReportada, padre: ViewGroup, ocupado: Boolean): View {
        val v = ItemConversacionBinding.inflate(LayoutInflater.from(requireContext()), padre, false)
        v.titulo.text = c.equipo
        v.partes.text = getString(R.string.revision_partes, c.comprador, c.vendedor)
        v.motivos.text = c.motivos.joinToString("\n• ", "• ")
        v.botonVer.setOnClickListener { verConversacion(c) }
        v.botonRevisada.isEnabled = !ocupado
        v.botonRevisada.setOnClickListener { viewModel.revisarConversacion(c.pedidoId) }
        return v.root
    }

    /** Solo lectura: quien modera no escribe en la conversación. */
    private fun verConversacion(c: ConversacionReportada) {
        val texto = c.mensajes.joinToString("\n\n") { m ->
            val papel = getString(if (m.mio) R.string.revision_comprador else R.string.revision_vendedor_papel)
            "${m.autor} ($papel) · ${m.creado.comoFechaHora()}\n${m.texto}"
        }.ifEmpty { getString(R.string.chat_vacio_moderador) }
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.revision_conversacion)
            .setMessage(texto)
            .setPositiveButton(R.string.entendido, null)
            .show()
    }

    private fun tarjeta(inflater: LayoutInflater, padre: ViewGroup, a: AnuncioPorRevisar, ocupado: Boolean): View {
        val c = ItemRevisionBinding.inflate(inflater, padre, false)
        val lado = c.root.dp(150)
        a.fotos.forEachIndexed { i, foto ->
            val marco = FrameLayout(requireContext()).apply {
                setBackgroundResource(R.drawable.bg_foto_placeholder)
                clipToOutline = true
            }
            val imagen = ImageView(requireContext()).apply { contentDescription = getString(R.string.revision_foto, i + 1) }
            marco.addView(imagen, FrameLayout.LayoutParams(-1, -1))
            c.fotos.addView(marco, LinearLayout.LayoutParams(lado, lado).apply { if (i > 0) marginStart = c.root.dp(8) })
            imagen.mostrarFoto(listOf(foto), a.categoria.icono)
        }
        c.titulo.text = a.titulo
        c.vendedor.text = getString(R.string.revision_vendedor, a.vendedor)
        c.precio.text = getString(R.string.revision_precio, a.precio.comoPrecio(), a.precioReferencia.comoPrecio())
        val datos = buildList {
            add(getString(R.string.grado_etiqueta, a.grado.letra, a.grado.etiqueta))
            add(a.color)
            a.saludBateria?.let { add(getString(R.string.bateria_valor, it)) }
            add(getString(R.string.revision_identificador, a.identificador))
        }
        c.datos.text = datos.joinToString(" · ")
        c.extras.text = listOfNotNull(
            a.accesorios.takeIf { it.isNotBlank() }?.let { getString(R.string.revision_incluye, it) },
            a.descripcion
        ).joinToString("\n")
        c.extras.visibility = if (c.extras.text.isBlank()) View.GONE else View.VISIBLE
        val avisos = buildList {
            if (a.revisionManual) add(getString(R.string.revision_precio_fuera))
            if (a.pideCertificado) add(getString(R.string.revision_pide_certificado))
            if (a.reportes.isNotEmpty()) add(getString(R.string.revision_reportes, a.reportes.size, a.reportes.joinToString("\n• ", "• ")))
        }
        c.avisos.text = avisos.joinToString("\n")
        c.avisos.visibility = if (avisos.isEmpty()) View.GONE else View.VISIBLE
        c.botonAprobar.isEnabled = !ocupado
        c.botonRechazar.isEnabled = !ocupado
        c.botonAprobar.setOnClickListener { viewModel.aprobar(a.id) }
        c.botonRechazar.setOnClickListener { pedirMotivo(a.id) }
        return c.root
    }

    private fun pedirMotivo(id: Int) {
        val campo = EditText(requireContext()).apply {
            hint = getString(R.string.revision_motivo_hint)
            filters = arrayOf(InputFilter.LengthFilter(ReglasModeracion.LARGO_MOTIVO))
        }
        val margen = (24 * resources.displayMetrics.density).toInt()
        val contenedor = FrameLayout(requireContext()).apply { setPadding(margen, 8, margen, 0); addView(campo) }
        val dialogo = AlertDialog.Builder(requireContext())
            .setTitle(R.string.revision_motivo_titulo)
            .setView(contenedor)
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.revision_rechazar, null)
            .create()
        dialogo.setOnShowListener {
            dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val motivo = campo.text.toString()
                if (!ReglasModeracion.motivoValido(motivo)) campo.error = getString(R.string.revision_falta_motivo)
                else { dialogo.dismiss(); viewModel.rechazar(id, motivo) }
            }
        }
        dialogo.show()
    }
}

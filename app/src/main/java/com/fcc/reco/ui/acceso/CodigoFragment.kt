package com.fcc.reco.ui.acceso

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.fcc.reco.R
import com.fcc.reco.databinding.FragmentCodigoBinding
import com.fcc.reco.domain.Campos
import com.fcc.reco.ui.comun.Dato
import com.fcc.reco.ui.comun.Formulario
import com.fcc.reco.ui.comun.ajustarPorBarrasDelSistema
import kotlinx.coroutines.launch

/** El código de 6 dígitos que llegó al correo: para crear la cuenta, verificar al estudiante o cambiar la contraseña. */
class CodigoFragment : Fragment(R.layout.fragment_codigo) {

    private val viewModel: AccesoViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentCodigoBinding.bind(view)
        b.raiz.ajustarPorBarrasDelSistema()
        val proposito = Proposito.valueOf(requireArguments().getString(PROPOSITO)!!)
        val correo = requireArguments().getString(CORREO)!!

        viewModel.limpiarError()
        b.botonAtras.setOnClickListener { findNavController().popBackStack() }
        b.subtitulo.text = getString(R.string.codigo_enviado_a, correo)

        val formulario = Formulario {}
        formulario.campo(b.campoCodigo, Dato.CODIGO, Campos::codigo)
        fun pintarBoton(cargando: Boolean) {
            b.botonConfirmar.isEnabled = formulario.valido && !cargando
            b.botonConfirmar.setText(if (cargando) R.string.entrando else R.string.codigo_confirmar)
        }
        b.campoCodigo.editText.doAfterTextChanged {
            viewModel.limpiarError()
            pintarBoton(viewModel.estado.value.cargando)
        }
        b.botonConfirmar.setOnClickListener { viewModel.confirmarCodigo(proposito, correo, b.campoCodigo.texto) }
        b.reenviar.setOnClickListener { viewModel.reenviarCodigo(proposito, correo) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.estado.collect { estado ->
                    pintarBoton(estado.cargando)
                    b.reenviar.isEnabled = !estado.cargando
                    b.error.isVisible = estado.error != null
                    estado.error?.let { b.error.setText(it) }
                }
            }
        }
        recolectarEventosAcceso(viewModel)
    }

    companion object {
        private const val PROPOSITO = "proposito"
        private const val CORREO = "correo"

        fun argumentos(proposito: Proposito, correo: String) = bundleOf(PROPOSITO to proposito.name, CORREO to correo)
    }
}

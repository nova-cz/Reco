package com.fcc.reco.ui.acceso

import android.os.Bundle
import android.view.View
import androidx.activity.addCallback
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.fcc.reco.R
import com.fcc.reco.databinding.FragmentNuevaClaveBinding
import com.fcc.reco.domain.Campos
import com.fcc.reco.ui.comun.Dato
import com.fcc.reco.ui.comun.Formulario
import com.fcc.reco.ui.comun.ajustarPorBarrasDelSistema
import kotlinx.coroutines.launch

/** La contraseña nueva, después de confirmar el código. */
class NuevaClaveFragment : Fragment(R.layout.fragment_nueva_clave) {

    private val viewModel: AccesoViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentNuevaClaveBinding.bind(view)
        b.raiz.ajustarPorBarrasDelSistema()
        viewModel.limpiarError()

        fun salir() {
            viewModel.cancelarClaveNueva()
            findNavController().popBackStack()
        }
        b.botonAtras.setOnClickListener { salir() }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) { salir() }

        val formulario = Formulario {}
        formulario.campo(b.campoClave, Dato.CLAVE, Campos::clave)
        formulario.campo(b.campoRepetir, Dato.CLAVE) { Campos.confirmacion(b.campoClave.texto, it) }
        fun pintarBoton(cargando: Boolean) {
            b.botonGuardar.isEnabled = formulario.valido && !cargando
            b.botonGuardar.setText(if (cargando) R.string.guardando else R.string.clave_guardar)
        }
        listOf(b.campoClave, b.campoRepetir).forEach { campo ->
            campo.editText.doAfterTextChanged {
                // La repetición depende de la primera: se revisan las dos.
                formulario.revisar()
                viewModel.limpiarError()
                pintarBoton(viewModel.estado.value.cargando)
            }
        }
        b.botonGuardar.setOnClickListener { viewModel.guardarClaveNueva(b.campoClave.texto) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.estado.collect { estado ->
                    pintarBoton(estado.cargando)
                    b.error.isVisible = estado.error != null
                    estado.error?.let { b.error.setText(it) }
                }
            }
        }
        recolectarEventosAcceso(viewModel)
    }
}

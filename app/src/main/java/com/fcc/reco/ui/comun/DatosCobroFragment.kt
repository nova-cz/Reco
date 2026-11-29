package com.fcc.reco.ui.comun

import android.app.Application
import android.os.Bundle
import android.view.View
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.fcc.reco.R
import com.fcc.reco.data.Repositorios
import com.fcc.reco.data.local.SesionLocal
import com.fcc.reco.databinding.FragmentDatosCobroBinding
import com.fcc.reco.domain.ValidadorVendedor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DatosCobroViewModel(aplicacion: Application) : EdicionViewModel(aplicacion) {
    val clabeActual: String = SesionLocal(aplicacion).leer()?.vendedor?.clabe.orEmpty()

    private var clabe = clabeActual
    private val _error = MutableStateFlow<Int?>(null)
    val error: StateFlow<Int?> = _error.asStateFlow()

    fun ponerClabe(texto: String) {
        clabe = texto
        _error.value = null
    }

    fun guardar() {
        if (!ValidadorVendedor.clabeValida(clabe)) {
            _error.value = R.string.error_clabe
            return
        }
        guardarCambios { Repositorios.perfil.actualizarClabe(ValidadorVendedor.soloDigitos(clabe)) }
    }
}

/** Cuenta → Datos de cobro (vendedor): la CLABE simulada de 18 dígitos. */
class DatosCobroFragment : Fragment(R.layout.fragment_datos_cobro) {

    private val viewModel: DatosCobroViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentDatosCobroBinding.bind(view)
        b.raiz.ajustarPorBarrasDelSistema(arriba = true, abajo = true)
        b.botonAtras.setOnClickListener { findNavController().popBackStack() }
        b.campoClabe.texto = viewModel.clabeActual
        b.campoClabe.editText.doAfterTextChanged { viewModel.ponerClabe(it?.toString().orEmpty()) }
        b.botonGuardar.setOnClickListener { viewModel.guardar() }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.error.collect { e -> b.campoClabe.ponerError(e?.let { getString(it) }) }
            }
        }
        observarGuardado(viewModel, b.botonGuardar)
    }
}

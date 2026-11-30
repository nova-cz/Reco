package com.fcc.reco.ui.comun

import android.app.Application
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.fragment.findNavController
import com.fcc.reco.R
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** Lo común de las pantallas "editar y guardar" de Cuenta. */
abstract class EdicionViewModel(aplicacion: Application) : AndroidViewModel(aplicacion) {
    private val _guardando = MutableStateFlow(false)
    val guardando: StateFlow<Boolean> = _guardando.asStateFlow()

    private val _resultado = Channel<Boolean>(Channel.BUFFERED)
    /** Verdadero si se guardó. */
    val resultado = _resultado.receiveAsFlow()

    protected fun guardarCambios(accion: suspend () -> Unit) {
        if (_guardando.value) return
        viewModelScope.launch {
            _guardando.value = true
            val salio = runCatching { accion() }.isSuccess
            _guardando.value = false
            _resultado.send(salio)
        }
    }
}

/** Deshabilita el botón mientras guarda (o si los datos no son [valido]s); al terminar avisa y, si salió bien, regresa. */
fun Fragment.observarGuardado(viewModel: EdicionViewModel, boton: BotonPildora, valido: () -> Boolean = { true }) {
    viewLifecycleOwner.lifecycleScope.launch {
        viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch {
                viewModel.guardando.collect {
                    boton.isEnabled = !it && valido()
                    boton.setText(if (it) R.string.guardando else R.string.guardar)
                }
            }
            launch {
                viewModel.resultado.collect { salio ->
                    Toast.makeText(requireContext(), if (salio) R.string.guardado else R.string.error_guardar, Toast.LENGTH_SHORT).show()
                    if (salio) findNavController().popBackStack()
                }
            }
        }
    }
}

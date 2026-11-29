package com.fcc.reco.ui.comun

import android.app.Application
import android.os.Bundle
import android.view.View
import android.widget.PopupMenu
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.fcc.reco.R
import com.fcc.reco.data.DatosSimulados
import com.fcc.reco.data.Repositorios
import com.fcc.reco.data.local.SesionLocal
import com.fcc.reco.databinding.FragmentMisDatosBinding
import com.fcc.reco.domain.ValidadorVendedor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EstadoMisDatos(
    val nombre: String = "",
    val carrera: String = "",
    val telefono: String = "",
    val errorNombre: Int? = null,
    val errorTelefono: Int? = null
)

class MisDatosViewModel(aplicacion: Application) : EdicionViewModel(aplicacion) {
    private val sesion = SesionLocal(aplicacion).leer()

    private val _estado = MutableStateFlow(
        EstadoMisDatos(sesion?.nombre.orEmpty(), sesion?.carrera.orEmpty(), sesion?.telefono?.ifEmpty { sesion.vendedor?.telefono }.orEmpty())
    )
    val estado: StateFlow<EstadoMisDatos> = _estado.asStateFlow()

    fun ponerNombre(texto: String) = _estado.update { it.copy(nombre = texto, errorNombre = null) }
    fun ponerTelefono(texto: String) = _estado.update { it.copy(telefono = texto, errorTelefono = null) }
    fun elegirCarrera(carrera: String) = _estado.update { it.copy(carrera = carrera) }

    fun guardar() {
        val e = _estado.value
        val errorNombre = if (ValidadorVendedor.nombreValido(e.nombre)) null else R.string.error_nombre
        val telefonoBien = ValidadorVendedor.telefonoDePerfilValido(e.telefono, sesion?.esVendedor == true)
        _estado.update { it.copy(errorNombre = errorNombre, errorTelefono = if (telefonoBien) null else R.string.error_telefono) }
        if (errorNombre != null || !telefonoBien) return
        guardarCambios {
            Repositorios.perfil.actualizarDatos(e.nombre.trim(), e.carrera, ValidadorVendedor.soloDigitos(e.telefono))
        }
    }
}

/** Cuenta → Mis datos: nombre, carrera y teléfono. */
class MisDatosFragment : Fragment(R.layout.fragment_mis_datos) {

    private val viewModel: MisDatosViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentMisDatosBinding.bind(view)
        b.raiz.ajustarPorBarrasDelSistema(arriba = true, abajo = true)
        b.botonAtras.setOnClickListener { findNavController().popBackStack() }

        val inicial = viewModel.estado.value
        b.campoNombre.texto = inicial.nombre
        b.campoTelefono.texto = inicial.telefono
        b.campoNombre.editText.doAfterTextChanged { viewModel.ponerNombre(it?.toString().orEmpty()) }
        b.campoTelefono.editText.doAfterTextChanged { viewModel.ponerTelefono(it?.toString().orEmpty()) }
        b.selectorCarrera.setOnClickListener {
            PopupMenu(requireContext(), b.selectorCarrera).apply {
                DatosSimulados.carreras.forEachIndexed { i, c -> menu.add(0, i, i, c) }
                setOnMenuItemClickListener { viewModel.elegirCarrera(DatosSimulados.carreras[it.itemId]); true }
                show()
            }
        }
        b.botonGuardar.setOnClickListener { viewModel.guardar() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.estado.collect { e ->
                    b.carreraTexto.text = e.carrera
                    b.campoNombre.ponerError(e.errorNombre?.let { getString(it) })
                    b.campoTelefono.ponerError(e.errorTelefono?.let { getString(it) })
                }
            }
        }
        observarGuardado(viewModel, b.botonGuardar)
    }
}

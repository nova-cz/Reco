package com.fcc.reco.ui.comun

import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewModelScope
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
import com.fcc.reco.data.local.AlmacenFotos
import com.fcc.reco.data.local.SesionLocal
import com.fcc.reco.databinding.FragmentMisDatosBinding
import com.fcc.reco.domain.ValidadorVendedor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EstadoMisDatos(
    val nombre: String = "",
    val carrera: String = "",
    val telefono: String = "",
    val errorNombre: Int? = null,
    val errorTelefono: Int? = null,
    val foto: String? = null
)

class MisDatosViewModel(aplicacion: Application) : EdicionViewModel(aplicacion) {
    private val local = SesionLocal(aplicacion)
    private val sesion = local.leer()

    private val _avisos = Channel<Int>(Channel.BUFFERED)
    val avisos = _avisos.receiveAsFlow()
    private var cambiandoFoto = false

    private val _estado = MutableStateFlow(
        EstadoMisDatos(
            sesion?.nombre.orEmpty(), sesion?.carrera.orEmpty(), sesion?.telefono?.ifEmpty { sesion.vendedor?.telefono }.orEmpty(),
            foto = sesion?.foto
        )
    )
    val estado: StateFlow<EstadoMisDatos> = _estado.asStateFlow()

    fun ponerNombre(texto: String) = _estado.update { it.copy(nombre = texto, errorNombre = null) }
    fun ponerTelefono(texto: String) = _estado.update { it.copy(telefono = texto, errorTelefono = null) }
    fun elegirCarrera(carrera: String) = _estado.update { it.copy(carrera = carrera) }

    /** La foto se guarda al elegirla (null la quita); los demás datos, con "Guardar". */
    fun cambiarFoto(elegida: Uri?) {
        if (cambiandoFoto) return
        cambiandoFoto = true
        viewModelScope.launch {
            val salio = runCatching {
                val archivo = elegida?.let { uri ->
                    withContext(Dispatchers.IO) { AlmacenFotos.guardar(getApplication(), uri, AlmacenFotos.LADO_PERFIL) }
                        ?: error("No se pudo leer la foto")
                }
                Repositorios.perfil.actualizarFoto(archivo)
            }.isSuccess
            if (salio) _estado.update { it.copy(foto = local.leer()?.foto) }
            _avisos.send(if (salio) R.string.guardado else R.string.error_guardar)
            cambiandoFoto = false
        }
    }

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

    private val registro = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.cambiarFoto(uri)
    }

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
        b.cambiarFoto.setOnClickListener { registro.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        b.avatar.setOnClickListener { b.cambiarFoto.performClick() }
        b.quitarFoto.setOnClickListener { viewModel.cambiarFoto(null) }
        b.botonGuardar.setOnClickListener { viewModel.guardar() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.avisos.collect { Toast.makeText(requireContext(), it, Toast.LENGTH_SHORT).show() } }
                viewModel.estado.collect { e ->
                    b.avatar.configurarConNombre(
                        e.nombre, ContextCompat.getColor(requireContext(), R.color.azul), ContextCompat.getColor(requireContext(), R.color.verde_reco)
                    )
                    b.avatar.mostrarFoto(e.foto)
                    b.quitarFoto.visibility = if (e.foto == null) View.GONE else View.VISIBLE
                    b.carreraTexto.text = e.carrera
                    b.campoNombre.ponerError(e.errorNombre?.let { getString(it) })
                    b.campoTelefono.ponerError(e.errorTelefono?.let { getString(it) })
                }
            }
        }
        observarGuardado(viewModel, b.botonGuardar)
    }
}

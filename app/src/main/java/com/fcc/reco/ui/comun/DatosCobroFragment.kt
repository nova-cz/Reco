package com.fcc.reco.ui.comun

import android.app.Application
import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.fcc.reco.R
import com.fcc.reco.data.Repositorios
import com.fcc.reco.data.local.SesionLocal
import com.fcc.reco.databinding.FragmentDatosCobroBinding
import com.fcc.reco.domain.Campos

class DatosCobroViewModel(aplicacion: Application) : EdicionViewModel(aplicacion) {
    val clabeActual: String = SesionLocal(aplicacion).leer()?.vendedor?.clabe.orEmpty()

    fun guardar(clabe: String) {
        if (Campos.clabe(clabe) != null) return
        guardarCambios { Repositorios.perfil.actualizarClabe(clabe) }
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
        val formulario = Formulario { b.botonGuardar.isEnabled = it && !viewModel.guardando.value }
        formulario.campo(b.campoClabe, Dato.CLABE, Campos::clabe)
        b.botonGuardar.setOnClickListener { viewModel.guardar(b.campoClabe.texto) }
        observarGuardado(viewModel, b.botonGuardar) { formulario.valido }
    }
}

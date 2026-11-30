package com.fcc.reco.ui.acceso

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.fcc.reco.R
import com.fcc.reco.data.Repositorios
import com.fcc.reco.data.remote.Nube
import com.fcc.reco.databinding.FragmentVerificarEstudianteBinding
import com.fcc.reco.ui.comun.ajustarPorBarrasDelSistema
import kotlinx.coroutines.launch

class VerificarEstudianteFragment : Fragment(R.layout.fragment_verificar_estudiante) {

    private val viewModel: AccesoViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentVerificarEstudianteBinding.bind(view)
        b.raiz.ajustarPorBarrasDelSistema()

        b.botonAtras.setOnClickListener {
            if (!findNavController().popBackStack()) requireActivity().finish()
        }
        b.enlaceNoAparece.setOnClickListener {
            Toast.makeText(requireContext(), R.string.universidad_no_aparece_msg, Toast.LENGTH_SHORT).show()
        }

        if (!Repositorios.usaNube) {
            // Datos simulados (switch de debug): portal institucional simulado que regresa por reco://verificado.
            b.botonInstitucional.setOnClickListener {
                startActivity(Intent(requireContext(), PortalSimuladoActivity::class.java))
            }
        } else conCodigo(b)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.estado.collect { b.botonInstitucional.isEnabled = !it.cargando }
            }
        }
        recolectarEventosAcceso(viewModel)
    }

    /** Supabase: un código de 6 dígitos al correo institucional con el que se creó la cuenta. */
    private fun conCodigo(b: FragmentVerificarEstudianteBinding) {
        b.paso1.setText(R.string.verifica_codigo_paso_1)
        b.paso2.setText(R.string.verifica_codigo_paso_2)
        val correo = viewModel.sesion()?.correo.orEmpty()
        when {
            // Sin SMTP configurado no sale ningún correo: no se muestran botones que fallen.
            !Nube.smtpActivo -> {
                b.descripcion.setText(R.string.verificacion_pronto)
                b.botonInstitucional.isVisible = false
            }
            Repositorios.verificacion.dominioValido(correo) -> {
                b.descripcion.text = getString(R.string.verifica_codigo_desc, correo)
                b.botonInstitucional.setText(R.string.recibir_codigo)
                b.botonInstitucional.setOnClickListener { viewModel.pedirCodigoVerificacion() }
            }
            // La cuenta usa otro correo: solo se puede verificar la cuenta del correo institucional.
            else -> {
                b.descripcion.text = getString(R.string.verifica_otro_correo, correo)
                b.botonInstitucional.setText(R.string.verifica_crear_institucional)
                b.botonInstitucional.setOnClickListener { requireActivity().cerrarSesionYSalir() }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.revisarVerificacion()
    }
}

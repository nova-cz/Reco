package com.fcc.reco.ui.acceso

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.fcc.reco.R
import com.fcc.reco.data.Repositorios
import com.fcc.reco.data.remote.Nube
import com.fcc.reco.domain.Campos
import com.fcc.reco.domain.ValidadorAcceso
import com.fcc.reco.databinding.FragmentIniciarSesionBinding
import com.fcc.reco.ui.comun.Dato
import com.fcc.reco.ui.comun.Formulario
import com.fcc.reco.ui.comun.ajustarPorBarrasDelSistema
import kotlinx.coroutines.launch

/** Sirve para iniciar sesión y, con `modoRegistro`, para crear cuenta (mismo diseño). */
class IniciarSesionFragment : Fragment(R.layout.fragment_iniciar_sesion) {

    private val viewModel: AccesoViewModel by activityViewModels()
    private var esRegistro = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentIniciarSesionBinding.bind(view)
        b.raiz.ajustarPorBarrasDelSistema()
        esRegistro = arguments?.getBoolean("modoRegistro") ?: false
        aplicarModo(b)

        viewModel.limpiarError()
        b.botonAtras.setOnClickListener { findNavController().popBackStack() }

        val formulario = Formulario {}
        formulario.campo(b.campoCorreo, Dato.CORREO, Campos::correo)
        formulario.campo(b.campoContrasena, Dato.CLAVE, Campos::clave)
        fun pintarBotones(cargando: Boolean) {
            b.botonPrincipal.isEnabled = formulario.valido && !cargando
            b.botonGoogle.isEnabled = !cargando
            // Para recuperar la contraseña basta con un correo bien escrito.
            b.olvidaste.isEnabled = !cargando && Campos.correo(b.campoCorreo.texto) == null
            b.olvidaste.alpha = if (b.olvidaste.isEnabled) 1f else 0.5f
            b.botonPrincipal.text = when {
                cargando -> getString(R.string.entrando)
                esRegistro -> getString(R.string.crear_cuenta)
                else -> getString(R.string.iniciar_sesion)
            }
        }
        listOf(b.campoCorreo, b.campoContrasena).forEach { campo ->
            campo.editText.doAfterTextChanged {
                viewModel.limpiarError()
                pintarBotones(viewModel.estado.value.cargando)
            }
        }
        b.olvidaste.setOnClickListener { viewModel.recuperarClave(b.campoCorreo.texto) }
        b.enlaceCambio.setOnClickListener {
            esRegistro = !esRegistro
            viewModel.limpiarError()
            aplicarModo(b)
            pintarBotones(viewModel.estado.value.cargando)
        }
        b.botonPrincipal.setOnClickListener {
            viewModel.iniciar(b.campoCorreo.texto, b.campoContrasena.texto, esRegistro)
        }
        b.bloqueGoogle.visibility =
            if (ValidadorAcceso.ofreceGoogle(Nube.googleActivo, Repositorios.usaNube)) View.VISIBLE else View.GONE
        b.botonGoogle.setOnClickListener { viewModel.continuarConGoogle() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.estado.collect { estado ->
                    pintarBotones(estado.cargando)
                    b.error.isVisible = estado.error != null
                    estado.error?.let { b.error.setText(it) }
                }
            }
        }
        recolectarEventosAcceso(viewModel)
    }

    private fun aplicarModo(b: FragmentIniciarSesionBinding) {
        b.titulo.setText(if (esRegistro) R.string.registro_titulo else R.string.login_titulo)
        b.subtitulo.setText(if (esRegistro) R.string.registro_subtitulo else R.string.login_subtitulo)
        b.botonPrincipal.setText(if (esRegistro) R.string.crear_cuenta else R.string.iniciar_sesion)
        b.enlaceCambio.setText(if (esRegistro) R.string.con_cuenta else R.string.sin_cuenta)
        val ofrece = ValidadorAcceso.ofreceRecuperarClave(Nube.smtpActivo, Repositorios.usaNube, esRegistro)
        b.olvidaste.visibility = if (ofrece) View.VISIBLE else View.GONE
    }
}

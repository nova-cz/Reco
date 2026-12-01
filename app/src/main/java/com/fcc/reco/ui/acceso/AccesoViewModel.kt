package com.fcc.reco.ui.acceso

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fcc.reco.R
import com.fcc.reco.data.Repositorios
import com.fcc.reco.data.model.Sesion
import com.fcc.reco.data.repository.AuthRepository
import com.fcc.reco.data.repository.Entrada
import com.fcc.reco.data.repository.PerfilRepository
import com.fcc.reco.data.repository.VerificacionRepository
import com.fcc.reco.domain.ErrorCuenta
import com.fcc.reco.domain.FalloCuenta
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** [error] es el aviso general del formulario (lo de cada campo lo pone la propia pantalla). */
data class EstadoAcceso(
    val cargando: Boolean = false,
    val error: Int? = null
)

/** Para qué es el código que llegó al correo. */
enum class Proposito { REGISTRO, RECUPERACION, VERIFICACION }

/** Cosas que el ViewModel le pide hacer a la pantalla (se consumen una sola vez). */
sealed interface EventoAcceso {
    data object IrAVerificar : EventoAcceso
    data object MostrarCarrera : EventoAcceso
    data object AbrirApp : EventoAcceso
    data class IrACodigo(val proposito: Proposito, val correo: String) : EventoAcceso
    data object IrANuevaClave : EventoAcceso
    data class Mensaje(val texto: Int) : EventoAcceso
}

/** ViewModel compartido por todo el flujo de acceso. */
class AccesoViewModel(aplicacion: Application) : AndroidViewModel(aplicacion) {

    // Siempre se leen de Repositorios: el switch de debug puede cambiar la implementación.
    private val auth: AuthRepository get() = Repositorios.auth
    private val verificacion: VerificacionRepository get() = Repositorios.verificacion
    private val perfil: PerfilRepository get() = Repositorios.perfil

    private val _estado = MutableStateFlow(EstadoAcceso())
    val estado: StateFlow<EstadoAcceso> = _estado.asStateFlow()

    private val _eventos = Channel<EventoAcceso>(Channel.BUFFERED)
    val eventos = _eventos.receiveAsFlow()

    /** La contraseña escrita al registrarse, solo en memoria: se guarda al confirmar el código (la base borra la previa). */
    private var clavePendiente: String? = null

    fun sesion(): Sesion? = auth.sesionActual()

    /** Al abrir la app sin sesión: una que haya quedado a medias (código confirmado sin contraseña) se descarta. */
    fun descartarSesionAMedias() {
        if (Repositorios.usaNube) auth.cerrarSesion()
    }

    fun limpiarError() {
        _estado.value = _estado.value.copy(error = null)
    }

    fun iniciar(correo: String, clave: String, esRegistro: Boolean) = ocupado {
        val resultado = if (esRegistro) auth.registrarConCorreo(correo, clave) else auth.iniciarConCorreo(correo, clave)
        resultado.fold(
            onSuccess = { entrada ->
                when (entrada) {
                    is Entrada.Dentro -> continuar(entrada.sesion)
                    is Entrada.FaltaCodigo -> {
                        clavePendiente = clave
                        _eventos.send(EventoAcceso.IrACodigo(Proposito.REGISTRO, entrada.correo))
                        if (!entrada.enviado) _eventos.send(EventoAcceso.Mensaje(R.string.codigo_no_reenviado))
                    }
                }
            },
            onFailure = { error ->
                val mensaje = when (falloDe(error)) {
                    FalloCuenta.YA_EXISTE -> R.string.error_cuenta_existe
                    FalloCuenta.CLAVE_DEBIL -> R.string.error_clave_debil
                    FalloCuenta.ESPERA -> R.string.error_espera
                    FalloCuenta.LIMITE -> R.string.error_limite
                    else -> R.string.error_sesion
                }
                _estado.value = EstadoAcceso(error = mensaje)
            }
        )
    }

    /** "¿Olvidaste tu contraseña?": manda el código y abre la pantalla para escribirlo. */
    fun recuperarClave(correo: String) = ocupado {
        val resultado = auth.recuperarClave(correo)
        val reciente = resultado.exceptionOrNull()?.let { falloDe(it) } == FalloCuenta.ESPERA
        if (resultado.isSuccess || reciente) {
            _eventos.send(EventoAcceso.IrACodigo(Proposito.RECUPERACION, correo.trim().lowercase()))
            if (reciente) _eventos.send(EventoAcceso.Mensaje(R.string.codigo_no_reenviado))
        } else _eventos.send(EventoAcceso.Mensaje(R.string.error_codigo_envio))
    }

    /** Verificar estudiante: el código va al correo institucional de la cuenta abierta. */
    fun pedirCodigoVerificacion() = ocupado {
        val correo = sesion()?.correo ?: return@ocupado
        verificacion.enviarCodigo(correo).fold(
            onSuccess = { enviado ->
                _eventos.send(EventoAcceso.IrACodigo(Proposito.VERIFICACION, correo))
                if (!enviado) _eventos.send(EventoAcceso.Mensaje(R.string.codigo_no_reenviado))
            },
            onFailure = { _eventos.send(EventoAcceso.Mensaje(R.string.error_codigo_envio)) }
        )
    }

    fun confirmarCodigo(proposito: Proposito, correo: String, codigo: String) = ocupado {
        when (proposito) {
            Proposito.REGISTRO -> auth.confirmarRegistro(correo, codigo)
                .onSuccess { guardarClaveDeRegistro() }
                .onFailure { mostrarFalloDeCodigo(it) }

            Proposito.RECUPERACION -> auth.confirmarRecuperacion(correo, codigo)
                .onSuccess { _eventos.send(EventoAcceso.IrANuevaClave) }
                .onFailure { mostrarFalloDeCodigo(it) }

            Proposito.VERIFICACION -> verificacion.confirmarCodigo(correo, codigo)
                .onSuccess { continuar(it) }
                .onFailure { mostrarFalloDeCodigo(it) }
        }
    }

    private suspend fun guardarClaveDeRegistro() {
        // Sin la contraseña en memoria (la app se cerró mientras se buscaba el código) o si no se pudo guardar, se pide.
        val sesion = clavePendiente?.let { auth.cambiarClave(it).getOrNull() }
        if (sesion == null) _eventos.send(EventoAcceso.IrANuevaClave)
        else {
            clavePendiente = null
            continuar(sesion)
        }
    }

    private fun mostrarFalloDeCodigo(error: Throwable) {
        val mensaje = when (falloDe(error)) {
            FalloCuenta.CODIGO -> R.string.error_codigo
            FalloCuenta.ESPERA -> R.string.error_espera
            FalloCuenta.LIMITE -> R.string.error_limite
            else -> R.string.error_red
        }
        _estado.value = EstadoAcceso(error = mensaje)
    }

    fun reenviarCodigo(proposito: Proposito, correo: String) = ocupado {
        val resultado = when (proposito) {
            Proposito.REGISTRO -> auth.reenviarRegistro(correo)
            Proposito.RECUPERACION -> auth.recuperarClave(correo)
            Proposito.VERIFICACION -> verificacion.enviarCodigo(correo).mapCatching { if (!it) throw ErrorCuenta(FalloCuenta.ESPERA) }
        }
        val mensaje = when {
            resultado.isSuccess -> R.string.codigo_reenviado
            falloDe(resultado.exceptionOrNull()) == FalloCuenta.ESPERA -> R.string.error_espera
            falloDe(resultado.exceptionOrNull()) == FalloCuenta.LIMITE -> R.string.error_limite
            else -> R.string.error_codigo_envio
        }
        _eventos.send(EventoAcceso.Mensaje(mensaje))
    }

    fun guardarClaveNueva(clave: String) = ocupado {
        auth.cambiarClave(clave).fold(
            onSuccess = { sesion ->
                clavePendiente = null
                _eventos.send(EventoAcceso.Mensaje(R.string.clave_guardada))
                continuar(sesion)
            },
            onFailure = {
                val mensaje = if (falloDe(it) == FalloCuenta.CLAVE_DEBIL) R.string.error_clave_debil else R.string.error_red
                _estado.value = EstadoAcceso(error = mensaje)
            }
        )
    }

    /** Salir sin escribir la contraseña nueva: no se queda una sesión a medias. */
    fun cancelarClaveNueva() {
        clavePendiente = null
        Repositorios.cerrarSesion()
    }

    private suspend fun continuar(sesion: Sesion) {
        // Con la carrera pendiente, Verificar estudiante la pide al abrirse.
        if (sesion.completa) abrirApp() else _eventos.send(EventoAcceso.IrAVerificar)
    }

    private fun falloDe(error: Throwable?): FalloCuenta = (error as? ErrorCuenta)?.fallo ?: FalloCuenta.RED

    /** Una sola operación a la vez; el botón queda deshabilitado mientras tanto. */
    private fun ocupado(accion: suspend () -> Unit) {
        if (_estado.value.cargando) return
        _estado.value = EstadoAcceso(cargando = true)
        viewModelScope.launch {
            accion()
            _estado.value = _estado.value.copy(cargando = false)
        }
    }

    /** Regreso del login institucional por `reco://verificado` (datos simulados). */
    fun procesarDeepLink(uri: Uri) {
        viewModelScope.launch {
            verificacion.procesarDeepLink(uri).fold(
                onSuccess = { _eventos.send(EventoAcceso.MostrarCarrera) },
                onFailure = {
                    val mensaje = if (it.message == "dominio") R.string.error_dominio else R.string.error_enlace
                    _eventos.send(EventoAcceso.Mensaje(mensaje))
                }
            )
        }
    }

    fun continuarConGoogle() {
        viewModelScope.launch {
            auth.iniciarGoogle().onFailure { _eventos.send(EventoAcceso.Mensaje(R.string.error_google)) }
        }
    }

    /** Volvió de Google con sesión: a la app o a verificarse. */
    fun googleDeVuelta() {
        viewModelScope.launch {
            auth.completarGoogle().fold(
                onSuccess = { continuar(it) },
                onFailure = { _eventos.send(EventoAcceso.Mensaje(R.string.error_google)) }
            )
        }
    }

    fun errorDeGoogle() {
        viewModelScope.launch { _eventos.send(EventoAcceso.Mensaje(R.string.error_google)) }
    }

    fun elegirCarrera(carrera: String) {
        viewModelScope.launch {
            runCatching { perfil.guardarCarrera(carrera) }
                .onSuccess { abrirApp() }
                .onFailure { _eventos.send(EventoAcceso.Mensaje(R.string.error_red)) }
        }
    }

    /**
     * Con Supabase, la cuenta pudo quedar verificada desde el servidor mientras esta pantalla estaba abierta (o antes de
     * volver a abrir la app): se relee el perfil y, si ya está verificada, se sigue adelante.
     */
    fun revisarVerificacion() {
        if (_estado.value.cargando) return
        viewModelScope.launch {
            val sesion = Repositorios.refrescarSesion()?.takeIf { it.verificado } ?: return@launch
            if (sesion.completa) abrirApp() else _eventos.send(EventoAcceso.MostrarCarrera)
        }
    }

    /** Carga los datos de Supabase (catálogo, pedidos, favoritos) antes de abrir la app. */
    private suspend fun abrirApp() {
        _estado.value = EstadoAcceso(cargando = true)
        val listo = preparar()
        _estado.value = EstadoAcceso()
        _eventos.send(if (listo) EventoAcceso.AbrirApp else EventoAcceso.Mensaje(R.string.error_red))
    }

    /** Falso si no hay sesión o no se pudo cargar (sin red). */
    suspend fun preparar(): Boolean = runCatching { Repositorios.precargar() }.getOrDefault(false)
}

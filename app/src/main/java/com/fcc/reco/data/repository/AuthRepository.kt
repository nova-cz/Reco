package com.fcc.reco.data.repository

import com.fcc.reco.data.local.SesionLocal
import com.fcc.reco.data.model.Sesion
import com.fcc.reco.domain.ValidadorAcceso
import kotlinx.coroutines.delay

/** Cómo termina un registro o un inicio de sesión. */
sealed interface Entrada {
    data class Dentro(val sesion: Sesion) : Entrada
    /** Falta escribir el código que va al correo. Con [enviado] falso no se pudo mandar uno nuevo. */
    data class FaltaCodigo(val correo: String, val enviado: Boolean) : Entrada
}

/** Los fallos llegan como [com.fcc.reco.domain.ErrorCuenta]. Los códigos solo existen con Supabase. */
interface AuthRepository {
    fun sesionActual(): Sesion?
    suspend fun registrarConCorreo(correo: String, clave: String): Result<Entrada>
    suspend fun iniciarConCorreo(correo: String, clave: String): Result<Entrada>
    /**
     * Confirma la cuenta nueva con el código. Todavía no deja la sesión lista: la base borra la contraseña escrita antes
     * de confirmar y hay que guardarla con [cambiarClave].
     */
    suspend fun confirmarRegistro(correo: String, codigo: String): Result<Unit> = sinCorreo()
    suspend fun reenviarRegistro(correo: String): Result<Unit> = sinCorreo()
    /** Manda el código para cambiar la contraseña. */
    suspend fun recuperarClave(correo: String): Result<Unit> = sinCorreo()
    suspend fun confirmarRecuperacion(correo: String, codigo: String): Result<Unit> = sinCorreo()
    /**
     * Guarda la contraseña de la cuenta abierta con un código, cierra sus otras sesiones, verifica al estudiante si el
     * correo es institucional y deja la sesión lista.
     */
    suspend fun cambiarClave(clave: String): Result<Sesion> = sinCorreo()
    fun cerrarSesion()
    /** Abre Google en el navegador (solo con Supabase). Regresa por `reco://auth` y sigue en [completarGoogle]. */
    suspend fun iniciarGoogle(): Result<Unit> = sinCorreo()
    /** Con la sesión que dejó Google: crea el perfil si es nuevo y devuelve la sesión. */
    suspend fun completarGoogle(): Result<Sesion> = sinCorreo()

    private fun <T> sinCorreo(): Result<T> = Result.failure(UnsupportedOperationException())
}

/** Versión en memoria/local para la demo: sin correos ni códigos. */
class AuthRepositorySimulado(private val local: SesionLocal) : AuthRepository {

    override fun sesionActual(): Sesion? = local.leer()

    override suspend fun registrarConCorreo(correo: String, clave: String): Result<Entrada> = entrar(correo)

    override suspend fun iniciarConCorreo(correo: String, clave: String): Result<Entrada> = entrar(correo)

    override fun cerrarSesion() = local.borrar()

    /** Si el correo ya tenía perfil guardado lo conserva; si no, crea uno nuevo. */
    private suspend fun entrar(correo: String): Result<Entrada> {
        delay(600) // simula la red
        val limpio = correo.trim().lowercase()
        val previa = local.leer()?.takeIf { it.correo == limpio }
        val sesion = previa ?: Sesion(correo = limpio, nombre = ValidadorAcceso.nombreDesdeCorreo(limpio))
        local.guardar(sesion)
        return Result.success(Entrada.Dentro(sesion))
    }
}

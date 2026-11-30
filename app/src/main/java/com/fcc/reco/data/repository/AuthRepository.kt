package com.fcc.reco.data.repository

import com.fcc.reco.data.local.SesionLocal
import com.fcc.reco.data.model.Sesion
import com.fcc.reco.domain.ValidadorAcceso
import kotlinx.coroutines.delay

interface AuthRepository {
    fun sesionActual(): Sesion?
    suspend fun registrarConCorreo(correo: String, clave: String): Result<Sesion>
    suspend fun iniciarConCorreo(correo: String, clave: String): Result<Sesion>
    /** Manda el correo para cambiar la contraseña (solo con Supabase y SMTP propio). */
    suspend fun recuperarClave(correo: String): Result<Unit>
    fun cerrarSesion()
    /** Abre Google en el navegador (solo con Supabase). Regresa por `reco://auth` y sigue en [completarGoogle]. */
    suspend fun iniciarGoogle(): Result<Unit> = Result.failure(UnsupportedOperationException())
    /** Con la sesión que dejó Google: crea el perfil si es nuevo y devuelve la sesión. */
    suspend fun completarGoogle(): Result<Sesion> = Result.failure(UnsupportedOperationException())
}

/** Versión en memoria/local. La versión real usará supabase.auth. */
class AuthRepositorySimulado(private val local: SesionLocal) : AuthRepository {

    override fun sesionActual(): Sesion? = local.leer()

    override suspend fun registrarConCorreo(correo: String, clave: String): Result<Sesion> =
        entrar(correo)

    override suspend fun iniciarConCorreo(correo: String, clave: String): Result<Sesion> =
        entrar(correo)

    override suspend fun recuperarClave(correo: String): Result<Unit> = Result.failure(UnsupportedOperationException())

    override fun cerrarSesion() = local.borrar()

    /** Si el correo ya tenía perfil guardado lo conserva; si no, crea uno nuevo. */
    private suspend fun entrar(correo: String): Result<Sesion> {
        delay(600) // simula la red
        val limpio = correo.trim().lowercase()
        val previa = local.leer()?.takeIf { it.correo == limpio }
        val sesion = previa ?: Sesion(correo = limpio, nombre = ValidadorAcceso.nombreDesdeCorreo(limpio))
        local.guardar(sesion)
        return Result.success(sesion)
    }
}

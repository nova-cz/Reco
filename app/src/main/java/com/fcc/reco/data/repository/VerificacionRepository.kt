package com.fcc.reco.data.repository

import android.net.Uri
import com.fcc.reco.data.DatosSimulados
import com.fcc.reco.data.local.SesionLocal
import com.fcc.reco.data.model.Sesion
import com.fcc.reco.domain.ValidadorAcceso

interface VerificacionRepository {
    fun dominioValido(correo: String): Boolean
    /** Procesa `reco://verificado?correo=...` al volver del login institucional. */
    suspend fun procesarDeepLink(uri: Uri): Result<Sesion>

    /** Manda el código de 6 dígitos al correo institucional de la cuenta. Falso si hace poco ya se mandó uno. */
    suspend fun enviarCodigo(correo: String): Result<Boolean>
    /** Confirma el código y el servidor marca a la persona como estudiante verificada. */
    suspend fun confirmarCodigo(correo: String, codigo: String): Result<Sesion>
}

/** Datos simulados: el portal institucional es simulado, pero el regreso por deep link es real. */
class VerificacionRepositorySimulado(private val local: SesionLocal) : VerificacionRepository {

    override fun dominioValido(correo: String): Boolean = ValidadorAcceso.correoInstitucionalValido(correo)

    // El código por correo solo existe con Supabase.
    override suspend fun enviarCodigo(correo: String): Result<Boolean> = Result.failure(UnsupportedOperationException())
    override suspend fun confirmarCodigo(correo: String, codigo: String): Result<Sesion> =
        Result.failure(UnsupportedOperationException())

    override suspend fun procesarDeepLink(uri: Uri): Result<Sesion> {
        if (uri.scheme != "reco" || uri.host != "verificado") {
            return Result.failure(IllegalArgumentException("enlace"))
        }
        val correo = uri.getQueryParameter("correo").orEmpty()
        if (!dominioValido(correo)) return Result.failure(IllegalArgumentException("dominio"))

        val universidad = DatosSimulados.universidades
            .first { it.dominio == ValidadorAcceso.dominioDe(correo) }
        val actual = local.leer() ?: Sesion(correo = correo, nombre = ValidadorAcceso.nombreDesdeCorreo(correo))
        val verificada = actual.copy(verificado = true, universidad = universidad.nombre)
        local.guardar(verificada)
        return Result.success(verificada)
    }
}

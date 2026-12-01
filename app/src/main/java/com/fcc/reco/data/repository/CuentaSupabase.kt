package com.fcc.reco.data.repository

import android.net.Uri
import com.fcc.reco.data.DatosSimulados
import com.fcc.reco.data.local.SesionLocal
import com.fcc.reco.data.model.PerfilVendedor
import com.fcc.reco.data.model.Sesion
import com.fcc.reco.data.remote.Nube
import com.fcc.reco.data.remote.NubeDatos
import com.fcc.reco.data.remote.PerfilDto
import com.fcc.reco.data.remote.epochDe
import com.fcc.reco.domain.ErrorCuenta
import com.fcc.reco.domain.FalloCuenta
import com.fcc.reco.domain.HorariosEntrega
import com.fcc.reco.domain.ValidadorAcceso
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.SignOutScope
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.OTP
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import java.io.File
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Mantiene la [Sesion] local (que leen las pantallas) al día con el perfil de Supabase.
 * Si la cuenta es nueva, crea su fila en `perfiles`.
 */
class SesionNube(private val local: SesionLocal, private val datos: NubeDatos) {

    suspend fun refrescar(): Sesion? {
        val usuario = Nube.cliente.auth.currentUserOrNull() ?: return null
        val correo = usuario.email.orEmpty().lowercase()
        var perfil = leerPerfil(usuario.id)
        if (perfil == null) {
            Nube.cliente.from("perfiles").insert(buildJsonObject {
                put("id", usuario.id)
                // Con Google viene el nombre en los metadatos; la foto la copia un trigger de la base.
                val metadatos = usuario.userMetadata
                val nombre = listOf("full_name", "name").firstNotNullOfOrNull { (metadatos?.get(it) as? JsonPrimitive)?.contentOrNull }
                put("nombre", ValidadorAcceso.nombreDeCuenta(nombre, correo))
            })
            perfil = leerPerfil(usuario.id)
        }
        val sesion = perfil?.let { aSesion(it, correo) } ?: return null
        local.guardar(sesion)
        return sesion
    }

    private suspend fun leerPerfil(uid: String): PerfilDto? =
        Nube.cliente.from("perfiles").select(
            Columns.raw(
                "id,nombre,carrera,verificado,es_vendedor,telefono,disponibilidad,clabe_simulada,apodo,acerca_de,creado," +
                    "puntos_entrega_ids,horarios_entrega,avatar_url,universidades(nombre),puntos_entrega(nombre)"
            )
        ) { filter { eq("id", uid) } }.decodeSingleOrNull<PerfilDto>()

    private fun aSesion(p: PerfilDto, correo: String): Sesion {
        fun lista(clave: String) = (p.disponibilidad?.get(clave) as? JsonArray)?.map { it.jsonPrimitive.content }.orEmpty()
        return Sesion(
            correo = correo, nombre = p.nombre, verificado = p.verificado,
            universidad = p.universidades?.nombre, carrera = p.carrera,
            vendedor = if (p.esVendedor) PerfilVendedor(
                telefono = p.telefono.orEmpty(), puntoEntrega = p.puntoEntrega?.nombre.orEmpty(),
                dias = lista("dias"), franjas = lista("franjas"), clabe = p.clabe.orEmpty(),
                apodo = p.apodo.orEmpty(), acerca = p.acercaDe.orEmpty(),
                puntos = p.puntosEntregaIds.mapNotNull { datos.punto(it)?.nombre }, horarios = p.horariosEntrega
            ) else null,
            creado = epochDe(p.creado),
            telefono = p.telefono.orEmpty(),
            foto = p.avatarUrl
        )
    }
}

class AuthRepositorySupabase(private val local: SesionLocal, private val sesionNube: SesionNube) : AuthRepository {

    override fun sesionActual(): Sesion? = local.leer()

    override suspend fun registrarConCorreo(correo: String, clave: String): Result<Entrada> = intentar {
        val limpio = correo.trim().lowercase()
        // Que no quede la sesión de otra cuenta (por ejemplo, una recuperación a medias) y se tome por la nueva.
        Nube.cierre?.join()
        Nube.cliente.auth.clearSession()
        val pendiente = try {
            Nube.cliente.auth.signUpWith(Email) { email = limpio; password = clave }
        } catch (e: AuthRestException) {
            // Se registró hace un momento: el código que ya llegó sigue sirviendo.
            if (fallo(e) == FalloCuenta.ESPERA) return@intentar Entrada.FaltaCodigo(limpio, enviado = false)
            throw e
        }
        when {
            // Sin confirmación de correo activada, el registro ya deja la sesión abierta.
            Nube.cliente.auth.currentSessionOrNull()?.user?.email.equals(limpio, ignoreCase = true) -> dentro()
            // Supabase no dice que el correo ya existe: responde un usuario sin identidades y no manda nada.
            pendiente?.identities?.isEmpty() == true -> throw ErrorCuenta(FalloCuenta.YA_EXISTE)
            else -> Entrada.FaltaCodigo(limpio, enviado = true)
        }
    }

    override suspend fun iniciarConCorreo(correo: String, clave: String): Result<Entrada> = intentar {
        val limpio = correo.trim().lowercase()
        Nube.cierre?.join()
        try {
            Nube.cliente.auth.signInWith(Email) { email = limpio; password = clave }
            dentro()
        } catch (e: AuthRestException) {
            if (fallo(e) != FalloCuenta.SIN_CONFIRMAR) throw e
            Entrada.FaltaCodigo(limpio, enviado = reenviarRegistro(limpio).isSuccess)
        }
    }

    override suspend fun confirmarRegistro(correo: String, codigo: String): Result<Unit> = intentar {
        Nube.cliente.auth.verifyEmailOtp(type = OtpType.Email.EMAIL, email = correo, token = codigo)
        Unit
    }

    override suspend fun reenviarRegistro(correo: String): Result<Unit> = intentar {
        Nube.cliente.auth.resendEmail(OtpType.Email.SIGNUP, correo)
    }

    override suspend fun recuperarClave(correo: String): Result<Unit> = intentar {
        Nube.cliente.auth.resetPasswordForEmail(correo.trim().lowercase())
    }

    override suspend fun confirmarRecuperacion(correo: String, codigo: String): Result<Unit> = intentar {
        Nube.cliente.auth.verifyEmailOtp(type = OtpType.Email.RECOVERY, email = correo.trim().lowercase(), token = codigo)
        Unit
    }

    override suspend fun cambiarClave(clave: String): Result<Sesion> = intentar {
        try {
            Nube.cliente.auth.updateUser { password = clave }
        } catch (e: AuthRestException) {
            // Ya era su contraseña: no hay nada que cambiar.
            if (fallo(e) != FalloCuenta.MISMA_CLAVE) throw e
        }
        // Quien la tuviera abierta en otro lado (o la hubiera registrado antes que su dueño) queda fuera.
        runCatching { Nube.cliente.auth.signOut(SignOutScope.OTHERS) }
        val sesion = sesionNube.refrescar() ?: error("Sin perfil")
        // El código que abrió esta sesión prueba que el correo es suyo: si es institucional, queda verificada.
        if (!sesion.verificado && ValidadorAcceso.correoInstitucionalValido(sesion.correo)) {
            runCatching { Nube.cliente.postgrest.rpc("verificar_estudiante") }
            sesionNube.refrescar() ?: sesion
        } else sesion
    }

    private suspend fun dentro() = Entrada.Dentro(sesionNube.refrescar() ?: error("Sin perfil"))

    private fun fallo(e: AuthRestException) = FalloCuenta.de(e.errorCode?.value ?: e.error, e.message)

    override suspend fun iniciarGoogle(): Result<Unit> = runCatching {
        // Que Google pregunte con qué cuenta entrar, para no usar la equivocada sin darse cuenta.
        Nube.cliente.auth.signInWith(Google) { queryParams["prompt"] = "select_account" }
    }

    override suspend fun completarGoogle(): Result<Sesion> = runCatching { sesionNube.refrescar() ?: error("Sin perfil") }

    override fun cerrarSesion() {
        local.borrar()
        Nube.cierre = Nube.alcance.launch {
            Nube.cliente.auth.awaitInitialization()
            runCatching { Nube.cliente.auth.signOut() }
            // Sin internet el servidor no se entera, pero en el teléfono no se queda abierta.
            runCatching { Nube.cliente.auth.clearSession() }
        }
    }
}

/**
 * Verificación real: un código de 6 dígitos al correo institucional de la cuenta.
 * Quien decide es el servidor (`verificar_estudiante()` exige una sesión abierta con código y un correo permitido).
 * El portal simulado no existe con Supabase (solo con datos simulados).
 */
class VerificacionRepositorySupabase(private val sesionNube: SesionNube) : VerificacionRepository {

    override fun dominioValido(correo: String): Boolean =
        ValidadorAcceso.esInstitucional(correo, DatosSimulados.universidades.map { it.dominio })

    override suspend fun procesarDeepLink(uri: Uri): Result<Sesion> = Result.failure(IllegalArgumentException("enlace"))

    override suspend fun enviarCodigo(correo: String): Result<Boolean> = intentar {
        try {
            // createUser = false: solo para la cuenta que ya está abierta, nunca crea ni cambia de cuenta.
            Nube.cliente.auth.signInWith(OTP) { email = correo.trim().lowercase(); createUser = false }
            true
        } catch (e: AuthRestException) {
            if (FalloCuenta.de(e.errorCode?.value ?: e.error, e.message) != FalloCuenta.ESPERA) throw e
            false
        }
    }

    override suspend fun confirmarCodigo(correo: String, codigo: String): Result<Sesion> = intentar {
        Nube.cliente.auth.verifyEmailOtp(type = OtpType.Email.EMAIL, email = correo.trim().lowercase(), token = codigo)
        sesionNube.refrescar() ?: error("Sin perfil")
        Nube.cliente.postgrest.rpc("verificar_estudiante")
        sesionNube.refrescar() ?: error("Sin perfil")
    }
}

/** Corre [accion] y traduce cualquier fallo a [ErrorCuenta]. */
private suspend fun <T> intentar(accion: suspend () -> T): Result<T> = try {
    Result.success(accion())
} catch (e: CancellationException) {
    throw e
} catch (e: ErrorCuenta) {
    Result.failure(e)
} catch (e: AuthRestException) {
    Result.failure(ErrorCuenta(FalloCuenta.de(e.errorCode?.value ?: e.error)))
} catch (e: Exception) {
    Result.failure(ErrorCuenta(FalloCuenta.RED))
}

class PerfilRepositorySupabase(
    private val local: SesionLocal,
    private val sesionNube: SesionNube,
    private val datos: NubeDatos,
    private val alCambiar: suspend () -> Unit = {}
) : PerfilRepository {

    override fun obtenerPerfil(): Sesion? = local.leer()

    private fun miId(): String = Nube.cliente.auth.currentUserOrNull()?.id ?: error("Sin sesión")

    override suspend fun guardarCarrera(carrera: String) {
        val uid = miId()
        Nube.cliente.from("perfiles").update({ set("carrera", carrera) }) { filter { eq("id", uid) } }
        sesionNube.refrescar()
    }

    override suspend fun activarVendedor(datos: PerfilVendedor) {
        val uid = miId()
        val punto = this.datos.puntoPorNombre(datos.puntosElegidos.first()) ?: error("Punto desconocido")
        Nube.cliente.postgrest.rpc("activar_vendedor", buildJsonObject {
            put("p_telefono", datos.telefono)
            put("p_punto", punto.id)
            put("p_disponibilidad", disponibilidad(datos.dias, datos.franjas))
            put("p_clabe", datos.clabe)
        })
        // Datos públicos del vendedor.
        Nube.cliente.from("perfiles").update({
            set("apodo", datos.apodo.ifBlank { null })
            set("acerca_de", datos.acerca.ifBlank { null })
        }) { filter { eq("id", uid) } }
        guardarEntrega(uid, datos.puntosElegidos, datos.horariosElegidos)
        despuesDeCambiar()
    }

    override suspend fun actualizarDatos(nombre: String, carrera: String, telefono: String) {
        val uid = miId()
        Nube.cliente.from("perfiles").update({
            set("nombre", nombre)
            set("carrera", carrera)
            set("telefono", telefono.ifBlank { null })
        }) { filter { eq("id", uid) } }
        despuesDeCambiar()
    }

    override suspend fun actualizarEntrega(puntos: List<String>, horarios: List<String>) {
        guardarEntrega(miId(), puntos, horarios)
        despuesDeCambiar()
    }

    override suspend fun actualizarClabe(clabe: String) {
        val uid = miId()
        Nube.cliente.from("perfiles").update({ set("clabe_simulada", clabe) }) { filter { eq("id", uid) } }
        despuesDeCambiar()
    }

    override suspend fun actualizarFoto(archivo: String?) {
        val uid = miId()
        val bucket = Nube.cliente.storage.from("fotos")
        val anterior = local.leer()?.foto
        val url = archivo?.let {
            val ruta = "$uid/perfil/${UUID.randomUUID()}.jpg"
            bucket.upload(ruta, File(it).readBytes()) { contentType = ContentType.Image.JPEG }
            bucket.publicUrl(ruta)
        }
        Nube.cliente.from("perfiles").update({ set("avatar_url", url) }) { filter { eq("id", uid) } }
        // La foto anterior ya no se usa (las de Google no están en Storage).
        val marca = "/storage/v1/object/public/fotos/$uid/perfil/"
        anterior?.takeIf { marca in it }?.let { vieja ->
            runCatching { bucket.delete("$uid/perfil/${vieja.substringAfter(marca)}") }
        }
        despuesDeCambiar()
    }

    /** Puntos, horarios y las respuestas de las preguntas rápidas del Detalle. */
    private suspend fun guardarEntrega(uid: String, puntos: List<String>, horarios: List<String>) {
        val ids = puntos.mapNotNull { datos.puntoPorNombre(it)?.id }
        check(ids.isNotEmpty()) { "Punto desconocido" }
        Nube.cliente.from("perfiles").update({
            set("punto_preferido_id", ids.first())
            set("puntos_entrega_ids", ids)
            set("horarios_entrega", horarios)
            set("donde_entregas", HorariosEntrega.textoPuntos(puntos))
            set("horario", HorariosEntrega.texto(horarios))
        }) { filter { eq("id", uid) } }
    }

    private fun disponibilidad(dias: List<String>, franjas: List<String>) = JsonObject(mapOf(
        "dias" to JsonArray(dias.map { JsonPrimitive(it) }),
        "franjas" to JsonArray(franjas.map { JsonPrimitive(it) })
    ))

    private suspend fun despuesDeCambiar() {
        sesionNube.refrescar()
        alCambiar()
        sesionNube.refrescar()
    }
}

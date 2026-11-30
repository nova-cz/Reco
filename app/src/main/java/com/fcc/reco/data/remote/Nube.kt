package com.fcc.reco.data.remote

import android.content.Context
import androidx.core.content.edit
import com.fcc.reco.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Cliente único de Supabase (Singleton) y el switch entre datos simulados y Supabase.
 * Las llaves salen de local.properties (BuildConfig); si faltan, la app usa solo datos simulados.
 */
object Nube {
    val configurada: Boolean get() = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    /** Verdadero cuando Azure está activo en Supabase (VERIFICACION_REAL=true en local.properties). */
    val verificacionRealActiva: Boolean get() = BuildConfig.VERIFICACION_REAL

    /** Verdadero cuando Google está activo en Supabase (GOOGLE_ACTIVO=true en local.properties). */
    val googleActivo: Boolean get() = BuildConfig.GOOGLE_ACTIVO

    /** Verdadero cuando Supabase manda correos con SMTP propio (SMTP_ACTIVO=true en local.properties). */
    val smtpActivo: Boolean get() = BuildConfig.SMTP_ACTIVO

    val cliente: SupabaseClient by lazy {
        createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY) {
            install(Auth) {
                // Regreso del login con Microsoft: reco://auth (también está en el manifiesto y en Supabase).
                scheme = "reco"
                host = "auth"
                // PKCE: el enlace de regreso solo trae un código que no sirve sin el verificador guardado en el teléfono
                // (otra app podría registrar el esquema reco:// y quedarse con el enlace).
                flowType = FlowType.PKCE
            }
            install(Postgrest)
            install(Storage)
            install(Realtime)   // mensajes de los pedidos
        }
    }

    /** Para escrituras "en segundo plano" (favoritos, confirmaciones) que no bloquean la pantalla. */
    val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val escrituras = Escrituras(alcance)

    // ---- Qué login está en el navegador (los dos regresan por reco://auth) ----
    private const val ESPERA_GOOGLE = "esperando_google"

    fun esperarGoogle(contexto: Context, esperando: Boolean) =
        contexto.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(ESPERA_GOOGLE, esperando) }

    /** Verdadero (una sola vez) si el regreso del navegador es de "Continuar con Google". */
    fun consumirEsperaGoogle(contexto: Context): Boolean {
        val prefs = contexto.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getBoolean(ESPERA_GOOGLE, false).also { prefs.edit { remove(ESPERA_GOOGLE) } }
    }

    // ---- Switch de datos (solo se cambia desde el botón de debug de la Bienvenida) ----
    private const val PREFS = "reco_config"
    private const val USAR_NUBE = "usar_supabase"

    /** Por defecto usa datos SIMULADOS (la demo); Supabase se activa con el switch de debug de la Bienvenida. */
    fun usarNube(contexto: Context): Boolean =
        configurada && contexto.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(USAR_NUBE, false)

    fun fijarUsarNube(contexto: Context, usar: Boolean) =
        contexto.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(USAR_NUBE, usar) }
}

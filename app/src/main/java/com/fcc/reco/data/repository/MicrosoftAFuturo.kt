package com.fcc.reco.data.repository

import com.fcc.reco.data.remote.Nube
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Azure

/**
 * A FUTURO: verificar con Microsoft (la BUAP usa Microsoft 365). Hoy NO se usa: no hay botón ni flujo que lo llame y el
 * proveedor Azure no está activado. La verificación vigente es el código al correo (VerificacionRepositorySupabase).
 *
 * Para retomarlo:
 * 1. Activa Azure en Supabase y carga `azure_tenant_id` en `dominios_permitidos` (el servidor ya acepta la identidad
 *    `azure` en `verificar_estudiante()`).
 * 2. Pon un botón en Verificar estudiante que llame a [iniciar]; regresa por `reco://auth`.
 * 3. En `AccesoActivity`, al volver con sesión, llama a la función `verificar_estudiante` y refresca el perfil.
 */
object MicrosoftAFuturo {
    /** Abre el login de Microsoft: liga la identidad a la cuenta si ya hay sesión. */
    suspend fun iniciar(): Result<Unit> = runCatching {
        val auth = Nube.cliente.auth
        if (auth.currentSessionOrNull() != null) auth.linkIdentity(Azure) { scopes.add("email") }
        else auth.signInWith(Azure) { scopes.add("email") }
    }
}

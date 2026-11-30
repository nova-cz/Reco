package com.fcc.reco.domain

/** Por qué falló una operación de la cuenta, a partir del `error_code` de Supabase Auth. */
enum class FalloCuenta {
    DATOS, SIN_CONFIRMAR, YA_EXISTE, CODIGO, ESPERA, MISMA_CLAVE, CLAVE_DEBIL, RED;

    companion object {
        fun de(codigo: String?): FalloCuenta = when (codigo) {
            "invalid_credentials" -> DATOS
            "email_not_confirmed" -> SIN_CONFIRMAR
            "user_already_exists", "email_exists" -> YA_EXISTE
            "otp_expired" -> CODIGO
            "over_email_send_rate_limit", "over_request_rate_limit" -> ESPERA
            "same_password" -> MISMA_CLAVE
            "weak_password" -> CLAVE_DEBIL
            else -> RED
        }
    }
}

/** La operación de cuenta no salió por [fallo]. */
class ErrorCuenta(val fallo: FalloCuenta) : Exception(fallo.name)

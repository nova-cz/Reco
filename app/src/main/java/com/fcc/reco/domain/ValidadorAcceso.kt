package com.fcc.reco.domain

/** Reglas de validación del acceso. Lógica pura, sin Android, para poder probarla. */
object ValidadorAcceso {
    private val regexCorreo = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    const val LARGO_MINIMO_CLAVE = 6

    fun correoValido(correo: String): Boolean = regexCorreo.matches(correo.trim())

    /** Formato del correo institucional de la BUAP: nombre.apellido@alumno.buap.mx (o la matrícula), en minúsculas. */
    private val regexInstitucional = Regex("^[a-z0-9]+(\\.[a-z0-9]+)*@alumno\\.buap\\.mx$")

    /** Se compara en minúsculas y sin espacios alrededor (en el teléfono es fácil que la primera letra salga en mayúscula). */
    fun correoInstitucionalValido(correo: String): Boolean = regexInstitucional.matches(correo.trim().lowercase())

    fun claveValida(clave: String): Boolean = clave.length >= LARGO_MINIMO_CLAVE

    /** "Continuar con Google" necesita el proveedor activado en Supabase y una cuenta real. */
    fun ofreceGoogle(googleActivo: Boolean, usaNube: Boolean): Boolean = googleActivo && usaNube

    /**
     * Nombre de una cuenta nueva: el de Google reducido a nombre y primer apellido (con cuatro palabras o más se toma
     * como dos nombres y dos apellidos) o, si no hay, el que sale del correo.
     */
    fun nombreDeCuenta(nombreCompleto: String?, correo: String): String {
        val partes = nombreCompleto.orEmpty().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            partes.isEmpty() -> nombreDesdeCorreo(correo)
            partes.size >= 4 -> "${partes[0]} ${partes[2]}"
            else -> partes.take(2).joinToString(" ")
        }
    }

    /** "¿Olvidaste tu contraseña?" necesita SMTP propio y una cuenta real; al crear cuenta no aplica. */
    fun ofreceRecuperarClave(smtpActivo: Boolean, usaNube: Boolean, esRegistro: Boolean): Boolean =
        smtpActivo && usaNube && !esRegistro

    fun dominioDe(correo: String): String = correo.trim().substringAfterLast('@').lowercase()

    /** El correo es válido y su dominio está en la lista de universidades permitidas. */
    fun esInstitucional(correo: String, dominios: List<String>): Boolean =
        correoValido(correo) && dominioDe(correo) in dominios.map { it.lowercase() }

    private const val DOMINIO_BUAP = "alumno.buap.mx"
    /** El correo BUAP es nombre.apellido más las 2 primeras letras del segundo apellido: "cruzre" es Cruz. */
    private const val LETRAS_SEGUNDO_APELLIDO = 2
    private const val APELLIDO_MINIMO = 3

    /** Solo nombre y primer apellido: "miguel.cruzre@alumno.buap.mx" -> "Miguel Cruz". */
    fun nombreDesdeCorreo(correo: String): String {
        val limpio = correo.trim().lowercase()
        val partes = partesDelNombre(limpio).take(2).toMutableList()
        if (dominioDe(limpio) == DOMINIO_BUAP && partes.size == 2) {
            // Con menos de 5 letras ("cruz") se entiende que el apellido no trae las 2 extra y se deja igual.
            val apellido = partes[1].trimEnd { it.isDigit() }
            if (apellido.length >= APELLIDO_MINIMO + LETRAS_SEGUNDO_APELLIDO) partes[1] = apellido.dropLast(LETRAS_SEGUNDO_APELLIDO)
        }
        return capitalizar(partes)
    }

    /**
     * Las cuentas creadas antes guardaron el correo completo como nombre ("Miguel Cruzre"): se corrige al leerlas.
     * Un nombre que no salió del correo se respeta.
     */
    fun nombreCorregido(guardado: String, correo: String): String =
        if (guardado.equals(capitalizar(partesDelNombre(correo.trim().lowercase())), ignoreCase = true)) nombreDesdeCorreo(correo)
        else guardado

    private fun partesDelNombre(correo: String): List<String> =
        correo.substringBefore('@').split('.', '_', '-').filter { it.isNotEmpty() }

    private fun capitalizar(partes: List<String>): String =
        partes.joinToString(" ") { parte -> parte.replaceFirstChar { it.uppercase() } }.ifEmpty { "Estudiante" }
}

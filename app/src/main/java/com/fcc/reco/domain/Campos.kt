package com.fcc.reco.domain

/** Por qué no sirve lo escrito en un campo. La pantalla lo convierte en un texto bajo el campo. */
enum class ErrorCampo {
    VACIO, ESPACIOS, CORTO, LARGO, CARACTERES, DOS_PALABRAS, FORMATO, DIGITOS, FUERA_DE_RANGO, NO_COINCIDE, NO_INSTITUCIONAL
}

/**
 * Las reglas de todos los campos que se escriben en la app. Cada función devuelve null si el valor sirve.
 * La base de datos aplica las mismas (migración `validacion_campos`); el IMEI vive en [ValidadorPublicacion].
 *
 * Los datos cortos (correo, nombre, apodo, teléfono...) no admiten espacios al inicio ni al final. En los textos libres
 * (descripción, comentarios, motivo, mensajes) se cuentan y se guardan recortados.
 */
object Campos {
    const val CORREO_MAXIMO = 254
    private const val CORREO_LOCAL_MAXIMO = 64
    const val CLAVE_MINIMA = 6
    const val CLAVE_MAXIMA = 72
    const val LARGO_CODIGO = 6
    const val NOMBRE_MINIMO = 3
    const val NOMBRE_MAXIMO = 60
    const val APODO_MINIMO = 2
    const val APODO_MAXIMO = 24
    const val ACERCA_MAXIMO = 160
    const val LARGO_TELEFONO = 10
    const val LARGO_CLABE = 18
    const val DESCRIPCION_MINIMA = 20
    const val DESCRIPCION_MAXIMA = 500
    const val COMENTARIO_MINIMO = 5
    const val COMENTARIO_MAXIMO = 200
    const val REPORTE_MINIMO = 10
    const val REPORTE_MAXIMO = 500
    const val MOTIVO_MINIMO = 5
    const val MOTIVO_MAXIMO = 200
    const val MENSAJE_MAXIMO = 300
    const val BUSQUEDA_MAXIMA = 60
    const val LARGO_CVC = 3
    const val LARGO_VENCE = 5
    const val LARGO_TARJETA = 19

    /** Letras del español y de otros alfabetos latinos (sin × ni ÷, que caen en medio del bloque). */
    private const val LETRA = "A-Za-zÀ-ÖØ-öø-ÿ"
    private val regexCorreo = Regex(
        "^[A-Za-z0-9_%+-]+(\\.[A-Za-z0-9_%+-]+)*@([A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?\\.)+[A-Za-z]{2,}$"
    )
    private val regexVence = Regex("^(0[1-9]|1[0-2])/[0-9]{2}$")
    private val regexNombre = Regex("^[$LETRA ]*$")
    private val regexApodo = Regex("^[${LETRA}0-9 _.-]*$")
    /** Letras, números, espacios, saltos de línea y la puntuación común: sin comillas, signos raros ni emojis. */
    private val regexMotivo = Regex("^[${LETRA}0-9 \\n.,;:()¿?¡!%#$+/-]*$")

    fun correo(texto: String): ErrorCampo? = when {
        texto.isEmpty() -> ErrorCampo.VACIO
        texto != texto.trim() -> ErrorCampo.ESPACIOS
        texto.length > CORREO_MAXIMO -> ErrorCampo.LARGO
        !regexCorreo.matches(texto) || texto.substringBefore('@').length > CORREO_LOCAL_MAXIMO -> ErrorCampo.FORMATO
        else -> null
    }

    /** El portal simulado solo acepta el correo de la universidad. */
    fun correoInstitucional(texto: String): ErrorCampo? =
        correo(texto) ?: if (ValidadorAcceso.correoInstitucionalValido(texto)) null else ErrorCampo.NO_INSTITUCIONAL

    /** El pago es simulado: solo la tarjeta de prueba. */
    fun tarjeta(texto: String): ErrorCampo? = when {
        texto.isEmpty() -> ErrorCampo.VACIO
        !ValidadorPago.numeroValido(texto) -> ErrorCampo.FORMATO
        else -> null
    }

    /** "MM/AA" que no esté vencida respecto a [anio] y [mes]. */
    fun vencimiento(texto: String, anio: Int, mes: Int): ErrorCampo? = when {
        texto.isEmpty() -> ErrorCampo.VACIO
        !regexVence.matches(texto) -> ErrorCampo.FORMATO
        !ValidadorPago.vencimientoValido(texto, anio, mes) -> ErrorCampo.FUERA_DE_RANGO
        else -> null
    }

    fun cvc(texto: String): ErrorCampo? = digitos(texto, LARGO_CVC)

    fun clave(texto: String): ErrorCampo? = when {
        texto.isEmpty() -> ErrorCampo.VACIO
        texto != texto.trim() -> ErrorCampo.ESPACIOS
        texto.length < CLAVE_MINIMA -> ErrorCampo.CORTO
        texto.length > CLAVE_MAXIMA -> ErrorCampo.LARGO
        else -> null
    }

    fun confirmacion(clave: String, repetida: String): ErrorCampo? = when {
        repetida.isEmpty() -> ErrorCampo.VACIO
        repetida != clave -> ErrorCampo.NO_COINCIDE
        else -> null
    }

    /** El código de 6 dígitos que llega al correo. */
    fun codigo(texto: String): ErrorCampo? = digitos(texto, LARGO_CODIGO)

    /** Nombre de una persona: solo letras y un espacio entre palabras, con al menos nombre y apellido. */
    fun nombre(texto: String): ErrorCampo? = when {
        texto.isEmpty() -> ErrorCampo.VACIO
        !regexNombre.matches(texto) -> ErrorCampo.CARACTERES
        texto.split(' ').count { it.isNotEmpty() } < 2 -> ErrorCampo.DOS_PALABRAS
        conEspaciosDeMas(texto) -> ErrorCampo.ESPACIOS
        texto.length < NOMBRE_MINIMO -> ErrorCampo.CORTO
        texto.length > NOMBRE_MAXIMO -> ErrorCampo.LARGO
        else -> null
    }

    /** El apodo de vendedor es opcional. */
    fun apodo(texto: String): ErrorCampo? = when {
        texto.isEmpty() -> null
        !regexApodo.matches(texto) -> ErrorCampo.CARACTERES
        conEspaciosDeMas(texto) -> ErrorCampo.ESPACIOS
        texto.length < APODO_MINIMO -> ErrorCampo.CORTO
        texto.length > APODO_MAXIMO -> ErrorCampo.LARGO
        else -> null
    }

    /** "Acerca de ti" es opcional. */
    fun acerca(texto: String): ErrorCampo? = textoLibre(texto, 0, ACERCA_MAXIMO, obligatorio = false)

    fun telefono(texto: String, obligatorio: Boolean = true): ErrorCampo? =
        if (texto.isEmpty() && !obligatorio) null else digitos(texto, LARGO_TELEFONO)

    fun clabe(texto: String): ErrorCampo? = digitos(texto, LARGO_CLABE)

    fun precio(texto: String, rango: IntRange): ErrorCampo? = enteroEnRango(texto, rango)

    fun bateria(texto: String): ErrorCampo? = enteroEnRango(texto, 1..100)

    fun descripcion(texto: String): ErrorCampo? = textoLibre(texto, DESCRIPCION_MINIMA, DESCRIPCION_MAXIMA, obligatorio = true)

    /** Comentario al calificar: obligatorio con 3 estrellas o menos. */
    fun comentario(texto: String, obligatorio: Boolean): ErrorCampo? =
        textoLibre(texto, COMENTARIO_MINIMO, COMENTARIO_MAXIMO, obligatorio)

    /** Comentario de un reporte: obligatorio con el motivo "Otro". */
    fun reporte(texto: String, obligatorio: Boolean): ErrorCampo? =
        textoLibre(texto, REPORTE_MINIMO, REPORTE_MAXIMO, obligatorio, regexMotivo)

    /** Motivo con el que quien modera rechaza un anuncio. */
    fun motivo(texto: String): ErrorCampo? = textoLibre(texto, MOTIVO_MINIMO, MOTIVO_MAXIMO, obligatorio = true, regexMotivo)

    /** Mensajes de la entrega: cualquier texto (también emojis) de 1 a 300 caracteres. */
    fun mensaje(texto: String): ErrorCampo? {
        val limpio = texto.trim()
        return when {
            limpio.isEmpty() -> ErrorCampo.VACIO
            limpio.length > MENSAJE_MAXIMO -> ErrorCampo.LARGO
            else -> null
        }
    }

    private fun conEspaciosDeMas(texto: String) = texto != texto.trim() || "  " in texto

    private fun digitos(texto: String, largo: Int): ErrorCampo? = when {
        texto.isEmpty() -> ErrorCampo.VACIO
        texto.length != largo || !texto.all { it in '0'..'9' } -> ErrorCampo.DIGITOS
        else -> null
    }

    private fun enteroEnRango(texto: String, rango: IntRange): ErrorCampo? = when {
        texto.isEmpty() -> ErrorCampo.VACIO
        !texto.all { it in '0'..'9' } -> ErrorCampo.DIGITOS
        texto.toLongOrNull()?.let { it >= rango.first && it <= rango.last } != true -> ErrorCampo.FUERA_DE_RANGO
        else -> null
    }

    private fun textoLibre(texto: String, minimo: Int, maximo: Int, obligatorio: Boolean, permitidos: Regex? = null): ErrorCampo? {
        val limpio = texto.trim()
        return when {
            limpio.isEmpty() -> if (obligatorio) ErrorCampo.VACIO else null
            limpio.any { it.isISOControl() && it != '\n' } -> ErrorCampo.CARACTERES
            permitidos != null && !permitidos.matches(limpio) -> ErrorCampo.CARACTERES
            limpio.length < minimo -> ErrorCampo.CORTO
            limpio.length > maximo -> ErrorCampo.LARGO
            else -> null
        }
    }
}

package com.fcc.reco.domain

/** Reglas de los datos del vendedor y de "Mis datos". La CLABE es simulada: solo se revisa que tenga 18 dígitos. */
object ValidadorVendedor {
    private const val NOMBRE_MINIMO = 3
    const val NOMBRE_MAXIMO = 60

    fun telefonoValido(texto: String): Boolean = soloDigitos(texto).length == 10

    /** En "Mis datos" el teléfono puede quedar vacío, salvo que la cuenta venda. */
    fun telefonoDePerfilValido(texto: String, esVendedor: Boolean): Boolean =
        if (texto.isBlank()) !esVendedor else telefonoValido(texto)

    fun nombreValido(texto: String): Boolean {
        val nombre = texto.trim()
        return nombre.length in NOMBRE_MINIMO..NOMBRE_MAXIMO && nombre.any { it.isLetter() }
    }

    /** 18 dígitos; se permiten espacios entre ellos. */
    fun clabeValida(texto: String): Boolean = texto.filterNot { it.isWhitespace() }.let { it.length == 18 && it.all(Char::isDigit) }

    fun soloDigitos(texto: String): String = texto.filter { it.isDigit() }
}

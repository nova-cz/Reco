package com.fcc.reco.ui.comun

import android.content.Context
import android.text.InputFilter
import android.widget.EditText
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.fcc.reco.R
import com.fcc.reco.domain.Campos
import com.fcc.reco.domain.ErrorCampo

/** Qué dato se escribe en un campo: sirve para explicar su error y para no dejar escribir de más. */
enum class Dato(val minimo: Int, val maximo: Int) {
    CORREO(0, Campos.CORREO_MAXIMO),
    CLAVE(Campos.CLAVE_MINIMA, Campos.CLAVE_MAXIMA),
    CODIGO(Campos.LARGO_CODIGO, Campos.LARGO_CODIGO),
    NOMBRE(Campos.NOMBRE_MINIMO, Campos.NOMBRE_MAXIMO),
    APODO(Campos.APODO_MINIMO, Campos.APODO_MAXIMO),
    ACERCA(0, Campos.ACERCA_MAXIMO),
    TELEFONO(Campos.LARGO_TELEFONO, Campos.LARGO_TELEFONO),
    CLABE(Campos.LARGO_CLABE, Campos.LARGO_CLABE),
    PRECIO(1, 6),
    BATERIA(1, 3),
    DESCRIPCION(Campos.DESCRIPCION_MINIMA, Campos.DESCRIPCION_MAXIMA),
    COMENTARIO(Campos.COMENTARIO_MINIMO, Campos.COMENTARIO_MAXIMO),
    REPORTE(Campos.REPORTE_MINIMO, Campos.REPORTE_MAXIMO),
    MOTIVO(Campos.MOTIVO_MINIMO, Campos.MOTIVO_MAXIMO),
    MENSAJE(1, Campos.MENSAJE_MAXIMO),
    TARJETA(0, Campos.LARGO_TARJETA),
    VENCE(0, Campos.LARGO_VENCE),
    CVC(Campos.LARGO_CVC, Campos.LARGO_CVC)
}

/** El texto que va bajo el campo; null si no hay error. */
fun Context.textoDeError(dato: Dato, error: ErrorCampo?): String? = when (error) {
    null -> null
    ErrorCampo.VACIO -> getString(R.string.campo_obligatorio)
    ErrorCampo.ESPACIOS -> getString(R.string.campo_espacios)
    ErrorCampo.CORTO -> getString(R.string.campo_corto, dato.minimo)
    ErrorCampo.LARGO -> getString(R.string.campo_largo, dato.maximo)
    ErrorCampo.CARACTERES -> getString(
        when (dato) {
            Dato.NOMBRE -> R.string.campo_solo_letras
            Dato.APODO -> R.string.campo_apodo_caracteres
            Dato.MOTIVO, Dato.REPORTE -> R.string.campo_sin_signos
            else -> R.string.campo_caracteres
        }
    )
    ErrorCampo.DOS_PALABRAS -> getString(R.string.campo_dos_palabras)
    ErrorCampo.FORMATO -> getString(
        when (dato) {
            Dato.CORREO -> R.string.error_correo
            Dato.TARJETA -> R.string.error_tarjeta_numero
            Dato.VENCE -> R.string.error_tarjeta_vence
            else -> R.string.campo_caracteres
        }
    )
    ErrorCampo.DIGITOS -> when (dato) {
        Dato.TELEFONO -> getString(R.string.error_telefono)
        Dato.CLABE -> getString(R.string.error_clabe)
        Dato.CODIGO -> getString(R.string.campo_codigo_digitos)
        Dato.BATERIA -> getString(R.string.campo_bateria_rango)
        Dato.CVC -> getString(R.string.error_tarjeta_cvc)
        else -> getString(R.string.campo_solo_numeros)
    }
    ErrorCampo.FUERA_DE_RANGO -> getString(
        when (dato) {
            Dato.BATERIA -> R.string.campo_bateria_rango
            Dato.VENCE -> R.string.error_tarjeta_vencida
            else -> R.string.campo_fuera_de_rango
        }
    )
    ErrorCampo.NO_INSTITUCIONAL -> getString(R.string.error_dominio)
    ErrorCampo.NO_COINCIDE -> getString(R.string.campo_no_coincide)
}

/** No deja escribir más caracteres de los que admite el dato. */
fun EditText.limitarA(dato: Dato) {
    filters = filters.filterNot { it is InputFilter.LengthFilter }.toTypedArray() + InputFilter.LengthFilter(dato.maximo)
}

/**
 * Reúne los campos de un formulario: pone el error debajo de cada uno mientras se escribe (no en los que aún no se tocan)
 * y avisa con [alCambiar] si ya se puede continuar. El botón de continuar se habilita solo con [valido].
 */
class Formulario(private val alCambiar: (valido: Boolean) -> Unit) {
    private class Entrada(val revisar: () -> Boolean)

    private val entradas = mutableListOf<Entrada>()

    var valido: Boolean = false
        private set

    fun campo(campo: CampoTexto, dato: Dato, regla: (String) -> ErrorCampo?) {
        campo.editText.limitarA(dato)
        agregar(campo.editText, regla) { campo.ponerError(campo.context.textoDeError(dato, it)) }
    }

    /** Para un EditText suelto con su propio TextView de error. */
    fun campo(campo: EditText, vistaError: TextView, dato: Dato, regla: (String) -> ErrorCampo?) {
        campo.limitarA(dato)
        agregar(campo, regla) {
            vistaError.text = campo.context.textoDeError(dato, it)
            vistaError.isVisible = it != null
        }
    }

    /** Vuelve a aplicar las reglas (por ejemplo, si cambió algo que no es texto). */
    fun revisar() {
        // Se revisan todos para que cada campo muestre lo suyo.
        valido = entradas.map { it.revisar() }.all { it }
        alCambiar(valido)
    }

    private fun agregar(campo: EditText, regla: (String) -> ErrorCampo?, mostrar: (ErrorCampo?) -> Unit) {
        var tocado = false
        entradas += Entrada {
            val texto = campo.text?.toString().orEmpty()
            tocado = tocado || texto.isNotEmpty()
            val error = regla(texto)
            mostrar(error.takeIf { tocado })
            error == null
        }
        campo.doAfterTextChanged { revisar() }
        revisar()
    }
}

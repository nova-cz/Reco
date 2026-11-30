package com.fcc.reco.ui.comun

import com.fcc.reco.data.model.Reputacion
import com.fcc.reco.R
import android.content.Context
import java.text.NumberFormat
import java.util.Locale

private val formatoPeso: NumberFormat = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX")).apply {
    maximumFractionDigits = 0
    minimumFractionDigits = 0
}

/** 9800 -> "$9,800". */
fun Int.comoPrecio(): String = formatoPeso.format(this)

/** "★ 4.8", o "Nuevo" si todavía no tiene calificaciones. */
fun Context.textoCalificacion(promedio: Double?): String =
    Reputacion.visible(promedio)?.let { getString(R.string.perfil_calificacion_valor, it) } ?: getString(R.string.vendedor_nuevo)

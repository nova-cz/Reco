package com.fcc.reco.ui.comun

import android.net.Uri
import android.widget.ImageView
import androidx.annotation.DrawableRes
import coil3.load
import coil3.request.error
import coil3.request.placeholder
import com.fcc.reco.data.CatalogoAssets
import java.io.File

/** Cuánto puede diferir la proporción de la foto de la del recuadro antes de dejar de recortarla. */
private const val DIFERENCIA_MAXIMA = 1.35f

/** Verdadero si recortar la foto para llenar el recuadro escondería demasiado del equipo (ej. una calculadora vertical). */
internal fun mostrarCompleta(anchoFoto: Int, altoFoto: Int, anchoVista: Int, altoVista: Int): Boolean {
    if (anchoFoto <= 0 || altoFoto <= 0 || anchoVista <= 0 || altoVista <= 0) return false
    val relacion = (anchoFoto.toFloat() / altoFoto) / (anchoVista.toFloat() / altoVista)
    return relacion > DIFERENCIA_MAXIMA || relacion < 1 / DIFERENCIA_MAXIMA
}

private fun ImageView.ajustarEncaje(anchoFoto: Int, altoFoto: Int) {
    scaleType = if (mostrarCompleta(anchoFoto, altoFoto, width, height)) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
}

/**
 * Muestra la primera foto: una URL de Supabase Storage o una foto incluida en la app (se cargan con Coil), o un archivo
 * interno del anuncio. Llena el recuadro, salvo que la foto tenga una proporción muy distinta: entonces se ve completa.
 * Si no hay foto, el ícono de su categoría.
 */
fun ImageView.mostrarFoto(fotos: List<String>, @DrawableRes icono: Int, tamanoIconoDp: Int? = null) {
    val primera = fotos.firstOrNull()
    when {
        primera != null && (primera.startsWith("http") || primera.startsWith(CatalogoAssets.PREFIJO_FOTO)) -> {
            scaleType = ImageView.ScaleType.CENTER_CROP
            alpha = 1f
            layoutParams = layoutParams.apply { width = -1; height = -1 }
            load(primera) {
                placeholder(icono)
                error(icono)
                listener(onSuccess = { _, resultado -> ajustarEncaje(resultado.image.width, resultado.image.height) })
            }
        }
        primera != null && File(primera).exists() -> {
            scaleType = ImageView.ScaleType.CENTER_CROP
            alpha = 1f
            layoutParams = layoutParams.apply { width = -1; height = -1 }
            setImageURI(Uri.fromFile(File(primera)))
            post { drawable?.let { ajustarEncaje(it.intrinsicWidth, it.intrinsicHeight) } }
        }
        else -> {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageResource(icono)
        }
    }
}

package com.fcc.reco.ui.comun

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.ContextCompat
import coil3.asDrawable
import coil3.imageLoader
import coil3.request.Disposable
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.transform.CircleCropTransformation
import com.fcc.reco.R
import java.io.File

/** Círculo con iniciales y degradado diagonal (como "MC" en Inicio o "AR" en el vendedor). */
class AvatarIniciales @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatTextView(context, attrs, defStyleAttr) {

    init {
        setTextAppearance(R.style.Reco_Texto_Boton)
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        if (!isInEditMode) {
            configurar(
                text?.toString().orEmpty().ifEmpty { "RC" },
                ContextCompat.getColor(context, R.color.naranja),
                ContextCompat.getColor(context, R.color.rosa)
            )
        }
    }

    private var cargaDeFoto: Disposable? = null

    fun configurar(iniciales: String, colorInicio: Int, colorFin: Int) {
        cargaDeFoto?.dispose()
        text = iniciales.take(2).uppercase()
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(colorInicio, colorFin)
        ).apply { shape = GradientDrawable.OVAL }
    }

    /**
     * Pone la foto (URL de Storage o de Google, o archivo interno de la demo) recortada en círculo sobre lo ya
     * configurado. Sin foto, o si no carga, quedan las iniciales.
     */
    fun mostrarFoto(foto: String?) {
        if (foto.isNullOrBlank()) return
        val pedido = ImageRequest.Builder(context)
            .data(if (foto.startsWith("http")) foto else File(foto))
            .transformations(CircleCropTransformation())
            .size(LADO_FOTO)
            .target(onSuccess = { imagen ->
                text = ""
                background = imagen.asDrawable(resources)
            })
            .build()
        cargaDeFoto = context.imageLoader.enqueue(pedido)
    }

    /** Toma las iniciales de un nombre completo ("Miguel Cruz" -> "MC"). */
    fun configurarConNombre(nombre: String, colorInicio: Int, colorFin: Int) {
        val iniciales = nombre.trim().split(" ").filter { it.isNotEmpty() }
            .take(2).joinToString("") { it.first().toString() }
        configurar(iniciales.ifEmpty { "?" }, colorInicio, colorFin)
    }

    private companion object {
        const val LADO_FOTO = 384
    }
}

package com.fcc.reco.ui.vendedor

import android.os.Bundle
import android.text.InputFilter
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.fcc.reco.R
import com.fcc.reco.data.model.Grado
import com.fcc.reco.databinding.FragmentPublicar1Binding
import com.fcc.reco.domain.BorradorAnuncio
import com.fcc.reco.domain.Campos
import com.fcc.reco.domain.ValidadorPublicacion
import com.fcc.reco.ui.comun.Dato
import com.fcc.reco.ui.comun.Formulario
import com.fcc.reco.ui.comun.ajustarPorBarrasDelSistema
import com.fcc.reco.ui.comun.dp
import com.fcc.reco.ui.comun.irA
import com.fcc.reco.ui.comun.sumarMargenInferiorDeBarras
import kotlinx.coroutines.launch

/** Publicar 1 de 3 · Tu equipo: almacenamiento, RAM, color, grado, batería, IMEI o serie y accesorios (Figma 48:1662). */
class Publicar1Fragment : Fragment(R.layout.fragment_publicar_1) {

    private val vm: PublicarViewModel by activityViewModels()
    private val accesorios = listOf("Cargador", "Caja", "Funda", "Cable")

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentPublicar1Binding.bind(view)
        b.scroll.ajustarPorBarrasDelSistema(arriba = true, abajo = false)
        b.botonSiguiente.sumarMargenInferiorDeBarras(16)
        b.cabecera.configurar(this, vm, 1, R.string.pub_p1)

        val inicial = vm.borrador
        if (inicial.modelo == null) {
            findNavController().popBackStack(R.id.elegirModelo, false)
            return
        }
        val esImei = ValidadorPublicacion.requiereImei(inicial.categoria)
        b.etiquetaId.setText(if (esImei) R.string.pub_imei else R.string.pub_serie)
        b.campoId.editText.hint = if (esImei) "490154203237518" else "C02FQ6LR9ABC"
        b.campoId.editText.inputType = if (esImei) android.text.InputType.TYPE_CLASS_NUMBER
            else android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        val llevaBateria = ValidadorPublicacion.llevaBateria(inicial.categoria)
        b.bloqueBateria.visibility = if (llevaBateria) View.VISIBLE else View.GONE
        if (inicial.saludBateria != null) b.campoBateria.texto = inicial.saludBateria.toString()
        b.campoId.texto = inicial.identificador

        // IMEI: 15 dígitos. Serie: hasta 20 letras o números. Sin espacios ni signos.
        b.campoId.editText.filters = arrayOf(
            InputFilter { origen, desde, hasta, _, _, _ ->
                origen.subSequence(desde, hasta).filter { it.isLetterOrDigit() && it.code < 128 }
                    .takeIf { it.length != hasta - desde }
            },
            InputFilter.LengthFilter(if (esImei) 15 else 20)
        )
        // "Siguiente" se habilita solo con un identificador válido y, si lleva batería, su salud de 1 a 100.
        var bateriaBien = !llevaBateria
        fun pintarBoton() {
            b.botonSiguiente.isEnabled = bateriaBien && vm.errorIdentificador() == null
        }
        val formulario = Formulario { valido -> bateriaBien = valido || !llevaBateria; pintarBoton() }
        b.campoBateria.editText.doAfterTextChanged { vm.saludBateria(it?.toString()?.toIntOrNull()) }
        if (llevaBateria) formulario.campo(b.campoBateria, Dato.BATERIA, Campos::bateria)
        b.campoId.editText.doAfterTextChanged {
            vm.identificador(it?.toString().orEmpty())
            pintarEstadoId(b, esImei)
            pintarBoton()
        }
        pintarEstadoId(b, esImei)
        pintarBoton()

        // Grados A / B / C
        val descripciones = mapOf(Grado.A to R.string.grado_a_desc, Grado.B to R.string.grado_b_desc, Grado.C to R.string.grado_c_desc)
        val tarjetas = Grado.entries.map { grado ->
            val tarjeta = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(12), dp(12), dp(12))
                isClickable = true
                isFocusable = true
                setOnClickListener { vm.grado(grado) }
            }
            tarjeta.addView(TextView(requireContext()).apply {
                text = grado.letra
                gravity = android.view.Gravity.CENTER
                setTextAppearance(R.style.Reco_Texto_Boton)
                setBackgroundResource(R.drawable.bg_icono_gris)
            }, LinearLayout.LayoutParams(dp(32), dp(32)))
            tarjeta.addView(TextView(requireContext()).apply {
                text = grado.etiqueta
                setTextAppearance(R.style.Reco_Texto_Boton)
                textSize = 15f
            }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(10) })
            tarjeta.addView(TextView(requireContext()).apply {
                setText(descripciones.getValue(grado))
                setTextAppearance(R.style.Reco_Texto_Secundario)
                textSize = 11f
            })
            b.filaGrados.addView(tarjeta, LinearLayout.LayoutParams(0, -2, 1f).apply { if (grado != Grado.A) marginStart = dp(8) })
            grado to tarjeta
        }

        b.modelo.modeloCambiar.setOnClickListener { findNavController().popBackStack(R.id.elegirModelo, false) }
        b.botonSiguiente.setOnClickListener { findNavController().irA(R.id.publicar2) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.estado.collect { borrador ->
                    val m = borrador.modelo ?: return@collect
                    b.modelo.pintar(this@Publicar1Fragment, borrador)
                    b.bloqueAlm.visibility = if (m.almacenamientos.isEmpty()) View.GONE else View.VISIBLE
                    b.bloqueRam.visibility = if (m.rams.isEmpty()) View.GONE else View.VISIBLE
                    b.grupoAlm.llenarUnico(m.almacenamientos, borrador.almacenamiento) { vm.almacenamiento(it) }
                    b.grupoRam.llenarUnico(m.rams, borrador.ram) { vm.ram(it) }
                    b.grupoColor.llenarUnico(m.colores, borrador.color) { vm.color(it) }
                    b.grupoAccesorios.llenarMultiple(accesorios, borrador.accesorios) { vm.alternarAccesorio(it) }
                    tarjetas.forEach { (grado, tarjeta) -> pintarGrado(tarjeta, grado == borrador.grado) }
                }
            }
        }
    }

    private fun pintarGrado(tarjeta: LinearLayout, activo: Boolean) {
        tarjeta.setBackgroundResource(if (activo) R.drawable.bg_tarjeta_negra else R.drawable.bg_tarjeta)
        val blanco = ContextCompat.getColor(requireContext(), R.color.white)
        val tinta = ContextCompat.getColor(requireContext(), R.color.tinta)
        val gris = ContextCompat.getColor(requireContext(), R.color.texto_secundario)
        (tarjeta.getChildAt(1) as TextView).setTextColor(if (activo) blanco else tinta)
        (tarjeta.getChildAt(2) as TextView).setTextColor(if (activo) 0xCCFFFFFF.toInt() else gris)
    }

    /** Muestra bajo el campo si el IMEI o número de serie es válido (nada mientras esté vacío). */
    private fun pintarEstadoId(b: FragmentPublicar1Binding, esImei: Boolean) {
        val error = vm.errorIdentificador()
        val texto = b.estadoId
        texto.visibility = if (vm.borrador.identificador.isEmpty()) View.GONE else View.VISIBLE
        if (error == null) {
            texto.pintarAviso(getString(if (esImei) R.string.pub_id_ok_imei else R.string.pub_id_ok_serie), R.color.estado_verde, R.color.estado_verde_fondo, R.drawable.ic_check)
        } else {
            texto.pintarAviso(getString(error.mensaje(esImei)), R.color.estado_rojo, R.color.estado_rojo_fondo, R.drawable.ic_info)
        }
    }
}

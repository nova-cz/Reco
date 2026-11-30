package com.fcc.reco.ui.comun

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.FragmentManager
import com.fcc.reco.R
import com.fcc.reco.databinding.SheetProponerBinding
import com.fcc.reco.domain.ReglasChat
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.chip.ChipGroup

/** "Proponer cambio": solo los puntos seguros y horarios del vendedor. Devuelve la elección al chat. */
class ProponerBottomSheet : BottomSheetDialogFragment() {

    override fun onCreateView(inflater: LayoutInflater, contenedor: ViewGroup?, estado: Bundle?): View {
        val b = SheetProponerBinding.inflate(inflater, contenedor, false)
        val argumentos = requireArguments()
        val puntos = argumentos.getStringArray(PUNTOS)?.toList().orEmpty()
        val horarios = argumentos.getStringArray(HORARIOS)?.toList().orEmpty()
        val puntoActual = argumentos.getString(PUNTO).orEmpty()
        val horarioActual = argumentos.getString(HORARIO).orEmpty()
        var punto: String? = estado?.getString(PUNTO) ?: puntoActual.takeIf { it in puntos }
        var horario: String? = estado?.getString(HORARIO) ?: horarioActual.takeIf { it in horarios }
        elegido = { Bundle().apply { putString(PUNTO, punto); putString(HORARIO, horario) } }

        // "Proponer" se habilita con un punto y un horario del vendedor distintos a la cita actual.
        fun revisar() {
            val error = ReglasChat.errorDePropuesta(punto, horario, puntos, horarios, puntoActual, horarioActual)
            b.botonProponer.isEnabled = error == null
            b.error.isVisible = error != null
            if (error != null) {
                b.error.setText(if (error == ReglasChat.ErrorPropuesta.IGUAL) R.string.chat_propuesta_igual else R.string.chat_propuesta_incompleta)
            }
        }
        chipsUnicos(b.grupoPuntos, puntos, punto) { punto = it; revisar() }
        chipsUnicos(b.grupoHorarios, horarios, horario) { horario = it; revisar() }
        revisar()
        b.botonProponer.setOnClickListener {
            parentFragmentManager.setFragmentResult(RESULTADO, Bundle().apply { putString(PUNTO, punto); putString(HORARIO, horario) })
            dismiss()
        }
        return b.root
    }

    private var elegido: () -> Bundle = { Bundle() }

    override fun onSaveInstanceState(salida: Bundle) {
        super.onSaveInstanceState(salida)
        salida.putAll(elegido())
    }

    override fun onStart() {
        super.onStart()
        (dialog as? BottomSheetDialog)?.behavior?.apply { state = BottomSheetBehavior.STATE_EXPANDED; skipCollapsed = true }
    }

    private fun chipsUnicos(grupo: ChipGroup, textos: List<String>, inicial: String?, alElegir: (String) -> Unit) {
        val chips = textos.map { texto ->
            ChipFiltro(requireContext()).apply {
                text = texto
                cerrarAlActivar = false
                activo = texto == inicial
                grupo.addView(this)
            }
        }
        chips.forEachIndexed { i, chip ->
            chip.setOnClickListener {
                chips.forEachIndexed { j, otro -> otro.activo = i == j }
                alElegir(textos[i])
            }
        }
    }

    companion object {
        const val RESULTADO = "propuesta"
        const val PUNTO = "punto"
        const val HORARIO = "horario"
        private const val PUNTOS = "puntos"
        private const val HORARIOS = "horarios"
        private const val TAG = "proponer_sheet"

        fun mostrar(fm: FragmentManager, puntos: List<String>, horarios: List<String>, punto: String, horario: String) {
            if (fm.findFragmentByTag(TAG) != null) return
            ProponerBottomSheet().apply {
                arguments = Bundle().apply {
                    putStringArray(PUNTOS, puntos.toTypedArray()); putStringArray(HORARIOS, horarios.toTypedArray())
                    putString(PUNTO, punto); putString(HORARIO, horario)
                }
            }.show(fm, TAG)
        }
    }
}

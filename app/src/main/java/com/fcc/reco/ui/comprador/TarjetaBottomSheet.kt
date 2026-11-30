package com.fcc.reco.ui.comprador

import android.os.Bundle
import android.text.InputType
import android.text.method.DigitsKeyListener
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.viewModels
import com.fcc.reco.R
import com.fcc.reco.databinding.SheetTarjetaBinding
import com.fcc.reco.domain.Campos
import com.fcc.reco.domain.ValidadorPago
import com.fcc.reco.ui.comun.Dato
import com.fcc.reco.ui.comun.Formulario
import com.fcc.reco.ui.comun.dejarSitioAlTeclado
import com.fcc.reco.ui.comun.expandirHoja
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import java.util.Calendar

/** Captura la tarjeta de prueba (validada, pero no se guarda más que los últimos 4 dígitos). */
class TarjetaBottomSheet : BottomSheetDialogFragment() {

    private val viewModel: ComprarViewModel by viewModels(ownerProducer = { requireParentFragment() })

    override fun onCreateView(inflater: LayoutInflater, contenedor: ViewGroup?, estado: Bundle?): View {
        val b = SheetTarjetaBinding.inflate(inflater, contenedor, false)
        val hoy = Calendar.getInstance()
        // La fecha lleva "/": teclado de fecha.
        b.campoVence.editText.inputType = InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_DATE
        b.campoNumero.editText.keyListener = DigitsKeyListener.getInstance("0123456789 ")
        val formulario = Formulario { b.botonGuardar.isEnabled = it }
        formulario.campo(b.campoNumero, Dato.TARJETA, Campos::tarjeta)
        formulario.campo(b.campoVence, Dato.VENCE) {
            Campos.vencimiento(it, hoy.get(Calendar.YEAR), hoy.get(Calendar.MONTH) + 1)
        }
        formulario.campo(b.campoCvc, Dato.CVC, Campos::cvc)
        b.root.dejarSitioAlTeclado()
        b.botonGuardar.setOnClickListener {
            if (!formulario.valido) return@setOnClickListener
            viewModel.cambiarTarjeta(ValidadorPago.ultimos4(b.campoNumero.texto))
            dismiss()
        }
        return b.root
    }

    override fun onStart() {
        super.onStart()
        expandirHoja()
    }

    companion object {
        const val TAG = "tarjeta_sheet"
    }
}

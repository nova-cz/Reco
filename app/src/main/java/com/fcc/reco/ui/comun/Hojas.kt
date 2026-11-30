package com.fcc.reco.ui.comun

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/** Con el teclado abierto la hoja deja ese espacio abajo, para que su botón siga a la vista. */
fun View.dejarSitioAlTeclado() {
    ViewCompat.setOnApplyWindowInsetsListener(this) { vista, insets ->
        vista.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom)
        insets
    }
}

/** La hoja se abre completa (sin quedarse a la mitad). */
fun BottomSheetDialogFragment.expandirHoja() {
    (dialog as? BottomSheetDialog)?.behavior?.apply { state = BottomSheetBehavior.STATE_EXPANDED; skipCollapsed = true }
}

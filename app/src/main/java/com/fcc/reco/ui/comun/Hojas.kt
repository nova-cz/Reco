package com.fcc.reco.ui.comun

import android.view.WindowManager
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/**
 * La hoja se abre completa y deja sitio al teclado. Las hojas con campos tienen el contenido desplazable y el botón
 * fuera de él, así que el botón sigue a la vista (sin agregar márgenes: el sistema ya descuenta el teclado).
 */
fun BottomSheetDialogFragment.expandirHoja() {
    @Suppress("DEPRECATION") // en Android 11+ el teclado llega como inset; antes, esto es lo que cambia el tamaño
    dialog?.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    (dialog as? BottomSheetDialog)?.behavior?.apply { state = BottomSheetBehavior.STATE_EXPANDED; skipCollapsed = true }
}

package com.fcc.reco.ui.vendedor

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.fcc.reco.R
import androidx.lifecycle.viewModelScope
import com.fcc.reco.data.Repositorios
import com.fcc.reco.data.model.PerfilVendedor
import com.fcc.reco.domain.Campos
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EstadoRegistro(
    val punto: String? = null,
    val dias: Set<String> = emptySet(),
    val franjas: Set<String> = emptySet(),
    val reglas: Boolean = false,
    /** No se pudo guardar (sin red o el servidor lo rechazó). */
    val errorGeneral: Int? = null,
    val registrado: Boolean = false
) {
    /** Lo primero que falta de lo que se elige tocando; null si está todo. */
    val falta: Int?
        get() = when {
            punto == null -> R.string.error_registro_punto
            dias.isEmpty() || franjas.isEmpty() -> R.string.error_registro_dias
            !reglas -> R.string.error_registro_reglas
            else -> null
        }
}

class RegistroVendedorViewModel(aplicacion: Application) : AndroidViewModel(aplicacion) {

    private val perfil get() = Repositorios.perfil

    private val _estado = MutableStateFlow(EstadoRegistro())
    val estado: StateFlow<EstadoRegistro> = _estado.asStateFlow()

    fun elegirPunto(punto: String) = _estado.update { it.copy(punto = punto, errorGeneral = null) }

    fun alternarDia(dia: String) = _estado.update {
        it.copy(dias = if (dia in it.dias) it.dias - dia else it.dias + dia, errorGeneral = null)
    }

    fun alternarFranja(franja: String) = _estado.update {
        it.copy(franjas = if (franja in it.franjas) it.franjas - franja else it.franjas + franja, errorGeneral = null)
    }

    fun alternarReglas() = _estado.update { it.copy(reglas = !it.reglas, errorGeneral = null) }

    /** La pantalla solo deja continuar con los campos válidos; aquí se vuelve a comprobar. */
    fun crear(apodo: String, acerca: String, telefono: String, clabe: String) {
        val e = _estado.value
        val campos = listOf(Campos.apodo(apodo), Campos.acerca(acerca), Campos.telefono(telefono), Campos.clabe(clabe))
        if (e.falta != null || campos.any { it != null }) return

        val datos = PerfilVendedor(
            telefono = telefono,
            puntoEntrega = e.punto!!,
            dias = e.dias.toList(),
            franjas = e.franjas.toList(),
            clabe = clabe,
            apodo = apodo,
            acerca = acerca.trim()
        )
        viewModelScope.launch {
            runCatching { perfil.activarVendedor(datos) }
                .onSuccess { _estado.update { it.copy(registrado = true) } }
                .onFailure { _estado.update { it.copy(errorGeneral = R.string.error_red) } }
        }
    }
}

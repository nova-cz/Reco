package com.fcc.reco.ui.comun

import android.app.Application
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.fcc.reco.R
import com.fcc.reco.data.DatosSimulados
import com.fcc.reco.data.Repositorios
import com.fcc.reco.data.local.SesionLocal
import com.fcc.reco.databinding.FragmentPuntosEntregaBinding
import com.fcc.reco.databinding.ItemPuntoEntregaBinding
import com.fcc.reco.domain.HorariosEntrega
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EstadoEntrega(
    val puntos: Set<String> = emptySet(),
    val dias: Set<String> = emptySet(),
    val horas: Set<String> = emptySet()
) {
    /** Lo primero que falta para poder guardar; null si está completo. */
    val falta: Int?
        get() = when {
            puntos.isEmpty() -> R.string.error_entrega_punto
            HorariosEntrega.combinar(dias, horas).isEmpty() -> R.string.error_entrega_horario
            else -> null
        }
}

class PuntosEntregaViewModel(aplicacion: Application) : EdicionViewModel(aplicacion) {
    private val vendedor = SesionLocal(aplicacion).leer()?.vendedor

    private val _estado = MutableStateFlow(
        vendedor.let { v ->
            val horarios = v?.horariosElegidos.orEmpty()
            EstadoEntrega(
                v?.puntosElegidos.orEmpty().toSet(), HorariosEntrega.dias(horarios),
                HorariosEntrega.horas(horarios).take(HorariosEntrega.MAXIMO_HORAS).toSet()
            )
        }
    )
    val estado: StateFlow<EstadoEntrega> = _estado.asStateFlow()

    fun alternarPunto(punto: String) = _estado.update { it.copy(puntos = it.puntos.alternar(punto)) }
    fun alternarDia(dia: String) = _estado.update { it.copy(dias = it.dias.alternar(dia)) }

    fun alternarHora(hora: String) = _estado.update {
        if (hora !in it.horas && it.horas.size >= HorariosEntrega.MAXIMO_HORAS) it
        else it.copy(horas = it.horas.alternar(hora))
    }

    private fun Set<String>.alternar(valor: String) = if (valor in this) this - valor else this + valor

    fun guardar() {
        val e = _estado.value
        if (e.falta != null) return
        // En el orden del catálogo: el primero queda como punto principal.
        val puntos = DatosSimulados.puntosEntrega.map { it.nombre }.filter { it in e.puntos }
        val horarios = HorariosEntrega.combinar(e.dias, e.horas)
        guardarCambios { Repositorios.perfil.actualizarEntrega(puntos, horarios) }
    }
}

/** Cuenta → Puntos de entrega (vendedor): puntos del campus, días y horas. */
class PuntosEntregaFragment : Fragment(R.layout.fragment_puntos_entrega) {

    private val viewModel: PuntosEntregaViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentPuntosEntregaBinding.bind(view)
        b.raiz.ajustarPorBarrasDelSistema(arriba = true, abajo = true)
        b.botonAtras.setOnClickListener { findNavController().popBackStack() }
        b.horasTitulo.text = getString(R.string.entrega_horas_titulo, HorariosEntrega.MAXIMO_HORAS)

        val filas = DatosSimulados.puntosEntrega.map { punto ->
            ItemPuntoEntregaBinding.inflate(LayoutInflater.from(requireContext()), b.listaPuntos, false).also { fila ->
                fila.nombre.text = punto.nombre
                fila.descripcion.text = punto.descripcion
                fila.root.setOnClickListener { viewModel.alternarPunto(punto.nombre) }
                b.listaPuntos.addView(fila.root)
            }
        }
        val dias = chips(b.grupoDias, HorariosEntrega.DIAS) { viewModel.alternarDia(it) }
        val horas = chips(b.grupoHoras, HorariosEntrega.HORAS) { viewModel.alternarHora(it) }
        b.botonGuardar.setOnClickListener { viewModel.guardar() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.estado.collect { e ->
                    filas.forEachIndexed { i, fila -> pintarPunto(fila, DatosSimulados.puntosEntrega[i].nombre in e.puntos) }
                    dias.forEach { (valor, chip) -> chip.activo = valor in e.dias }
                    horas.forEach { (valor, chip) -> chip.activo = valor in e.horas }
                    b.error.visibility = if (e.falta == null) View.GONE else View.VISIBLE
                    e.falta?.let { b.error.setText(it) }
                    b.botonGuardar.isEnabled = e.falta == null && !viewModel.guardando.value
                }
            }
        }
        observarGuardado(viewModel, b.botonGuardar) { viewModel.estado.value.falta == null }
    }

    private fun chips(grupo: ChipGroup, valores: List<String>, alTocar: (String) -> Unit): List<Pair<String, ChipFiltro>> =
        valores.map { valor ->
            valor to ChipFiltro(requireContext()).apply {
                text = valor
                cerrarAlActivar = false
                setOnClickListener { alTocar(valor) }
                grupo.addView(this)
            }
        }

    private fun pintarPunto(f: ItemPuntoEntregaBinding, elegido: Boolean) {
        f.root.setBackgroundResource(if (elegido) R.drawable.bg_punto_seleccionado else R.drawable.bg_punto_normal)
        f.cajaIcono.setBackgroundResource(if (elegido) R.drawable.bg_icono_azul_chico else R.drawable.bg_icono_blanco)
        ImageViewCompat.setImageTintList(
            f.icono,
            ColorStateList.valueOf(ContextCompat.getColor(requireContext(), if (elegido) R.color.white else R.color.texto_secundario))
        )
        f.radio.setBackgroundResource(if (elegido) R.drawable.bg_circulo_azul else R.drawable.bg_radio_vacio)
        f.radioCheck.visibility = if (elegido) View.VISIBLE else View.GONE
    }
}

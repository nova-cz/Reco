package com.fcc.reco.ui.comun

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.fcc.reco.R
import com.fcc.reco.data.Repositorios
import com.fcc.reco.databinding.FragmentPerfilBinding
import com.fcc.reco.databinding.ItemAnuncioPanelBinding
import com.fcc.reco.databinding.ItemMenuPerfilBinding
import com.fcc.reco.ui.acceso.cerrarSesionYSalir
import kotlinx.coroutines.launch

/**
 * Cuenta (Figma 48:1944): un solo Fragment, sin modos. Si el estudiante ya es vendedor muestra sus artículos,
 * su perfil público y sus reseñas; si no, la tarjeta "¿Quieres vender algo?".
 */
class PerfilFragment : Fragment(R.layout.fragment_perfil) {

    private val viewModel: PerfilViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentPerfilBinding.bind(view)
        b.raiz.ajustarPorBarrasDelSistema(arriba = true, abajo = true)
        viewModel.refrescar()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.estado.collect { pintar(b, it) }
            }
        }
    }

    private fun pintar(b: FragmentPerfilBinding, e: EstadoPerfil) {
        val s = e.sesion ?: return
        val ctx = requireContext()
        val nav = findNavController()
        val esVendedor = s.esVendedor

        // Tarjeta
        b.tarjeta.pintarBase(s.nombre, s.carrera.orEmpty(), s.creado, ContextCompat.getColor(ctx, R.color.azul), ContextCompat.getColor(ctx, R.color.verde_reco), s.foto)
        b.tarjeta.insigniaVerificado.configurar(ChipInsignia.Tipo.VERIFICADO_AZUL, getString(R.string.verificado_universidad, s.universidad ?: "BUAP"))
        if (esVendedor) {
            b.tarjeta.pintarCifras(
                e.compras.toString() to getString(R.string.perfil_compras),
                e.ventas.toString() to getString(R.string.perfil_ventas),
                (e.calificacion?.let { getString(R.string.perfil_calificacion_valor, it) } ?: "—") to getString(R.string.perfil_calificacion)
            )
        } else {
            b.tarjeta.pintarCifras(
                e.compras.toString() to getString(R.string.perfil_compras),
                e.favoritos.toString() to getString(R.string.perfil_favoritos),
                e.resenasDadas.toString() to getString(R.string.perfil_resenas)
            )
        }

        // "¿Quieres vender algo?" solo si aún no es vendedor
        b.tarjetaVender.visibility = if (esVendedor) View.GONE else View.VISIBLE
        b.tarjetaVender.setOnClickListener { nav.irA(R.id.vendeEnReco) }

        // Vendedor: artículos y reseñas recibidas
        b.seccionVendedor.visibility = if (esVendedor) View.VISIBLE else View.GONE
        if (esVendedor) {
            val inflater = LayoutInflater.from(ctx)
            // La pantalla se repinta cada vez que cambian los datos: sin limpiar, los artículos se duplican.
            b.listaArticulos.removeAllViews()
            CuadriculaProductos.armarFilas(b.listaArticulos, e.articulos, igualarAlturas = false) { fila, item ->
                val c = ItemAnuncioPanelBinding.inflate(inflater, fila, false)
                c.titulo.text = item.anuncio.titulo
                c.precio.text = item.anuncio.precio.comoPrecio()
                c.foto.mostrarFoto(item.anuncio.fotos, item.anuncio.categoria.icono)
                c.chipEstado.ponerEstado(item.estado.etiqueta, item.estado.estilo)
                c.root.setOnClickListener { nav.irA(R.id.misVentas) }
                c.root
            }
            b.sinArticulos.visibility = if (e.articulos.isEmpty()) View.VISIBLE else View.GONE
            b.verTodoArticulos.setOnClickListener { nav.irA(R.id.misVentas) }
            b.botonPerfilPublico.setOnClickListener {
                nav.irA(R.id.perfilPublico, Bundle().apply { putString("vendedor", s.nombreCorto) })
            }
            b.listaResenas.llenarResenas(e.resenas.take(1))
            b.sinResenas.visibility = if (e.resenas.isEmpty()) View.VISIBLE else View.GONE
            b.verResenas.visibility = if (e.resenas.size > 1) View.VISIBLE else View.GONE
            b.verResenas.text = getString(R.string.perfil_ver_las, e.resenas.size)
            b.verResenas.setOnClickListener { nav.irA(R.id.perfilPublico, Bundle().apply { putString("vendedor", s.nombreCorto); putBoolean("resenas", true) }) }
        }

        // Menú
        b.menu.removeAllViews()
        val filas = buildList<Fila> {
            add(Fila(R.drawable.ic_compras, getString(R.string.perfil_mis_compras), e.porEntregar.takeIf { it > 0 }?.let { getString(R.string.perfil_por_entregar, it) }) { nav.irA(R.id.compras) })
            add(Fila(R.drawable.ic_favorito, getString(R.string.tab_favoritos), null) { nav.irA(R.id.favoritos) })
            if (esVendedor) {
                val v = s.vendedor!!
                val puntos = v.puntosElegidos
                val resumen = if (puntos.size > 1) getString(R.string.perfil_puntos_varios, puntos.size) else puntos.firstOrNull()
                add(Fila(R.drawable.ic_ubicacion, getString(R.string.perfil_puntos), resumen) { nav.irA(R.id.puntosEntrega) })
                add(Fila(R.drawable.ic_tarjeta, getString(R.string.perfil_cobro), getString(R.string.perfil_clabe, v.clabe.takeLast(4))) { nav.irA(R.id.datosCobro) })
            }
            if (Repositorios.moderacion.esModerador) {
                add(Fila(R.drawable.ic_verificado, getString(R.string.revision_titulo), null) { nav.irA(R.id.revision) })
            }
            add(Fila(R.drawable.ic_perfil, getString(R.string.perfil_mis_datos), getString(R.string.perfil_mis_datos_valor)) { nav.irA(R.id.misDatos) })
            add(Fila(R.drawable.ic_info, getString(R.string.perfil_ayuda), null) { mostrarReglas() })
            add(Fila(R.drawable.ic_cerrar, getString(R.string.cerrar_sesion), null, rojo = true, conChevron = false) { requireActivity().cerrarSesionYSalir() })
        }
        val inflater = LayoutInflater.from(ctx)
        filas.forEachIndexed { i, f ->
            val r = ItemMenuPerfilBinding.inflate(inflater, b.menu, false)
            r.icono.setImageResource(f.icono)
            r.titulo.text = f.titulo
            r.valor.text = f.valor.orEmpty()
            r.valor.visibility = if (f.valor == null) View.GONE else View.VISIBLE
            r.chevron.visibility = if (f.conChevron) View.VISIBLE else View.GONE
            if (f.rojo) {
                val rojo = ContextCompat.getColor(ctx, R.color.estado_rojo)
                r.titulo.setTextColor(rojo)
                r.icono.setBackgroundResource(R.drawable.bg_circulo_rojo_suave)
                androidx.core.widget.ImageViewCompat.setImageTintList(r.icono, android.content.res.ColorStateList.valueOf(rojo))
            }
            r.root.setOnClickListener { f.alTocar() }
            b.menu.addView(r.root)
            if (i < filas.lastIndex) b.menu.addView(View(ctx).apply { setBackgroundColor(ContextCompat.getColor(ctx, R.color.borde_suave)) }, android.widget.LinearLayout.LayoutParams(-1, 1))
        }
    }

    private class Fila(val icono: Int, val titulo: String, val valor: String?, val rojo: Boolean = false, val conChevron: Boolean = true, val alTocar: () -> Unit)

    private fun mostrarReglas() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.perfil_reglas_titulo)
            .setMessage(R.string.perfil_reglas)
            .setPositiveButton(R.string.entendido, null)
            .setNeutralButton(R.string.creditos_fotos) { _, _ -> findNavController().irA(R.id.creditosFotos) }
            .show()
    }
}

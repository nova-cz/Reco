package com.fcc.reco.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.NavHostFragment
import com.fcc.reco.R
import com.fcc.reco.data.Repositorios
import com.fcc.reco.data.local.SesionLocal
import com.fcc.reco.ui.acceso.AccesoActivity
import com.fcc.reco.databinding.ActivityMainBinding
import com.fcc.reco.ui.comun.ItemBarra
import com.fcc.reco.ui.comun.edgeToEdgeClaro
import com.fcc.reco.ui.comun.irA
import com.fcc.reco.ui.comun.sumarMargenInferiorDeBarras
import kotlinx.coroutines.launch

/**
 * Única Activity de la app (sin modo vendedor): NavHost con `nav_main`, barra inferior flotante
 * (Inicio, Favoritos, Compras, Cuenta) y el botón "Vender" aparte.
 * "Vender" abre "Vende en Reco" si el estudiante aún no es vendedor, o "Mis ventas" si ya lo es.
 */
class MainActivity : AppCompatActivity() {

    private var alVolver: () -> Unit = {}

    override fun onResume() {
        super.onResume()
        alVolver()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Si el proceso se reinició y los datos de Supabase no están cargados, se vuelve por el acceso (que los carga).
        if (!Repositorios.listo) {
            startActivity(Intent(this, AccesoActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
            return
        }
        edgeToEdgeClaro()
        val b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        val nav = (supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment).navController
        b.barra.configurar(
            listOf(
                ItemBarra(R.id.inicio, R.drawable.ic_inicio, R.string.tab_inicio),
                ItemBarra(R.id.favoritos, R.drawable.ic_favorito, R.string.tab_favoritos),
                ItemBarra(R.id.compras, R.drawable.ic_compras, R.string.tab_compras),
                ItemBarra(R.id.cuenta, R.drawable.ic_perfil, R.string.tab_cuenta)
            )
        )
        b.barra.vincularFondo(b.navHost)
        b.barra.vincular(nav)
        b.barraContenedor.sumarMargenInferiorDeBarras(16)

        b.botonVender.setOnClickListener {
            val esVendedor = SesionLocal(this).leer()?.esVendedor == true
            nav.irA(if (esVendedor) R.id.misVentas else R.id.vendeEnReco)
        }

        // Estas pantallas traen su propia barra inferior (precio, pagar, confirmar...) o son un asistente.
        val sinBarra = setOf(
            R.id.detalleProducto, R.id.comprar, R.id.detallePedido, R.id.vendeEnReco,
            R.id.elegirModelo, R.id.publicar1, R.id.publicar2, R.id.publicar3, R.id.creditosFotos,
            R.id.misDatos, R.id.puntosEntrega, R.id.datosCobro, R.id.revision, R.id.chat
        )
        // Con Supabase, lo que hizo otra cuenta (marcar entregado, aprobar) se ve al cambiar de pantalla o al volver.
        alVolver = { lifecycleScope.launch { Repositorios.sincronizar() } }
        nav.addOnDestinationChangedListener { _, destino, _ ->
            alVolver()
            b.barraContenedor.visibility = if (destino.id in sinBarra) View.GONE else View.VISIBLE
        }
    }
}

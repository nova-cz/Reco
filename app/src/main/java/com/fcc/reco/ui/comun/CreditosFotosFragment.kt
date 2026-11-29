package com.fcc.reco.ui.comun

import android.app.Application
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.URLSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.AndroidViewModel
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fcc.reco.R
import com.fcc.reco.data.CatalogoAssets
import com.fcc.reco.data.CreditoProducto
import com.fcc.reco.databinding.FragmentCreditosFotosBinding
import com.fcc.reco.databinding.ItemCreditoBinding

class CreditosFotosViewModel(aplicacion: Application) : AndroidViewModel(aplicacion) {
    /** Viajan dentro de la app, así que se ven igual sin internet. */
    val creditos: List<CreditoProducto> = CatalogoAssets.leerCreditos(
        aplicacion.assets.open(CatalogoAssets.CREDITOS).bufferedReader().use { it.readText() }
    )
}

/** Cuenta → Ayuda → Créditos de fotos: autor, licencia y origen de cada foto del catálogo. */
class CreditosFotosFragment : Fragment(R.layout.fragment_creditos_fotos) {

    private val viewModel: CreditosFotosViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentCreditosFotosBinding.bind(view)
        b.raiz.ajustarPorBarrasDelSistema(arriba = true, abajo = true)
        b.botonAtras.setOnClickListener { findNavController().popBackStack() }
        b.lista.layoutManager = LinearLayoutManager(requireContext())
        b.lista.adapter = CreditosAdapter(viewModel.creditos)
    }
}

private class CreditosAdapter(private val creditos: List<CreditoProducto>) : RecyclerView.Adapter<CreditosAdapter.Holder>() {

    class Holder(val b: ItemCreditoBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(padre: ViewGroup, tipo: Int) =
        Holder(ItemCreditoBinding.inflate(LayoutInflater.from(padre.context), padre, false)).also {
            it.b.fotos.movementMethod = LinkMovementMethod.getInstance()
        }

    override fun onBindViewHolder(h: Holder, posicion: Int) {
        val c = creditos[posicion]
        val ctx = h.b.root.context
        h.b.producto.text = c.producto
        h.b.generica.visibility = if (c.generica) View.VISIBLE else View.GONE
        val texto = SpannableStringBuilder()
        c.fotos.forEachIndexed { i, f ->
            if (i > 0) texto.append("\n\n")
            texto.append(ctx.getString(R.string.creditos_foto, i + 1, f.autor)).append('\n')
            // La licencia y la página original quedan enlazadas, como piden las licencias CC.
            texto.enlazar(f.licencia, f.licenciaUrl.ifEmpty { f.origen })
            texto.append(" · ")
            texto.enlazar(ctx.getString(R.string.creditos_ver_original), f.origen)
        }
        h.b.fotos.text = texto
    }

    private fun SpannableStringBuilder.enlazar(texto: String, url: String) {
        val inicio = length
        append(texto)
        setSpan(URLSpan(url), inicio, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    override fun getItemCount() = creditos.size
}

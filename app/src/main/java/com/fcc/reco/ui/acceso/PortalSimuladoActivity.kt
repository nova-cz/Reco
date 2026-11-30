package com.fcc.reco.ui.acceso

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.fcc.reco.R
import com.fcc.reco.data.DatosSimulados
import com.fcc.reco.databinding.ActivityPortalSimuladoBinding
import com.fcc.reco.domain.Campos
import com.fcc.reco.ui.comun.Dato
import com.fcc.reco.ui.comun.Formulario
import com.fcc.reco.ui.comun.ajustarPorBarrasDelSistema
import com.fcc.reco.ui.comun.edgeToEdgeClaro

/**
 * Plan B de la verificación: página de login institucional simulada.
 * Valida el dominio y regresa a Reco con el deep link `reco://verificado?correo=...`.
 * La contraseña no se lee ni se guarda. Con el login real esto es una Chrome Custom Tab.
 */
class PortalSimuladoActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        edgeToEdgeClaro()
        val b = ActivityPortalSimuladoBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.raiz.ajustarPorBarrasDelSistema()

        b.botonCerrar.setOnClickListener { finish() }
        val formulario = Formulario { b.botonEntrar.isEnabled = it }
        formulario.campo(b.campoCorreo, Dato.CORREO, Campos::correoInstitucional)
        formulario.campo(b.campoContrasena, Dato.CLAVE, Campos::clave)
        b.botonEntrar.setOnClickListener {
            val correo = b.campoCorreo.texto
            if (!formulario.valido) return@setOnClickListener
            val enlace = Uri.Builder().scheme("reco").authority("verificado")
                .appendQueryParameter("correo", correo.lowercase()).build()
            startActivity(
                Intent(Intent.ACTION_VIEW, enlace)
                    .setPackage(packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
            finish()
        }
    }
}

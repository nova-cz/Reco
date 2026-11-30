package com.fcc.reco.data

import android.content.Context
import com.fcc.reco.data.model.Sesion
import com.fcc.reco.domain.Frescura
import com.fcc.reco.domain.OpcionesEntrega
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.fcc.reco.BuildConfig
import com.fcc.reco.data.local.AlmacenJson
import com.fcc.reco.data.local.SesionLocal
import com.fcc.reco.data.model.EstadoPedido
import com.fcc.reco.data.model.Pedido
import com.fcc.reco.data.remote.Nube
import com.fcc.reco.data.remote.NubeDatos
import com.fcc.reco.data.repository.AnuncioRepository
import com.fcc.reco.data.repository.AnuncioRepositorySimulado
import com.fcc.reco.data.repository.AnuncioRepositorySupabase
import com.fcc.reco.data.repository.AuthRepository
import com.fcc.reco.data.repository.AuthRepositorySimulado
import com.fcc.reco.data.repository.AuthRepositorySupabase
import com.fcc.reco.data.repository.CalificacionRepository
import com.fcc.reco.data.repository.CalificacionRepositorySimulado
import com.fcc.reco.data.repository.CalificacionRepositorySupabase
import com.fcc.reco.data.repository.ChatRepository
import com.fcc.reco.data.repository.ChatRepositorySimulado
import com.fcc.reco.data.repository.ChatRepositorySupabase
import com.fcc.reco.data.repository.FavoritoRepository
import com.fcc.reco.data.repository.FavoritoRepositorySimulado
import com.fcc.reco.data.repository.FavoritoRepositorySupabase
import com.fcc.reco.data.repository.ModeracionRepository
import com.fcc.reco.data.repository.ModeracionRepositorySimulado
import com.fcc.reco.data.repository.ModeracionRepositorySupabase
import com.fcc.reco.data.repository.OpcionesCita
import com.fcc.reco.data.repository.PagoRepository
import com.fcc.reco.data.repository.PagoRepositorySimulado
import com.fcc.reco.data.repository.PedidoRepository
import com.fcc.reco.data.repository.PedidoRepositorySimulado
import com.fcc.reco.data.repository.PedidoRepositorySupabase
import com.fcc.reco.data.repository.PerfilRepository
import com.fcc.reco.data.repository.PerfilRepositorySimulado
import com.fcc.reco.data.repository.PerfilRepositorySupabase
import com.fcc.reco.data.repository.ProductoRepository
import com.fcc.reco.data.repository.ProductoRepositorySimulado
import com.fcc.reco.data.repository.ProductoRepositorySupabase
import com.fcc.reco.data.repository.ReporteRepository
import com.fcc.reco.data.repository.ReporteRepositorySimulado
import com.fcc.reco.data.repository.ReporteRepositorySupabase
import com.fcc.reco.data.repository.SesionNube
import com.fcc.reco.data.repository.VerificacionRepository
import com.fcc.reco.data.repository.VerificacionRepositorySimulado
import com.fcc.reco.data.repository.VerificacionRepositorySupabase
import com.fcc.reco.domain.ReglasModeracion
import io.github.jan.supabase.auth.auth

/**
 * Punto único de acceso a los repositorios (Singleton). Se inicia en RecoApp.
 * Según el switch de [Nube] usa las implementaciones simuladas (JSON local) o las de Supabase.
 * Con Supabase todo es real: cuenta, catálogo, favoritos, pedidos, reseñas y los anuncios del vendedor (los borradores
 * se guardan en el teléfono hasta enviarlos a revisión).
 */
object Repositorios {
    lateinit var auth: AuthRepository
        private set
    lateinit var verificacion: VerificacionRepository
        private set
    lateinit var perfil: PerfilRepository
        private set
    lateinit var pedidos: PedidoRepository
        private set
    lateinit var productos: ProductoRepository
        private set
    lateinit var anuncios: AnuncioRepository
        private set
    lateinit var favoritos: FavoritoRepository
        private set
    lateinit var pagos: PagoRepository
        private set
    lateinit var calificaciones: CalificacionRepository
        private set
    lateinit var reportes: ReporteRepository
        private set
    lateinit var moderacion: ModeracionRepository
        private set
    lateinit var chat: ChatRepository
        private set

    /** Verdadero si esta ejecución usa Supabase. */
    var usaNube: Boolean = false
        private set

    /** En modo Supabase, falso hasta que [precargar] termine; en modo simulado siempre es verdadero. */
    var listo: Boolean = true
        private set

    private val _version = MutableStateFlow(0)
    /** Cambia cada vez que se vuelven a leer los datos de Supabase; lo usan las pantallas que no observan un flujo. */
    val version: StateFlow<Int> = _version.asStateFlow()
    private val frescura = Frescura(intervaloMs = 3_000)
    private val turno = Mutex()

    private lateinit var local: SesionLocal
    private lateinit var anunciosJson: AlmacenJson
    private var nubeProductos: ProductoRepositorySupabase? = null
    private var nubePedidos: PedidoRepositorySupabase? = null
    private var nubeFavoritos: FavoritoRepositorySupabase? = null
    private var nubeCalificaciones: CalificacionRepositorySupabase? = null
    private var nubeDatos: NubeDatos? = null
    private var nubeAnuncios: AnuncioRepositorySupabase? = null
    private var nubeModeracion: ModeracionRepositorySupabase? = null
    private var sesionNube: SesionNube? = null

    fun iniciar(contexto: Context) {
        local = SesionLocal(contexto)
        usaNube = Nube.usarNube(contexto)
        pagos = PagoRepositorySimulado()
        anunciosJson = AlmacenJson(contexto, "anuncios")
        if (usaNube) iniciarNube(anunciosJson) else iniciarSimulado(contexto, anunciosJson)
    }

    private fun iniciarSimulado(contexto: Context, anunciosJson: AlmacenJson) {
        listo = true
        DatosSimulados.cargar(CatalogoAssets.leerCatalogo(contexto.assets.open(CatalogoAssets.CATALOGO).bufferedReader().use { it.readText() }))
        auth = AuthRepositorySimulado(local)
        verificacion = VerificacionRepositorySimulado(local)
        val misPedidos = PedidoRepositorySimulado(AlmacenJson(contexto, "pedidos"))
        pedidos = misPedidos
        val vendidos = {
            pedidos.pedidos.value.filter { it.estado != EstadoPedido.CANCELADO }.flatMap { it.productoIds }.toSet()
        }
        anuncios = AnuncioRepositorySimulado(anunciosJson, vendidos)
        productos = ProductoRepositorySimulado(vendidos, anuncios) { local.leer() }
        favoritos = FavoritoRepositorySimulado(AlmacenJson(contexto, "favoritos"))
        val misAnuncios = anuncios
        val misReportes = ReporteRepositorySimulado(AlmacenJson(contexto, "reportes"), { local.leer()?.correo }, misAnuncios::ocultarPorReportes)
        reportes = misReportes
        val miChat = ChatRepositorySimulado(AlmacenJson(contexto, "mensajes"), misPedidos, ::opcionesDeCita)
        chat = miChat
        moderacion = ModeracionRepositorySimulado(
            ReglasModeracion.moderaEnDemo(BuildConfig.DEBUG), misAnuncios, misReportes, misPedidos, miChat
        ) { productos.obtenerPorId(it)?.titulo.orEmpty() }
        val misCalificaciones = CalificacionRepositorySimulado(AlmacenJson(contexto, "calificaciones"), pedidos) { productos.obtenerPorId(it)?.titulo.orEmpty() }
        calificaciones = misCalificaciones
        perfil = PerfilRepositorySimulado(local) { antes, ahora ->
            misCalificaciones.renombrarVendedor(misPedidos.renombrarVentas(antes, ahora), ahora)
        }
    }

    private fun iniciarNube(anunciosJson: AlmacenJson) {
        listo = false
        val datos = NubeDatos()
        val sesion = SesionNube(local, datos)
        val prod = ProductoRepositorySupabase(datos)
        val ped = PedidoRepositorySupabase(datos, prod)
        val fav = FavoritoRepositorySupabase(datos, prod)
        val cal = CalificacionRepositorySupabase(datos, ped)
        nubeDatos = datos; sesionNube = sesion
        nubeProductos = prod; nubePedidos = ped; nubeFavoritos = fav; nubeCalificaciones = cal
        auth = AuthRepositorySupabase(local, sesion)
        verificacion = VerificacionRepositorySupabase(sesion)
        perfil = PerfilRepositorySupabase(local, sesion, datos) {
            // El nombre y los puntos salen en el catálogo y en Mis ventas: se vuelven a leer.
            datos.cargarReferencias()
            prod.refrescar()
            runCatching { nubeAnuncios?.refrescar() }
        }
        productos = prod; pedidos = ped; favoritos = fav; calificaciones = cal
        val anun = AnuncioRepositorySupabase(AnuncioRepositorySimulado(anunciosJson) { emptySet() }, datos, local)
        nubeAnuncios = anun; anuncios = anun
        reportes = ReporteRepositorySupabase(datos) {
            prod.refrescar()
        }
        val mod = ModeracionRepositorySupabase(datos) {
            // Lo aprobado entra al catálogo y a "Mis ventas" sin reiniciar.
            prod.refrescar()
            anun.refrescar()
        }
        nubeModeracion = mod
        moderacion = mod
        chat = ChatRepositorySupabase(datos)
    }

    /** Puntos y horarios a los que se puede mover la cita de un pedido: los del vendedor (o todos si no eligió). */
    fun opcionesDeCita(pedido: Pedido): OpcionesCita {
        // En una venta propia mandan mis datos actuales; en una compra, los del vendedor en el catálogo.
        val vendedor = if (pedido.comprador.isNotEmpty() && !usaNube) local.leer()?.comoVendedor() ?: pedido.vendedor
        else productos.buscarVendedor(pedido.vendedor.nombre) ?: pedido.vendedor
        return OpcionesCita(
            OpcionesEntrega.puntos(DatosSimulados.puntosEntrega, vendedor.puntos).map { it.nombre },
            OpcionesEntrega.horarios(vendedor.horarios, DatosSimulados.horariosEntrega)
        )
    }

    /**
     * Carga desde Supabase todo lo que las pantallas leen de forma síncrona (catálogo, pedidos, favoritos, reseñas) y
     * deja la sesión local al día. Devuelve falso si no hay sesión de Supabase (hay que iniciar sesión otra vez).
     */
    suspend fun precargar(): Boolean {
        if (!usaNube) return true
        val prod = nubeProductos ?: return true
        Nube.cliente.auth.awaitInitialization()
        if (Nube.cliente.auth.currentSessionOrNull() == null) return false
        nubeDatos!!.cargarReferencias()
        sesionNube!!.refrescar()
        prod.refrescar()
        nubePedidos!!.refrescar()
        nubeFavoritos!!.cargar()
        runCatching { nubeAnuncios!!.refrescar() }
        nubeModeracion?.cargarPermiso()
        runCatching { nubeCalificaciones!!.cargar() }
        listo = true
        frescura.leido(System.currentTimeMillis())
        return true
    }

    /**
     * Vuelve a leer lo que pudo cambiar desde otra cuenta (pedidos, catálogo, anuncios, reseñas) sin reiniciar la app.
     * Lo llama MainActivity al cambiar de pantalla y al volver a la app. Cada lectura falla por separado: sin red se
     * conserva lo que ya había.
     */
    suspend fun sincronizar() {
        if (!usaNube || !listo) return
        turno.withLock {
            if (!frescura.hayQueLeer(System.currentTimeMillis())) return
            if (Nube.cliente.auth.currentSessionOrNull() == null) return
            // Si la app guarda algo mientras se lee, lo leído puede venir atrasado: se espera y se lee otra vez.
            for (intento in 1..2) {
                Nube.escrituras.esperar()
                val marca = Nube.escrituras.marca
                leerDeNuevo()
                if (Nube.escrituras.marca == marca) break
            }
            frescura.leido(System.currentTimeMillis())
            _version.value++
        }
    }

    private suspend fun leerDeNuevo() {
        runCatching { nubeDatos!!.cargarReferencias() }
        runCatching { sesionNube!!.refrescar() }
        runCatching { nubeProductos!!.refrescar() }
        runCatching { nubePedidos!!.refrescar() }
        runCatching { nubeFavoritos!!.cargar() }
        runCatching { nubeAnuncios!!.refrescar() }
        runCatching { nubeCalificaciones!!.cargar() }
        nubeModeracion?.cargarPermiso()
    }

    /** Relee el perfil propio (por ejemplo, para saber si ya quedó verificado). Null si no hay sesión de Supabase. */
    suspend fun refrescarSesion(): Sesion? {
        if (!usaNube) return null
        Nube.cliente.auth.awaitInitialization()
        if (Nube.cliente.auth.currentSessionOrNull() == null) return null
        return runCatching { sesionNube!!.refrescar() }.getOrNull()
    }

    /** Cierra la sesión (y la de Supabase) y deja listo el estado para entrar con otra cuenta. */
    fun cerrarSesion() {
        auth.cerrarSesion()
        frescura.olvidar()
        // Con Supabase se crean repositorios nuevos: así la siguiente cuenta no ve mensajes, pedidos ni la revisión
        // que quedaron en memoria.
        if (usaNube) iniciarNube(anunciosJson)
    }
}

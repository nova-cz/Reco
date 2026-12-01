# Reco · Contexto del proyecto (diseño v2)

App Android de compraventa de electrónica usada **entre estudiantes universitarios verificados**, con pago retenido, revisión de calidad y entrega en el campus. Proyecto final de Desarrollo de Aplicaciones Móviles, BUAP, Otoño 2026. Profesor: Abraham Sánchez López. Autor: Miguel Angel Cruz Reyes.

La fuente completa es el documento ERS (IEEE 830). Este archivo resume el estado real del proyecto al 30 de noviembre de 2026.

## Enlaces

- ERS IEEE 830: https://claude.ai/artifact/K8hGNr9fTTz7ATs7H8Una5
- Figma: https://www.figma.com/design/3dFv6cBGuMqbBVZS0wD9YL, sección **"Reco v2 (simplificada)"** (nodo `48:277`). Es la referencia vigente; la página `ReCampus` es el diseño v1 (descartado).
- Repo: `github.com/nova-cz/Reco` (rama `main`). Paquete `com.fcc.reco`, minSdk 26, targetSdk 37.
- Supabase: proyecto `reco`, ref `otkbruduudshhnoagadi`, https://otkbruduudshhnoagadi.supabase.co

## Entregas

| Entrega | Fechas | Estado |
| --- | --- | --- |
| 1a · Auditoría de apps similares | 11 y 13 nov | Lista (Apéndice A del ERS) |
| 2a · Mapas mentales y bocetos | 18 y 20 nov | Mapas en Figma |
| 3a · Primer avance de programación | 23 y 24 nov | Acceso, compra y cuenta funcionando; con Supabase real o con datos simulados |
| Final | Calendario DAE | ERS completa y app |

## Concepto

- **Reco**. Mascota: camaleón con lentes. Logo verde azulado.
- Ninguna app similar junta las cinco cosas: solo estudiantes verificados, pago retenido, revisión de calidad, entrega en un punto del campus y solo electrónica.
- Categorías: Laptops, Celulares, Tablets, Audio, Gaming, Calculadoras. Los accesorios se muestran dentro de Audio.

## Diseño v2: reglas

- **Sin modos**: una sola cuenta y una sola `MainActivity` con `nav_main`.
- **Compra directa** de un equipo, sin carrito.
- Barra inferior **Inicio · Favoritos · Compras · Cuenta** más el botón **Vender** aparte (abre "Vende en Reco" si aún no eres vendedor, o "Mis ventas" si ya lo eres).
- **Preguntas rápidas** en Detalle (¿dónde entregas?, ¿horario?, ¿aceptas tarjeta?). Antes de comprar no hay chat; después, mensajes solo para coordinar la entrega.
- **Comentario obligatorio** al calificar con 3 estrellas o menos (en la app y en la base de datos).
- **Publicar en 3 pasos** (Tu equipo, Fotos, Precio) con "Enviar a revisión".
- Botones principales con degradado `#0E9AA7 → #1FA463`.

Las 18 pantallas en 5 flujos: **Entrar** (Bienvenida, Iniciar sesión, Verificar estudiante), **Comprar** (Inicio, Resultados, Detalle, Comprar, Favoritos), **Mis compras** (Mis compras, Detalle de pedido, Calificar), **Vender** (Vende en Reco, Mis ventas, Publicar 1, 2 y 3) y **Cuenta** (Cuenta, Perfil del vendedor).

## Verificación de estudiante

Sin verificación no se puede comprar ni vender (`crear_pedido` y `activar_vendedor` lo exigen). Quien decide es el servidor, con `verificar_estudiante()`: exige una sesión abierta con un **código** (`amr` otp del JWT) y que el correo de la cuenta, ya confirmado, sea de un dominio de `dominios_permitidos` (hoy `alumno.buap.mx`; para otra universidad se inserta una fila; sin políticas RLS).

**Decisiones del 30 de noviembre**: verificación real con **código al correo institucional + SMTP de Gmail**; **sin Microsoft/Azure** (queda a futuro) y **Google apagado**.

- **Registro** (Supabase): correo y contraseña → código de 6 dígitos (`CodigoFragment`) → se confirma, se guarda la contraseña y, si el correo es institucional, queda verificada sin pedir otro código.
- **Verificar estudiante**: manda el código **solo al correo de la cuenta abierta** (`createUser = false`). Si la cuenta usa otro correo, ofrece salir y crear una con el correo BUAP. Sin `SMTP_ACTIVO` dice "disponible pronto".
- **¿Olvidaste tu contraseña?**: código al correo → `NuevaClaveFragment` (dos veces) → cierra las demás sesiones.
- **Seguridad**: la base borra la contraseña escrita antes de confirmar el correo (trigger `reco_clave_sin_confirmar` en `auth.users`), para que quien registre un correo ajeno no conserve acceso. La app guarda la sesión local solo después de poner la contraseña y descarta sesiones a medias al abrir.
- **Datos simulados** (la demo): sigue el **portal simulado** (`PortalSimuladoActivity`, `reco://verificado`), que valida `^[a-z0-9]+(\.[a-z0-9]+)*@alumno\.buap\.mx$`.
- **A futuro, Microsoft**: el código quedó en `data/repository/MicrosoftAFuturo.kt` (con los pasos para retomarlo); el servidor aún acepta la identidad `azure` y existe la columna `azure_tenant_id`. No hay botón ni flujo.

**Nombre**: sale del correo, solo letras, nombre y primer apellido (`ValidadorAcceso.nombreDesdeCorreo`); en `@alumno.buap.mx` se quitan las 2 letras del segundo apellido (`miguel.cruzre` es "Miguel Cruz"). Con solo matrícula queda "Estudiante" hasta que se edite en Mis datos.

## Correo (SMTP) — activo desde el 30 de noviembre

Para activarlo en otro proyecto o cambiar de cuenta:

1. Cuenta de Google con verificación en 2 pasos → crear una **contraseña de aplicación** (16 letras).
2. En `supabase/.env.local` (ignorado por git): `SMTP_USER=...@gmail.com` (la **misma** cuenta que creó la contraseña; si no, Gmail responde `535 BadCredentials`) y `SMTP_PASS=...`.
3. `python3 scripts/activar_correo.py`: pone en `config.toml` la confirmación de correo, el SMTP (`smtp.gmail.com:465`), el límite de 30 correos por hora y las plantillas (`supabase/templates/`), hace `config push` y agrega `SMTP_ACTIVO=true` a `local.properties`.
4. Recompilar y probar un registro real.

Los códigos son de 6 dígitos. La app distingue la espera de un minuto entre códigos (el anterior sigue sirviendo) del límite por hora (no se envió nada).

## Validación de campos

- Reglas en `domain/Campos.kt` (con pruebas) y `ValidadorPublicacion` (IMEI/serie, precio). La UI usa `ui/comun/Formulario.kt`: error bajo cada campo y botón deshabilitado mientras haya errores.
- Datos cortos sin espacios al inicio, final o dobles; nombre solo letras y espacios (2+ palabras, hasta 60); apodo 2–24 (letras, números, espacio, `_ . -`); acerca de ≤160; teléfono 10 dígitos; CLABE 18; contraseña 6–72; descripción 20–500; comentario 5–200 (obligatorio con ≤3 estrellas); reporte 10–500 y motivo de rechazo 5–200 sin comillas, emojis ni signos raros; mensajes 1–300. Los textos libres se guardan recortados.
- El servidor aplica lo mismo a los clientes (migraciones `validacion_campos` y `validacion_nulos`).
- Hojas con campos: contenido desplazable y botón fuera; abrir con `expandirHoja()` (no agregar margen del teclado: se cuenta doble).

## Activar Google

**Apagado por decisión** (`GOOGLE_ACTIVO` en falso). Los pasos quedan para después.

Usa el login OAuth en el navegador (regresa por `reco://auth`), no Credential Manager: basta un cliente OAuth **web**, sin SHA-1.

1. Google Cloud Console → crea o elige un proyecto → "Google Auth Platform": nombre Reco, correo de soporte, público **Externo**; en "Audience" publica la app o agrega tus correos como usuarios de prueba. Permisos: `openid`, `email`, `profile`.
2. "Clients" → crear cliente **Web application** con el URI de redirección `https://otkbruduudshhnoagadi.supabase.co/auth/v1/callback`. Copia Client ID y Client secret.
3. Supabase → Authentication → Sign In / Providers → Google: actívalo y pega ambos. En Authentication → URL Configuration agrega `reco://auth` a Redirect URLs.
4. En `local.properties`: `GOOGLE_ACTIVO=true` y recompila.

**Antes de activarlo** (seguridad): primero registra en la app las cuentas que importan (la del moderador) para que nadie pueda registrar su correo antes; para usuarios reales, activa la confirmación de correo (necesita SMTP propio) y borra las cuentas con contraseña que nunca confirmaron. El login usa PKCE.

Quien entre con Google usando el correo de una cuenta que ya existe queda como el **mismo usuario** (Supabase liga identidades por correo verificado), así que conserva moderador, pedidos y anuncios. Ojo: con la confirmación de correo desactivada, alguien podría registrarse antes con un correo ajeno y luego compartir la cuenta con el dueño cuando este entre con Google; para producción hay que confirmar correos.

**Foto de perfil** (`perfiles.avatar_url`): triggers copian la de Google (`avatar_url` o `picture`, solo de `googleusercontent.com`) al crear el perfil o al ligar Google; se cambia o quita en Cuenta → Mis datos (sube a `fotos/<uid>/perfil/`) y después Google ya no la pisa (`avatar_elegido`).

## Datos: simulados o Supabase (switch)

`data/Repositorios.kt` elige las implementaciones al iniciar la app:

- **Simulados** (JSON internos en `filesDir`): **es el modo por defecto** (la demo). No necesita red ni llaves. El catálogo (48 equipos, 90 fotos y 4 vendedores) viaja en `app/src/main/assets/catalogo/`, lo genera `scripts/seed_catalogo.py` y lo lee `data/CatalogoAssets.kt`; sus ids van de 101 en adelante y los anuncios del usuario desde 1000.
- **Supabase**: cuenta y perfil, verificación, catálogo con fotos, favoritos, pedidos, reseñas y los anuncios del vendedor. Se activa con el switch de debug y requiere las llaves en `local.properties`.
- **Switch de debug**: en la Bienvenida, solo en builds debug, el texto "DEBUG · Datos: ..." alterna entre ambos y cierra la sesión. La elección se recuerda; una instalación limpia arranca en simulados.
- **Anuncios del vendedor** (Mis ventas, Publicar): con Supabase se leen y escriben en `productos` y `fotos`. Los **borradores** se quedan en el teléfono (JSON local, con rutas de archivo); al **enviar a revisión** se suben las fotos a Storage en `fotos/<vendedor_id>/<anuncio_id>/<n>.jpg` y se crea el anuncio (`AnuncioRepositorySupabase`). Corregir un rechazado actualiza el mismo anuncio y reemplaza sus fotos. Mis ventas muestra los estados En revisión, Publicado, Rechazado y Vendido. Con datos simulados todo sigue como antes (JSON local, botones de moderación en debug).
- **Publicar 2 · Fotos**: de 2 a 8 fotos desde la galería (Photo Picker) o la cámara; ◀ ▶ reordenan, ★ marca la portada (la primera) y cada foto se reduce a máx. 1280 px en JPG antes de subirla. La cámara usa un `FileProvider` y no pide permisos.
- **Fotos en pantalla** (`ui/comun/FotoExt.kt`): llenan el recuadro recortando al centro, salvo que su proporción sea muy distinta (calculadoras o celulares verticales): entonces se ven completas.
- **Descripción** del Detalle: la que escribió el vendedor más "Incluye ..."; los anuncios sin descripción usan el texto según el grado.
- **Créditos de fotos**: Cuenta → Ayuda y reglas → "Créditos de fotos" (autor, licencia y enlace al original; lee `assets/catalogo/creditos.json`).
- **Preguntas rápidas** del Detalle: con Supabase usan las respuestas del vendedor (`donde_entregas`, `horario`, `acepta_tarjeta`, que se llenan al unirse como vendedor); sin esos datos, o con datos simulados, usan la plantilla.

Las pantallas leen los repositorios de forma síncrona, así que en modo Supabase se **precargan** antes de abrir la app (`Repositorios.precargar()`, desde `AccesoViewModel`/`AccesoActivity`). Los ids son `Int` en la app y UUID en Supabase: `data/remote/IdMapa.kt` los traduce. Favoritos, confirmar entrega y calificar se actualizan en pantalla al instante y se guardan en segundo plano. Además, `MainActivity` llama `Repositorios.sincronizar()` al cambiar de pantalla y al volver a la app (máximo cada 3 s): relee pedidos, catálogo, anuncios, favoritos, reseñas y perfil, espera las escrituras pendientes (`data/remote/Escrituras.kt`) y avisa con `Repositorios.version`. Una pantalla nueva que lea datos sin observar un flujo debe observar `version`.

### Archivos clave

```
app/src/main/java/com/fcc/reco/data/
  Repositorios.kt            # elige simulado o Supabase; precargar()
  remote/                    # Nube (cliente, switch), NubeDatos, IdMapa, Dto
  repository/*Supabase.kt    # implementaciones reales (Producto, Pedido, Favorito, Calificacion, Cuenta)
  repository/*Simulado       # implementaciones locales
supabase/
  config.toml                # solo declara lo que se empuja (confirmación de correo, SMTP y plantillas)
  migrations/                # esquema (init), seguridad del IMEI y vista resenas_publicas
  seed.sql                   # generado por scripts/seed_catalogo.py
scripts/
  catalogo/                  # productos.json (fichas y fotos elegidas) y <categoria>/<slug>/ con fotos y creditos.json
  descargar_fotos.py         # baja de Wikimedia Commons las fotos elegidas (commons.py filtra licencias)
  seed_catalogo.py           # genera seed.sql y los assets de la app, y sube las fotos a Storage
  seed_base.sql              # catálogos base (universidad, puntos, modelos, IMEI bloqueados)
  probar_sql.py              # corre supabase/pruebas/*.sql dentro de una transacción que se revierte
```

### Llaves (`local.properties`, no se sube a git)

`SUPABASE_URL`, `SUPABASE_ANON_KEY` (llegan a la app por `buildConfigField`), `SUPABASE_SERVICE_ROLE_KEY` y `SUPABASE_DB_PASSWORD` (solo para scripts y la CLI; **nunca** van en la app).

## Backend (Supabase)

- Se cambia con migraciones: `supabase migration new <nombre>` y `supabase db push --remote`. La CLI ya está enlazada (`supabase link`).
- **Catálogo de prueba**: 48 equipos (8 por categoría) que sí venden los estudiantes, repartidos entre 4 vendedores ficticios de la BUAP (correos `@example.invalid`, bloqueados hasta 2999: con `'infinity'` Supabase Auth fallaba al listar usuarios), cada uno con su punto de CU. Para cambiarlo: edita `scripts/catalogo/productos.json`, corre `python3 scripts/descargar_fotos.py`, luego `python3 scripts/seed_catalogo.py` (genera también `CatalogoModelos.kt`, los 48 modelos de Publicar) y aplica con `supabase db query --remote -f supabase/seed.sql` (pide `--yes` si no puede preguntar). `db push --include-seed` **no** sirve para cambios: solo actualiza el hash del seed. Se puede repetir sin duplicar y no revive anuncios vendidos o pausados. El seed retira el catálogo viejo de DummyJSON (`scripts/catalogo/retirados_dummyjson.json`).
- **Fotos del catálogo**: solo Wikimedia Commons con CC0, CC BY, CC BY-SA o dominio público, cada una con su crédito; nada de Amazon, Mercado Libre ni Facebook. Los equipos con `generica: true` usan una foto del mismo tipo de equipo, no del modelo exacto.
- **Fotos propias**: pon carpetas en `scripts/fotos_extra/<categoria>/<Marca Modelo>/` (ver su README); `seed_catalogo.py` las comprime, las sube y las agrega como anuncios publicados (solo en Supabase).
- **Ojo con la CLI**: `supabase migration new` se cuelga si se encadena con tuberías; córrelo solo, con `</dev/null`, y escribe el archivo aparte. `supabase db query` y `db push` se corren desde la carpeta del repo.
- **Precios** de prueba: de usado en MXN, puestos a mano en `productos.json` (siempre entre 30 % y 100 % de la referencia).
- **Tablas**: universidades, dominios_permitidos, puntos_entrega, modelos, imei_bloqueados, perfiles, productos, fotos (con `es_portada`), favoritos, reportes, pedidos (un pedido = un equipo), calificaciones. No hay carrito. La vista `anuncio_fotos` (anuncio_id, url, orden, es_portada) es otro nombre para `fotos`, con las mismas reglas RLS.
- **Perfiles de vendedor**: `apodo`, `acerca_de` y las respuestas rápidas `donde_entregas`, `horario`, `acepta_tarjeta`. Los demás ven solo la vista `perfiles_publicos` (sin teléfono ni CLABE).
- **Funciones** (las llama la app con la sesión del usuario): `verificar_estudiante()`, `activar_vendedor(...)`, `crear_pedido(p_producto, p_punto, p_horario)`, `marcar_entregado(p_pedido)`, `confirmar_entrega(p_pedido)`, `obtener_mi_imei(p_producto)`. El monto y la comisión (13.6 % + $8) los calcula el servidor.
- **IMEI**: la columna `imei` solo la lee su dueño (con `obtener_mi_imei`); los demás ven `imei_ultimos4`. Por eso las consultas a `productos` deben listar columnas, no usar `select=*`.
- **Storage (bucket público `fotos`)**: las fotos se ven por URL pública, pero el bucket **no se puede listar**; solo el dueño de la carpeta `<uid>/` puede leer (lo que pide un upsert), subir, reemplazar y borrar.
- **Fotos de un anuncio**: la URL debe empezar con el origen de Storage de este proyecto (fijo en la migración `url_fotos_anclada`; hay que actualizarlo si el proyecto cambia) y la carpeta de su vendedor, sin `..`, `?`, `#` ni `%`; una foto no se puede mover a otro anuncio (la app las borra y las vuelve a insertar); y cambiar las fotos de un anuncio publicado, pausado o reservado lo regresa a `en_revision` (triggers `fotos_validar_url` y `fotos_revision`, que miran el rol del JWT con `es_cliente_jwt()`).
- **IMEI bloqueado**: además de la app, lo rechaza un trigger del servidor (`imei_bloqueados`).
- **Anónimo (anon key)**: puede leer solo anuncios publicados, sus fotos, modelos y puntos de entrega. Todo lo demás exige sesión.
- **Reseñas**: la vista `resenas_publicas` expone quién calificó, a quién y qué equipo.
- **Auth**: correo y contraseña con confirmación de correo; códigos de 6 dígitos (confirmar cuenta, verificar, recuperar). `reco://auth` queda para Google (preparado, apagado: el botón solo sale con Supabase y `GOOGLE_ACTIVO=true`). "¿Olvidaste tu contraseña?" solo con Supabase y `SMTP_ACTIVO=true`.

## Reglas de publicación

1. Solo electrónica que encienda y funcione. Prohibido: bloqueo de iCloud o Google, IMEI reportado, réplicas, baterías infladas, equipos para piezas.
2. Celulares y tablets llevan IMEI de 15 dígitos con Luhn; el resto, número de serie. No puede estar bloqueado ni repetido en otro anuncio vivo. Al comprador solo se le muestran los últimos 4 dígitos.
3. De 2 a 8 fotos reales y una descripción de 20 a 500 caracteres (paso 3), visible en Detalle.
4. Precio entre 30 % y 100 % del precio de referencia del modelo; fuera de ese rango **no se puede enviar** (app y servidor).
5. Grados: A Excelente, B Muy bueno, C Bueno.
6. Máximo 3 anuncios activos por vendedor (la carga inicial de prueba lo salta).
7. Con 3 reportes el anuncio vuelve a revisión; con 3 rechazos la cuenta se suspende.

Estados del anuncio: Borrador, En revisión, Publicado, Rechazado, Reservado, Vendido, Pausado.

## Cuenta, reportes y moderación

- **Cuenta**: Mis datos (nombre, carrera, teléfono) y, para vendedores, Puntos de entrega (puntos, días y hasta 3 horas; `perfiles.puntos_entrega_ids` y `horarios_entrega`, que `crear_pedido` exige) y Datos de cobro (CLABE de 18 dígitos).
- **Reportes** (`reportes`, desde Detalle de pedido y Perfil del vendedor): solo cuentas verificadas. Con 3 pendientes de personas distintas el anuncio publicado vuelve a revisión; uno pausado va a revisión al reactivarlo. El límite de 3 anuncios solo aplica a acciones del propio vendedor.
- **Moderación**: tabla `moderadores`, `es_moderador()` y `moderar_anuncio(...)`; Cuenta → Revisión. Aprobar certifica si el vendedor lo pidió. En la demo, Revisión aparece en builds debug.
- **Pruebas de la base**: `python3 scripts/probar_sql.py` (crea datos y revierte todo; con `--con <migración>` prueba antes de aplicarla).

## Mensajes de la entrega

- Tabla `mensajes` (solo texto, 1 a 300 caracteres), una conversación por pedido. La leen sus dos partes (RLS); se escribe solo con `enviar_mensaje`, `proponer_cambio` y `aceptar_cambio`.
- Abierta hasta que el pedido queda `liberado` o `cancelado`; después, solo lectura.
- Cambiar la cita: solo antes de la entrega, entre los puntos y horarios del vendedor; la acepta la otra persona y actualiza `pedidos.punto_id` y `horario`.
- Entradas: Detalle de pedido (comprador) y Mis ventas (vendedor). Realtime en la publicación `supabase_realtime`; además se recarga al abrir y al volver.
- "Reportar" crea un reporte con `conversacion = true`; los moderadores la ven en Revisión (`conversaciones_reportadas`, `revisar_conversacion`) y solo mientras el reporte esté pendiente. Quien modera no cierra los reportes contra sí (ni de sus pedidos ni de sus anuncios, aunque sí puede aprobar un anuncio propio sin reportes); no ve las conversaciones ni los reportes dirigidos a su persona, y ve cada mensaje en su propia burbuja. Al cerrar sesión con Supabase se crean repositorios nuevos para no dejar datos de la cuenta anterior en memoria.
- En la demo se guarda en el teléfono; en debug hay un botón "Que responda la otra persona".

## Pedidos y pago

- **Pago solo digital simulado** (sin efectivo ni Stripe): se acepta únicamente la tarjeta de prueba 4242 4242 4242 4242.
- Estados: pagado_retenido → entregado (lo marca el vendedor) → liberado (lo confirma el comprador, que luego califica). También en_reclamo y cancelado.
- Cada equipo es pieza única: al comprarse sale del catálogo y en Mis ventas queda **Vendido** (trigger `validar_pedido`; prueba `supabase/pruebas/compra.sql`).
- Comisión **13.6 % + $8 MXN** por pedido (`domain/Comision.kt` y `calcular_comision` en la base).
- Puntos de entrega: las 14 facultades de Ciudad Universitaria y el Complejo Cultural Universitario (CCU); nombres de buap.mx/content/unidades-académicas, ubicación según el sitio de cada unidad. Horario 10:00 a 18:00. La lista vive en `DatosSimulados.puntosEntrega`, `scripts/seed_base.sql` y `seed_catalogo.py`.

## Stack y convenciones

- Kotlin, XML con Fragments, MVVM con repositorios (interfaces con implementación `...Simulado` y `...Supabase`), Navigation Component, StateFlow y corrutinas.
- supabase-kt (Auth con PKCE, Postgrest, Storage, Realtime) con Ktor OkHttp, kotlinx.serialization y Coil para las fotos por URL.
- Interfaz y textos en español de México; nombres de clases y métodos en español. Textos en `strings.xml`.
- Un ViewModel por pantalla o flujo; eventos de una sola vez por `Channel`; los fragments recolectan con `repeatOnLifecycle(STARTED)`.
- Tema siempre claro, app bloqueada en vertical, fuente Inter, íconos Lucide como vector drawables.
- Compilar y probar: `./gradlew assembleDebug testDebugUnitTest`.
- Commits en español, a nombre de Miguel Angel Cruz Reyes, **sin** `Co-Authored-By` ni menciones a Claude. No hacer `git push` salvo que Miguel lo pida. `.idea/` y `local.properties` no se suben.
- Ningún secreto en el repositorio.

## Pendientes

1. **Correo**: el registro con código real funcionó (30 de noviembre). Falta probar con correos reales la recuperación de contraseña y "Verificar estudiante".
2. **Moderador en Supabase**: la cuenta del autor (correo BUAP) ya existe y está verificada, pero no es moderadora. Para serlo:
   `supabase db query --remote "update perfiles set verificado = true, universidad_id = (select id from universidades limit 1) where id = (select id from auth.users where email = '<correo>'); insert into moderadores (usuario_id) select id from auth.users where email = '<correo>' on conflict do nothing;"`
3. **Moderación**: la aprobación no está atada al contenido revisado (se puede editar mientras está En revisión) y quien modera puede aprobar un anuncio propio sin reportes.
4. En Supabase, la reputación del perfil propio y las reseñas de un perfil se buscan por nombre corto: dos personas con el mismo nombre se mezclarían.
5. **Borradores en Supabase**: solo viven en el teléfono hasta enviar a revisión.
6. Chat: sin notificaciones ni indicador de mensajes sin leer.
7. Fotos: 11 equipos del catálogo tienen una sola foto exacta y 7 una genérica (`generica: true`). Especificaciones y precios sin cotejar con fuentes.
8. Confirmar en campo las ubicaciones de los puntos de entrega dentro de CU.
9. A futuro: Microsoft (`MicrosoftAFuturo.kt`) y Google.

## Fuera de alcance

Chat libre fuera de un pedido (los mensajes solo existen dentro de un pedido), fotos o archivos en los mensajes, ofertas, pasarela de pago real, consulta real de IMEI, notificaciones, meses sin intereses y recompra al terminar la carrera.

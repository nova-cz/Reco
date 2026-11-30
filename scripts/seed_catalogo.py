#!/usr/bin/env python3
"""Catálogo de prueba de Reco: los equipos que más venden los estudiantes, con fotos de Wikimedia Commons.

Lee scripts/catalogo/productos.json y las fotos de scripts/catalogo/<categoria>/<slug>/ (las baja
descargar_fotos.py) y genera:
  1. supabase/seed.sql                catálogos base + 4 vendedores ficticios de la BUAP + anuncios publicados
  2. app/src/main/assets/catalogo/    la demo sin internet (catalogo.json, creditos.json y fotos de máx. 800 px)
     y data/CatalogoModelos.kt (los modelos que ofrece Publicar)
  3. las fotos en el bucket público "fotos" de Supabase Storage (con SUPABASE_URL y SUPABASE_SERVICE_ROLE_KEY de
     local.properties)

Uso (desde la raíz del repo):
    python3 scripts/seed_catalogo.py              # genera todo y sube las fotos
    python3 scripts/seed_catalogo.py --sin-subir  # genera SQL y assets sin tocar Supabase

Es repetible: los ids se derivan con uuid5 y el SQL actualiza lo que ya existe sin duplicar. No revive un anuncio
vendido o pausado. El SQL se aplica con:  supabase db query --remote -f supabase/seed.sql
"""
import hashlib
import json
import shutil
import sys
import urllib.error
import urllib.request
import uuid
from pathlib import Path

from PIL import Image, ImageOps

RAIZ = Path(__file__).resolve().parent.parent
CATALOGO = RAIZ / "scripts" / "catalogo"
ASSETS = RAIZ / "app" / "src" / "main" / "assets" / "catalogo"
MODELOS_KT = RAIZ / "app" / "src" / "main" / "java" / "com" / "fcc" / "reco" / "data" / "CatalogoModelos.kt"
PRIMER_ID = 101        # ids de la demo sin internet (el catálogo viejo usaba 1-30; los anuncios del usuario desde 1000)
LADO_APP, CALIDAD_APP = 800, 80
ESPACIO = uuid.UUID("5ec0a11c-0000-4000-8000-000000000001")  # espacio de nombres para uuid5
ORDEN_CATEGORIA = ["laptops", "celulares", "tablets", "audio", "gaming", "calculadoras"]

PUNTOS = {
    "Facultad de Administración": "Ciudad Universitaria · edificio ADM1",
    "Facultad de Arquitectura": "Ciudad Universitaria · Blvd. Valsequillo",
    "Facultad de Ciencias Biológicas": "Ciudad Universitaria · edificio 112-A",
    "Facultad de Ciencias de la Computación": "Ciudad Universitaria · Av. San Claudio y 14 Sur",
    "Facultad de Ciencias de la Electrónica": "Ciudad Universitaria · edificio FCE1",
    "Facultad de Ciencias Físico Matemáticas": "Ciudad Universitaria · edificio FM1",
    "Facultad de Ciencias Políticas y Sociales": "Ciudad Universitaria · Av. San Claudio y 22 Sur",
    "Facultad de Ciencias Químicas": "Ciudad Universitaria · edificio FCQ1",
    "Facultad de Contaduría Pública": "Ciudad Universitaria · Blvd. Valsequillo",
    "Facultad de Cultura Física": "Ciudad Universitaria · edificio 1FCF3",
    "Facultad de Derecho": "Ciudad Universitaria · edificio DER3",
    "Facultad de Economía": "Ciudad Universitaria · Calle de la Academia",
    "Facultad de Ingeniería": "Ciudad Universitaria · edificio ING4",
    "Facultad de Ingeniería Química": "Ciudad Universitaria · edificio 106H",
    "Complejo Cultural Universitario (CCU)": "Vía Atlixcáyotl 2299",
}
VENDEDORES = [
    # nombre, apodo, carrera, semestre, punto, acerca_de, donde, horario, tarjeta, reputación, ventas
    ("Valeria Mendoza Ortiz", "Vale Tech", "Ing. en Ciencias de la Computación", 7, "Facultad de Ciencias de la Computación",
     "Vendo mis equipos cuando me actualizo. Todo probado y con factura.", "En la Facultad de Computación o en la Facultad de Ingeniería",
     "Lun a Vie, 10:00 a 16:00", False, 4.8, 12),
    ("Diego Hernández Cruz", "DiegoGadgets", "Ing. en Tecnologías de la Información", 6, "Facultad de Ciencias de la Electrónica",
     "Estudiante de TI. Si necesitas algo, pregúntame antes de comprar.", "En la Facultad de Electrónica o en la Facultad de Ciencias Químicas",
     "Mar y Jue, 12:00 a 18:00", True, 4.5, 8),
    ("Ximena Rojas Salazar", "Xime", "Ing. Mecatrónica", 8, "Facultad de Ingeniería",
     "Cuido mis cosas como nuevas. Entrego rápido.", "En la Facultad de Ingeniería o en la Facultad de Arquitectura",
     "Lun, Mié y Vie, 11:00 a 15:00", False, 5.0, 5),
    ("Andrés Pérez Luna", "Andy_Retro", "Lic. en Diseño Digital", 5, "Facultad de Derecho",
     "Coleccionista de cacharros. Precios negociables en persona.", "En la Facultad de Derecho o en el CCU",
     "Lun a Jue, 13:00 a 17:00", True, 4.2, 3),
]
# apodo -> (puntos donde entrega, el primero es el principal; horarios)
ENTREGAS = {
    "Vale Tech": (["Facultad de Ciencias de la Computación", "Facultad de Ingeniería"], ["Lun 11:00", "Mar 13:00", "Mié 16:00", "Jue 12:00"]),
    "DiegoGadgets": (["Facultad de Ciencias de la Electrónica", "Facultad de Ciencias Químicas"], ["Mar 12:00", "Mar 16:00", "Jue 13:00", "Jue 17:00"]),
    "Xime": (["Facultad de Ingeniería", "Facultad de Arquitectura"], ["Lun 11:00", "Mié 13:00", "Vie 14:00"]),
    "Andy_Retro": (["Facultad de Derecho", "Complejo Cultural Universitario (CCU)"], ["Lun 13:00", "Mar 15:00", "Mié 14:00", "Jue 16:00"]),
}
# Bloqueo "para siempre" de los vendedores ficticios. No usar 'infinity': Supabase Auth no puede leer esa fecha y
# falla al listar usuarios (también en el panel).
BLOQUEO = "2999-12-31"
FORMATOS = (".jpg", ".jpeg", ".png", ".webp")
PRECIO_EXTRA = {"calculadoras": 600, "audio": 900}


def nuevo_id(texto):
    return str(uuid.uuid5(ESPACIO, texto))


def corto(nombre):
    """"Valeria Mendoza Ortiz" -> "Valeria O." (igual que la app con Supabase)."""
    partes = nombre.split()
    return f"{partes[0]} {partes[-1][0].upper()}." if len(partes) >= 2 else nombre


def identificador(slug, categoria):
    """IMEI válido con Luhn para celulares y tablets; número de serie para el resto. Siempre el mismo por producto."""
    numero = int(hashlib.md5(slug.encode()).hexdigest(), 16)
    if categoria not in ("celulares", "tablets"):
        return f"SN{numero % 10 ** 10:010d}"
    base = f"35{numero % 10 ** 12:012d}"
    total = 0
    for i, ch in enumerate(reversed(base)):
        d = int(ch)
        if i % 2 == 0:
            d = d * 2 - 9 if d * 2 > 9 else d * 2
        total += d
    return base + str((10 - total % 10) % 10)


def cargar_catalogo():
    productos = json.loads((CATALOGO / "productos.json").read_text())
    for i, p in enumerate(productos):
        carpeta = CATALOGO / p["categoria"] / p["slug"]
        creditos = carpeta / "creditos.json"
        p["creditos"] = json.loads(creditos.read_text()) if creditos.exists() else []
        p["rutas"] = [carpeta / c["archivo"] for c in p["creditos"]]
        if not p["rutas"] or not all(r.exists() for r in p["rutas"]):
            raise SystemExit(f"{p['slug']}: faltan fotos (corre scripts/descargar_fotos.py)")
        p["vendedor"] = i % len(VENDEDORES)       # 12 por vendedor, cada uno con su punto de entrega en CU
        p["dias"] = (i * 3) % 14 + 1              # antigüedad de ejemplo para el orden "Más recientes"
        p["imei"] = identificador(p["slug"], p["categoria"])
    return productos


def cargar_extras():
    """Productos propios: scripts/fotos_extra/<categoria>/<Marca Modelo>/(fotos + datos.json opcional) o una foto suelta."""
    salida = []
    for carpeta_cat in sorted(p for p in (RAIZ / "scripts" / "fotos_extra").glob("*") if p.is_dir() and p.name in ORDEN_CATEGORIA):
        for entrada in sorted(carpeta_cat.iterdir()):
            if entrada.is_dir():
                fotos = sorted(f for f in entrada.iterdir() if f.suffix.lower() in FORMATOS)[:8]
                nombre, datos_json = entrada.name, entrada / "datos.json"
            elif entrada.suffix.lower() in FORMATOS:
                fotos, nombre, datos_json = [entrada], entrada.stem, entrada.with_suffix(".json")
            else:
                continue
            if not fotos:
                continue
            datos = json.loads(datos_json.read_text()) if datos_json.exists() else {}
            categoria, i = carpeta_cat.name, len(salida)
            precio = int(datos.get("precio") or PRECIO_EXTRA.get(categoria, 1000))
            slug = "extra-" + nombre.lower().replace(" ", "-")
            salida.append(dict(
                slug=slug, categoria=categoria, marca=datos.get("marca") or nombre.split()[0], modelo=nombre, anio=2022,
                referencia=max(precio, round(precio / 0.65 / 100) * 100), procesador=None, pantalla=None, almacenamiento=None,
                ram=None, color="Negro", grado=datos.get("grado") or "ABC"[i % 3], bateria=None, precio=precio, certificado=False,
                accesorios=[], descripcion=datos.get("descripcion") or f"{nombre} en buen estado, funciona perfecto.",
                rutas=fotos, vendedor=i % len(VENDEDORES), dias=1, imei=identificador(slug, categoria)))
    return salida


def foto_reducida(ruta, lado, calidad):
    import io
    img = ImageOps.exif_transpose(Image.open(ruta)).convert("RGB")
    img.thumbnail((lado, lado), Image.LANCZOS)
    buf = io.BytesIO()
    img.save(buf, "JPEG", quality=calidad, optimize=True)
    return buf.getvalue()


# --------------------------------------------------------------------------- Modelos que se pueden publicar
def escribir_modelos(productos):
    """Genera CatalogoModelos.kt: el asistente de publicar ofrece los mismos modelos que el catálogo de prueba."""
    def kt(v):
        return "null" if v is None else '"' + v.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$") + '"'

    def lista(valores):
        return "listOf(" + ", ".join(kt(v) for v in valores) + ")" if valores else "emptyList()"

    filas = []
    for p in sorted(productos, key=lambda x: ORDEN_CATEGORIA.index(x["categoria"])):
        o = p["opciones"]
        filas.append(f"        m(Categoria.{p['categoria'].upper()}, {kt(p['marca'])}, {kt(p['modelo'])}, {p['anio']}, {p['referencia']}, "
                     f"{lista(o['almacenamientos'])}, {lista(o['rams'])}, {lista(o['colores'])}, {kt(p['procesador'])}, {kt(p['pantalla'])})")
    texto = (CATALOGO / "CatalogoModelos.kt.plantilla").read_text().replace("//MODELOS", ",\n".join(filas))
    MODELOS_KT.write_text(texto)
    print(f"CatalogoModelos.kt: {len(filas)} modelos")


# --------------------------------------------------------------------------- Demo sin internet
def escribir_assets(productos):
    if ASSETS.exists():
        shutil.rmtree(ASSETS)
    ASSETS.mkdir(parents=True)
    vendedores = [{
        "nombre": corto(v[0]), "carrera": v[2], "reputacion": v[9], "ventas": v[10], "dondeEntregas": v[6],
        "horario": v[7], "aceptaTarjeta": v[8], "puntoEntrega": f"{v[4]} · {PUNTOS[v[4]]}",
        "puntos": ENTREGAS[v[1]][0], "horarios": ENTREGAS[v[1]][1],
    } for v in VENDEDORES]
    filas, creditos, peso = [], [], 0
    orden = sorted(enumerate(productos), key=lambda x: (ORDEN_CATEGORIA.index(x[1]["categoria"]), x[0]))
    for i, p in orden:
        pid = PRIMER_ID + i
        fotos = []
        for n, ruta in enumerate(p["rutas"]):
            nombre = f"p{pid}_{n}.jpg"
            datos = foto_reducida(ruta, LADO_APP, CALIDAD_APP)
            (ASSETS / nombre).write_bytes(datos)
            peso += len(datos)
            fotos.append(nombre)
        filas.append({
            "id": pid, "categoria": p["categoria"].upper(), "marca": p["marca"], "modelo": p["modelo"], "anio": p["anio"],
            "almacenamiento": p["almacenamiento"], "ram": p["ram"], "color": p["color"], "grado": p["grado"],
            "saludBateria": p["bateria"], "precio": p["precio"], "certificado": p["certificado"], "vendedor": p["vendedor"],
            "procesador": p["procesador"], "pantalla": p["pantalla"],
            "accesorios": ", ".join(a.lower() for a in p["accesorios"]) or "el equipo",
            "descripcion": p["descripcion"],
            "imeiUltimos4": p["imei"][-4:] if p["categoria"] in ("celulares", "tablets") else None,
            "dias": p["dias"], "fotos": fotos,
        })
        creditos.append({
            "producto": f"{p['marca']} {p['modelo']}", "generica": p["generica"],
            "fotos": [{"autor": c["autor"], "licencia": c["licencia"], "licenciaUrl": c["licencia_url"], "origen": c["origen"]}
                      for c in p["creditos"]],
        })
    (ASSETS / "catalogo.json").write_text(json.dumps({"vendedores": vendedores, "productos": filas}, ensure_ascii=False, indent=1) + "\n")
    (ASSETS / "creditos.json").write_text(json.dumps(creditos, ensure_ascii=False, indent=1) + "\n")
    print(f"assets: {len(filas)} productos, {sum(len(f['fotos']) for f in filas)} fotos, {peso / 1e6:.1f} MB")


# --------------------------------------------------------------------------- Supabase
def sql(v):
    if v is None:
        return "null"
    if isinstance(v, bool):
        return "true" if v else "false"
    if isinstance(v, (int, float)):
        return str(v)
    if isinstance(v, list):
        return "'{" + ",".join('"' + x.replace('"', '\\"').replace("'", "''") + '"' for x in v) + "}'"
    return "'" + str(v).replace("'", "''") + "'"


def subir_fotos(productos, base, clave):
    """Sube las fotos (si faltan) y deja en cada producto sus URL públicas. El nombre lleva el hash del contenido."""
    auth = {"Authorization": f"Bearer {clave}", "apikey": clave} if clave else None
    if auth:
        try:
            req = urllib.request.Request(f"{base}/storage/v1/bucket", json.dumps({"id": "fotos", "name": "fotos", "public": True}).encode(),
                                         {**auth, "Content-Type": "application/json"}, method="POST")
            urllib.request.urlopen(req, timeout=60).close()
        except urllib.error.HTTPError as e:
            if e.code not in (400, 409):  # ya existía
                raise
    subidas = 0
    for p in productos:
        vendedor = nuevo_id("vendedor-" + VENDEDORES[p["vendedor"]][1])
        pid = nuevo_id("catalogo-" + p["slug"])
        p["urls"] = []
        for n, ruta in enumerate(p["rutas"], start=1):
            datos = foto_reducida(ruta, 1280, 85) if p["slug"].startswith("extra-") else ruta.read_bytes()
            destino = f"{vendedor}/{pid}/{n}-{hashlib.sha1(datos).hexdigest()[:8]}.jpg"
            if auth:
                req = urllib.request.Request(f"{base}/storage/v1/object/fotos/{destino}", datos,
                                             {**auth, "Content-Type": "image/jpeg", "x-upsert": "true", "User-Agent": "reco-seed/2.0"}, method="POST")
                urllib.request.urlopen(req, timeout=60).close()
                subidas += 1
            p["urls"].append(f"{base}/storage/v1/object/public/fotos/{destino}")
    print(f"{subidas} fotos subidas a Storage")


def escribir_sql(productos):
    retirados = json.loads((CATALOGO / "retirados_dummyjson.json").read_text())
    lista = lambda ids: ", ".join(f"'{x}'" for x in ids)
    out = [(RAIZ / "scripts" / "seed_base.sql").read_text().rstrip(), "",
           "-- =============================================================== Generado por scripts/seed_catalogo.py",
           "-- Equipos que más venden los estudiantes (fotos de Wikimedia Commons, créditos en scripts/catalogo/) y",
           "-- 4 vendedores ficticios de la BUAP. Los vendedores se crean en auth.users solo para cumplir la llave foránea.", "",
           "begin;", "",
           "-- Se retira el catálogo anterior (DummyJSON). Si alguno ya tiene pedido, se conserva pausado.",
           f"delete from productos p where p.id in ({lista(retirados['productos'])})\n"
           "  and not exists (select 1 from pedidos x where x.producto_id = p.id);",
           f"update productos set estado = 'pausado' where estado = 'publicado' and id in ({lista(retirados['productos'])});",
           f"delete from modelos m where m.id in ({lista(retirados['modelos'])})\n"
           "  and not exists (select 1 from productos p where p.modelo_id = m.id);", ""]
    for nombre, apodo, carrera, sem, punto, acerca, donde, horario, tarjeta, rep, ventas in VENDEDORES:
        vid = nuevo_id("vendedor-" + apodo)
        correo = apodo.lower().replace(" ", ".").replace("_", ".") + "@example.invalid"
        out.append(
            "insert into auth.users (instance_id, id, aud, role, email, encrypted_password, email_confirmed_at, "
            "raw_app_meta_data, raw_user_meta_data, created_at, updated_at, confirmation_token, recovery_token, "
            "email_change, email_change_token_new, banned_until)\n"
            f"values ('00000000-0000-0000-0000-000000000000', '{vid}', 'authenticated', 'authenticated', {sql(correo)}, '', now(), "
            "'{\"provider\":\"email\",\"providers\":[\"email\"]}', '{}', now(), now(), '', '', '', '', "
            f"'{BLOQUEO}')\n"
            "on conflict (id) do nothing;")
        out.append(f"update auth.users set banned_until = '{BLOQUEO}' where id = '{vid}';")
        out.append(
            "insert into perfiles (id, nombre, apodo, acerca_de, carrera, semestre, universidad_id, correo_institucional, verificado, "
            "es_vendedor, ultimo_modo, punto_preferido_id, donde_entregas, horario, acepta_tarjeta, reputacion, ventas_completadas)\n"
            f"select '{vid}', {sql(nombre)}, {sql(apodo)}, {sql(acerca)}, {sql(carrera)}, {sem}, u.id, {sql(correo)}, true, true, 'vendedor', "
            f"(select id from puntos_entrega where nombre = {sql(punto)} and universidad_id = u.id), {sql(donde)}, {sql(horario)}, "
            f"{sql(tarjeta)}, {rep}, {ventas}\nfrom universidades u where u.dominio = 'alumno.buap.mx'\non conflict (id) do nothing;")
        puntos, horarios = ENTREGAS[apodo]
        en_orden = ", ".join(f"(select id from puntos_entrega where nombre = {sql(n)} limit 1)" for n in puntos)
        out.append(f"update perfiles set punto_preferido_id = (select id from puntos_entrega where nombre = {sql(puntos[0])} limit 1), "
                   f"puntos_entrega_ids = array[{en_orden}], horarios_entrega = {sql(horarios)}, "
                   f"donde_entregas = {sql(donde)}, horario = {sql(horario)} where id = '{vid}';")
    out += ["", "-- Se retiran los puntos que ya no existen (si nadie los usa).",
            "delete from puntos_entrega x where x.nombre not in (" + ", ".join(sql(n) for n in PUNTOS) + ")",
            "  and not exists (select 1 from perfiles p where p.punto_preferido_id = x.id or x.id = any (p.puntos_entrega_ids))",
            "  and not exists (select 1 from pedidos o where o.punto_id = x.id)",
            "  and not exists (select 1 from mensajes m where m.propuesta_punto = x.id);"]
    out.append("")
    for p in productos:
        opciones = p.get("opciones") or {
            "almacenamientos": [p["almacenamiento"]] if p["almacenamiento"] else [], "rams": [p["ram"]] if p["ram"] else [],
            "colores": [p["color"]]}
        out.append(
            "insert into modelos (id, categoria, marca, modelo, anio, precio_referencia, almacenamientos, rams, colores, procesador, pantalla) values "
            f"('{nuevo_id('modelo-' + p['marca'] + ' ' + p['modelo'])}', {sql(p['categoria'])}, {sql(p['marca'])}, {sql(p['modelo'])}, {p['anio']}, {p['referencia']}, "
            f"{sql(opciones['almacenamientos'])}, {sql(opciones['rams'])}, {sql(opciones['colores'])}, "
            f"{sql(p['procesador'])}, {sql(p['pantalla'])})\n"
            "on conflict (marca, modelo) do update set anio = excluded.anio, precio_referencia = excluded.precio_referencia, "
            "procesador = excluded.procesador, pantalla = excluded.pantalla, almacenamientos = excluded.almacenamientos, "
            "rams = excluded.rams, colores = excluded.colores;")
    out += ["", "-- Cada vendedor de prueba tiene más de 3 anuncios: el límite aplica a la app, no a la carga inicial.",
            "alter table productos disable trigger productos_limite;"]
    for p in productos:
        pid = nuevo_id("catalogo-" + p["slug"])
        vid = nuevo_id("vendedor-" + VENDEDORES[p["vendedor"]][1])
        out.append(
            "insert into productos (id, vendedor_id, modelo_id, almacenamiento, ram, color, grado, salud_bateria, imei, accesorios, "
            "descripcion, precio, estado, certificar, certificado, creado) values "
            f"('{pid}', '{vid}', (select id from modelos where marca = {sql(p['marca'])} and modelo = {sql(p['modelo'])}), "
            f"{sql(p['almacenamiento'])}, {sql(p['ram'])}, {sql(p['color'])}, {sql(p['grado'])}, {sql(p['bateria'])}, {sql(p['imei'])}, "
            f"{sql(p['accesorios'])}, {sql(p['descripcion'])}, {p['precio']}, 'publicado', {sql(p['certificado'])}, {sql(p['certificado'])}, "
            f"now() - interval '{p['dias']} days')\n"
            "on conflict (id) do update set modelo_id = excluded.modelo_id, almacenamiento = excluded.almacenamiento, ram = excluded.ram, "
            "color = excluded.color, grado = excluded.grado, salud_bateria = excluded.salud_bateria, accesorios = excluded.accesorios, "
            "descripcion = excluded.descripcion, precio = excluded.precio, certificar = excluded.certificar, certificado = excluded.certificado;")
    out += ["alter table productos enable trigger productos_limite;", ""]
    for p in productos:
        pid = nuevo_id("catalogo-" + p["slug"])
        out.append(f"delete from fotos where producto_id = '{pid}';")
        for orden, url in enumerate(p["urls"]):
            out.append(f"insert into fotos (id, producto_id, url, orden, es_portada) values "
                       f"('{nuevo_id(f'foto-{pid}-{orden}')}', '{pid}', {sql(url)}, {orden}, {sql(orden == 0)});")
    out += ["", "commit;"]
    (RAIZ / "supabase" / "seed.sql").write_text("\n".join(out) + "\n")
    print(f"supabase/seed.sql: {len(productos)} productos, {sum(len(p['urls']) for p in productos)} fotos")


def propiedades():
    props = {}
    for linea in (RAIZ / "local.properties").read_text().splitlines():
        if "=" in linea and not linea.lstrip().startswith("#"):
            k, v = linea.split("=", 1)
            props[k.strip()] = v.strip()
    return props


def main():
    subir = "--sin-subir" not in sys.argv
    props = propiedades()
    catalogo = cargar_catalogo()
    extras = cargar_extras()
    print(f"{len(catalogo)} productos del catálogo y {len(extras)} propios de scripts/fotos_extra")
    escribir_modelos(catalogo)
    escribir_assets(catalogo)
    subir_fotos(catalogo + extras, props["SUPABASE_URL"].rstrip("/"), props["SUPABASE_SERVICE_ROLE_KEY"] if subir else None)
    escribir_sql(catalogo + extras)


if __name__ == "__main__":
    main()

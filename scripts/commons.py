"""Acceso a la API pública de Wikimedia Commons (sin llave). Solo licencias CC0, CC BY, CC BY-SA o dominio público."""
import html
import json
import re
import time
import urllib.error
import urllib.parse
import urllib.request

API = "https://commons.wikimedia.org/w/api.php"
AGENTE = "RecoCatalogo/1.0 (proyecto escolar; python-urllib)"  # sin datos personales
FORMATOS = ("image/jpeg", "image/png", "image/webp")
# "CC BY 4.0", "CC BY-SA 3.0 de", "CC0", "Public domain". Quedan fuera NC, ND, GFDL a secas y "fair use".
LICENCIA_OK = re.compile(r"^(cc0( 1\.0)?|cc[ -]by([ -]sa)?[ -]\d\.\d([ -][a-z]{2,})?|public domain|pd([ -].*)?)$", re.I)


def licencia_permitida(nombre):
    return bool(nombre) and bool(LICENCIA_OK.match(nombre.strip()))


def bajar(url, intentos=5):
    espera = 5
    for i in range(intentos):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": AGENTE})
            with urllib.request.urlopen(req, timeout=60) as r:
                return r.read()
        except urllib.error.HTTPError as e:
            if e.code not in (429, 500, 502, 503, 504) or i == intentos - 1:
                raise
            pausa = e.headers.get("Retry-After")
            time.sleep(int(pausa) if pausa and pausa.isdigit() else espera)
        except (urllib.error.URLError, TimeoutError):
            if i == intentos - 1:
                raise
            time.sleep(espera)
        espera *= 2


def api(**parametros):
    parametros.update(action="query", format="json", maxlag="5")
    datos = json.loads(bajar(API + "?" + urllib.parse.urlencode(parametros)))
    time.sleep(1.0)  # uso educado de la API
    return datos.get("query", {}).get("pages", {})


def texto_plano(valor):
    """El autor llega como HTML (enlaces, spans): se deja solo el texto."""
    sin_etiquetas = re.sub(r"<(style|script)\b.*?</\1>", " ", valor or "", flags=re.S | re.I)
    sin_etiquetas = re.sub(r"<[^>]+>", " ", sin_etiquetas)
    return re.sub(r"\s+", " ", html.unescape(sin_etiquetas)).strip()


def limpiar_autor(autor, usuario=""):
    """Nombre presentable: sin firma de wiki, sin URL de perfil; "me" (obra propia) es quien subió el archivo."""
    autor = re.sub(r"\(\s*talk\s*\)", "", autor).strip(" —–-·")
    perfil = re.fullmatch(r"https?://\S+/User:(\S+)", autor)
    if perfil:
        return urllib.parse.unquote(perfil.group(1)).replace("_", " ")
    if autor.lower() in ("me", "own work", "self", ""):
        return usuario or "Autor no indicado"
    return autor


def ficha(pagina, ancho):
    """Convierte una página de la API en {titulo, miniatura, autor, licencia, ...} o None si no sirve."""
    info = (pagina.get("imageinfo") or [None])[0]
    if not info or info.get("mime") not in FORMATOS or info.get("width", 0) < 500:
        return None
    meta = info.get("extmetadata", {})
    licencia = meta.get("LicenseShortName", {}).get("value", "")
    if not licencia_permitida(licencia) or meta.get("Restrictions", {}).get("value", "") not in ("", "trademarked"):
        return None
    autor = texto_plano(meta.get("Artist", {}).get("value")) or texto_plano(meta.get("Credit", {}).get("value"))
    autor = limpiar_autor(autor, info.get("user", ""))
    if len(autor) > 120:
        autor = autor[:117].rstrip() + "..."
    return {
        "titulo": pagina["title"],
        "indice": pagina.get("index", 999),
        "miniatura": info.get("thumburl") or info["url"],
        "ancho": info["width"], "alto": info["height"],
        "autor": autor,
        "licencia": licencia.strip(),
        "licencia_url": meta.get("LicenseUrl", {}).get("value", ""),
        "origen": info.get("descriptionurl", ""),
    }


def _propiedades(ancho):
    return dict(prop="imageinfo", iiprop="url|extmetadata|size|mime|user", iiurlwidth=str(ancho))


def buscar(consulta, ancho=330, limite=30):
    paginas = api(generator="search", gsrsearch=f"filetype:bitmap {consulta}", gsrnamespace="6", gsrlimit=str(limite),
                  **_propiedades(ancho))
    return sorted(filter(None, (ficha(p, ancho) for p in paginas.values())), key=lambda f: f["indice"])


def de_categoria(categoria, ancho=330, limite=50):
    paginas = api(generator="categorymembers", gcmtitle=f"Category:{categoria}", gcmtype="file", gcmlimit=str(limite),
                  **_propiedades(ancho))
    return sorted(filter(None, (ficha(p, ancho) for p in paginas.values())), key=lambda f: f["titulo"])


def por_titulos(titulos, ancho=1280):
    paginas = api(titles="|".join(titulos), **_propiedades(ancho))
    fichas = {f["titulo"]: f for f in filter(None, (ficha(p, ancho) for p in paginas.values()))}
    faltan = [t for t in titulos if t not in fichas]
    if faltan:
        raise SystemExit(f"No existen o su licencia no está permitida: {faltan}")
    return [fichas[t] for t in titulos]

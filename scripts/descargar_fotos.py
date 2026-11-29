#!/usr/bin/env python3
"""Descarga de Wikimedia Commons las fotos elegidas en scripts/catalogo/productos.json.

Por cada producto deja scripts/catalogo/<categoria>/<slug>/1.jpg, 2.jpg... (máx. 1280 px, JPG) y creditos.json
(autor, licencia y URL de origen). Solo acepta licencias CC0, CC BY, CC BY-SA o dominio público (ver commons.py).

Uso (desde la raíz del repo):  python3 scripts/descargar_fotos.py [slug ...]
Es repetible: si las fotos elegidas no cambiaron, no vuelve a descargar.

En productos.json cada foto es el título del archivo ("File:...") o, para recortarla,
{"titulo": "File:...", "recorte": [izquierda, arriba, derecha, abajo]} en fracciones de 0 a 1.
"""
import io
import json
import sys
import time
from pathlib import Path

from PIL import Image, ImageOps

import commons

CATALOGO = Path(__file__).resolve().parent / "catalogo"
LADO_MAX = 1280
CALIDAD = 82


def normalizar(foto):
    return (foto, None) if isinstance(foto, str) else (foto["titulo"], foto.get("recorte"))


def ya_esta(carpeta, elegidas):
    ruta = carpeta / "creditos.json"
    if not ruta.exists():
        return False
    creditos = json.loads(ruta.read_text())
    return [(c["titulo"], c.get("recorte")) for c in creditos] == elegidas and all((carpeta / c["archivo"]).exists() for c in creditos)


def preparar(datos, recorte):
    img = ImageOps.exif_transpose(Image.open(io.BytesIO(datos))).convert("RGBA")
    fondo = Image.new("RGBA", img.size, "white")  # los PNG transparentes quedan sobre blanco
    fondo.alpha_composite(img)
    img = fondo.convert("RGB")
    if recorte:
        a, b, c, d = recorte
        img = img.crop((round(a * img.width), round(b * img.height), round(c * img.width), round(d * img.height)))
    img.thumbnail((LADO_MAX, LADO_MAX), Image.LANCZOS)
    return img


def main():
    solo = set(sys.argv[1:])
    productos = json.loads((CATALOGO / "productos.json").read_text())
    total = 0
    for p in productos:
        if solo and p["slug"] not in solo:
            continue
        carpeta = CATALOGO / p["categoria"] / p["slug"]
        elegidas = [normalizar(f) for f in p["fotos"]]
        if not elegidas:
            print(f"{p['slug']}: sin fotos elegidas")
            continue
        if ya_esta(carpeta, elegidas):
            total += len(elegidas)
            continue
        carpeta.mkdir(parents=True, exist_ok=True)
        for vieja in carpeta.glob("*.jpg"):
            vieja.unlink()
        # Con recorte se pide más ancho para no perder resolución.
        fichas = commons.por_titulos([t for t, _ in elegidas], ancho=1920 if any(r for _, r in elegidas) else 1280)
        creditos = []
        for n, ((titulo, recorte), f) in enumerate(zip(elegidas, fichas), start=1):
            archivo = f"{n}.jpg"
            preparar(commons.bajar(f["miniatura"]), recorte).save(carpeta / archivo, "JPEG", quality=CALIDAD, optimize=True, progressive=True)
            credito = {"archivo": archivo, "titulo": titulo, "autor": f["autor"], "licencia": f["licencia"],
                       "licencia_url": f["licencia_url"], "origen": f["origen"],
                       "cambios": ("Recortada, " if recorte else "") + f"reducida a máx. {LADO_MAX} px y comprimida en JPG"}
            if recorte:
                credito["recorte"] = recorte
            creditos.append(credito)
            time.sleep(0.5)
        (carpeta / "creditos.json").write_text(json.dumps(creditos, ensure_ascii=False, indent=1) + "\n")
        total += len(creditos)
        print(f"{p['slug']}: {len(creditos)} fotos", flush=True)
    print(f"{total} fotos en {CATALOGO}")


if __name__ == "__main__":
    main()

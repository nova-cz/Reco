#!/usr/bin/env python3
"""Activa el correo de la cuenta en Supabase: SMTP de Gmail, plantillas con código de 6 dígitos y confirmación de correo.

Antes, escribe en supabase/.env.local (ignorado por git):
    SMTP_USER=tu_correo@gmail.com
    SMTP_PASS=contraseña de aplicación de Google (16 letras, sin espacios)

Uso: python3 scripts/activar_correo.py
Muestra los cambios, los empuja con `supabase config push` y pone SMTP_ACTIVO=true en local.properties.
"""
import os
import subprocess
import sys
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent
CONFIG = REPO / "supabase/config.toml"
ENTORNO = REPO / "supabase/.env.local"
PROPIEDADES = REPO / "local.properties"
MARCA = "# --- correo ---\n"

BLOQUE = '''enable_confirmations = true

[auth.email.smtp]
enabled = true
host = "smtp.gmail.com"
port = 465
user = "env(SMTP_USER)"
pass = "env(SMTP_PASS)"
admin_email = "env(SMTP_USER)"
sender_name = "Reco"

[auth.email.template.confirmation]
subject = "Confirma tu cuenta de Reco"
content_path = "./supabase/templates/confirmar.html"

[auth.email.template.magic_link]
subject = "Tu código de Reco"
content_path = "./supabase/templates/codigo.html"

[auth.email.template.recovery]
subject = "Cambia tu contraseña de Reco"
content_path = "./supabase/templates/recuperar.html"

# Con SMTP propio: 30 correos por hora (el valor inicial, 2, es el del correo de prueba de Supabase).
[auth.rate_limit]
email_sent = 30
'''


def leer(ruta):
    lineas = ruta.read_text().splitlines() if ruta.exists() else []
    return dict(l.strip().split("=", 1) for l in lineas if "=" in l and not l.strip().startswith("#"))


def main():
    valores = {k: v.strip().strip('"') for k, v in leer(ENTORNO).items()}
    correo, clave = valores.get("SMTP_USER", ""), valores.get("SMTP_PASS", "").replace(" ", "")
    if "@" not in correo or len(clave) != 16:
        sys.exit(f"Falta SMTP_USER o SMTP_PASS (16 letras) en {ENTORNO.relative_to(REPO)}")
    if subprocess.run(["git", "check-ignore", "-q", str(ENTORNO)], cwd=REPO).returncode != 0:
        sys.exit("supabase/.env.local no está ignorado por git: no sigo.")

    original = CONFIG.read_text()
    if "[auth.email.smtp]" not in original:
        if MARCA not in original:
            sys.exit("No encuentro la marca '# --- correo ---' en supabase/config.toml")
        antes, despues = original.split(MARCA, 1)
        antes = antes.replace("enable_confirmations = false\n", "")
        CONFIG.write_text(antes + MARCA + BLOQUE + despues)

    entorno = {**os.environ, "SMTP_USER": correo, "SMTP_PASS": clave}
    if subprocess.run(["supabase", "config", "push", "--yes"], cwd=REPO, env=entorno, stdin=subprocess.DEVNULL).returncode != 0:
        CONFIG.write_text(original)
        sys.exit("No se pudo empujar la configuración; config.toml quedó como estaba.")

    lineas = [l for l in PROPIEDADES.read_text().splitlines() if not l.startswith("SMTP_ACTIVO=")]
    PROPIEDADES.write_text("\n".join(lineas + ["SMTP_ACTIVO=true"]) + "\n")
    print("Listo: correo activo. Recompila la app (SMTP_ACTIVO=true) y prueba un registro.")


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""Prueba las reglas de la base contra el proyecto remoto sin dejar nada escrito.

Cada archivo de supabase/pruebas/ es un bloque `do $$ ... $$` que crea sus propios datos, comprueba con `assert` y
termina con `raise exception 'PRUEBAS_OK'`: la excepción revierte toda la transacción, pase o falle.
Con --con se anteponen migraciones todavía no aplicadas (también se revierten).

Uso (desde la raíz del repo):
    python3 scripts/probar_sql.py                                   # todas las pruebas
    python3 scripts/probar_sql.py reportes --con supabase/migrations/<archivo>.sql
"""
import subprocess
import sys
import tempfile
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
PRUEBAS = RAIZ / "supabase" / "pruebas"


def main():
    args = sys.argv[1:]
    migraciones = []
    if "--con" in args:
        i = args.index("--con")
        args, migraciones = args[:i], args[i + 1:]
    archivos = [PRUEBAS / f"{n}.sql" for n in args] or sorted(PRUEBAS.glob("*.sql"))
    fallas = 0
    for prueba in archivos:
        sql = "\n".join(["begin;", *(Path(m).read_text() for m in migraciones), prueba.read_text(), "rollback;"])
        with tempfile.NamedTemporaryFile("w", suffix=".sql", delete=False) as f:
            f.write(sql)
        r = subprocess.run(["supabase", "db", "query", "--remote", "-f", f.name, "--yes"], cwd=RAIZ,
                           capture_output=True, text=True, stdin=subprocess.DEVNULL, timeout=180)
        Path(f.name).unlink()
        salida = r.stdout + r.stderr
        if "PRUEBAS_OK" in salida:
            print(f"pasa   {prueba.stem}")
        else:
            fallas += 1
            error = next((linea for linea in salida.splitlines() if "ERROR" in linea or "message" in linea), salida[-600:])
            print(f"FALLA  {prueba.stem}: {error.strip()[:600]}")
    sys.exit(1 if fallas else 0)


if __name__ == "__main__":
    main()

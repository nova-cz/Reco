# Catálogo de prueba

48 equipos que venden los estudiantes. `productos.json` tiene la ficha, el precio de usado y las fotos elegidas de cada uno.
Cada carpeta `<categoria>/<slug>/` guarda las fotos (máx. 1280 px, JPG) y su `creditos.json` (autor, licencia y URL de origen).

**Licencias:** las fotos vienen de Wikimedia Commons y conservan su licencia (CC0, CC BY, CC BY-SA o dominio público),
indicada en cada `creditos.json`. Se redujeron y comprimieron (alguna también se recortó); las adaptaciones de fotos CC BY-SA
se comparten con la misma licencia.

```
python3 scripts/descargar_fotos.py        # baja las fotos elegidas
python3 scripts/seed_catalogo.py          # genera seed.sql y los assets de la app; sube las fotos a Storage
supabase db query --remote -f supabase/seed.sql
```

`"generica": true` marca los equipos cuya foto es del mismo tipo de equipo y no del modelo exacto.

-- Revisión de seguridad: dos reportes simultáneos (o el tercero a la vez que el vendedor reactiva) contaban cada uno
-- sin ver al otro y el anuncio podía quedar publicado. Ahora se bloquea la fila del anuncio antes de contar.
-- "for no key update": se serializa con otros reportes y con los cambios del anuncio sin chocar con el bloqueo que
-- toma la llave foránea al insertar el reporte (con "for update" dos reportes se bloquearían entre sí).
create or replace function ocultar_por_reportes() returns trigger language plpgsql security definer set search_path = public as $$
begin
  if new.producto_id is not null then
    perform 1 from productos where id = new.producto_id for no key update;
    if (select count(distinct usuario_id) from reportes where producto_id = new.producto_id and not resuelto) >= 3 then
      update productos set estado = 'en_revision' where id = new.producto_id and estado = 'publicado';
    end if;
  end if;
  return new;
end $$;

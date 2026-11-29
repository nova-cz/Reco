-- Revisión de seguridad: mover un anuncio pausado a "en revisión" desde un reporte lo hacía contar como activo sin
-- pasar por el límite de 3 (al aprobarlo, el vendedor quedaba con 4). Ahora los reportes solo mueven anuncios
-- publicados; uno pausado se manda a revisión cuando su vendedor intenta reactivarlo, y ahí sí se aplica el límite.
create or replace function ocultar_por_reportes() returns trigger language plpgsql security definer set search_path = public as $$
begin
  if new.producto_id is not null
     and (select count(distinct usuario_id) from reportes where producto_id = new.producto_id and not resuelto) >= 3 then
    update productos set estado = 'en_revision' where id = new.producto_id and estado = 'publicado';
  end if;
  return new;
end $$;

create function reactivar_reportado() returns trigger language plpgsql security definer set search_path = public as $$
begin
  if es_cliente_jwt() and old.estado = 'pausado' and new.estado = 'publicado'
     and (select count(distinct usuario_id) from reportes where producto_id = new.id and not resuelto) >= 3 then
    new.estado := 'en_revision';
  end if;
  return new;
end $$;
-- El nombre importa: debe correr después de productos_estado y antes de productos_limite (orden alfabético).
create trigger productos_estado_reportado before update on productos
  for each row execute function reactivar_reportado();

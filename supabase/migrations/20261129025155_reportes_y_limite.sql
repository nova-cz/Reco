-- Reportes de anuncios, perfiles y pedidos; el límite de anuncios deja de bloquear a la moderación y a los reportes.

alter table reportes alter column producto_id drop not null;
alter table reportes
  add column vendedor_id uuid references perfiles(id) on delete cascade,
  add column pedido_id   uuid references pedidos(id) on delete set null,
  add column comentario  text check (comentario is null or char_length(comentario) <= 500),
  add column resuelto    boolean not null default false;   -- lo marca la moderación al revisar el anuncio
update reportes r set vendedor_id = p.vendedor_id from productos p where p.id = r.producto_id;
alter table reportes add constraint reportes_objetivo check (producto_id is not null or vendedor_id is not null);
alter table reportes add constraint reportes_motivo check (char_length(btrim(motivo)) between 1 and 80);

-- Un reporte pendiente por persona y por anuncio (o por perfil). Ya resuelto, puede volver a reportar.
alter table reportes drop constraint reportes_producto_id_usuario_id_key;
create unique index reportes_uno_por_anuncio on reportes (producto_id, usuario_id) where producto_id is not null and not resuelto;
create unique index reportes_uno_por_perfil on reportes (vendedor_id, usuario_id) where producto_id is null and not resuelto;

-- El servidor decide a quién apunta el reporte.
create function preparar_reporte() returns trigger language plpgsql security definer set search_path = public as $$
declare ped pedidos;
begin
  new.resuelto := false;
  new.creado := now();
  if new.pedido_id is not null then
    select * into ped from pedidos where id = new.pedido_id and comprador_id = new.usuario_id;
    if not found then raise exception 'Solo puedes reportar tus pedidos'; end if;
    new.producto_id := ped.producto_id;
    new.vendedor_id := ped.vendedor_id;
  elsif new.producto_id is not null then
    select vendedor_id into new.vendedor_id from productos where id = new.producto_id;
  end if;
  if new.vendedor_id is null then raise exception 'No encontramos lo que quieres reportar'; end if;
  if new.vendedor_id = new.usuario_id then raise exception 'No puedes reportarte a ti'; end if;
  return new;
end $$;
create trigger reportes_preparar before insert on reportes for each row execute function preparar_reporte();

-- Solo estudiantes verificados reportan (si no, tres cuentas vacías podrían ocultar cualquier anuncio).
drop policy "reportar" on reportes;
create policy "reportar" on reportes for insert to authenticated
  with check (usuario_id = auth.uid()
              and exists (select 1 from perfiles where id = auth.uid() and verificado and not suspendido));

-- Con 3 reportes pendientes de personas distintas, el anuncio vuelve a revisión (también si estaba pausado).
create or replace function ocultar_por_reportes() returns trigger language plpgsql security definer set search_path = public as $$
begin
  if new.producto_id is not null
     and (select count(distinct usuario_id) from reportes where producto_id = new.producto_id and not resuelto) >= 3 then
    update productos set estado = 'en_revision' where id = new.producto_id and estado in ('publicado', 'pausado');
  end if;
  return new;
end $$;

-- Máximo 3 anuncios activos: solo cuando es el propio vendedor quien activa uno. Antes también bloqueaba el tercer
-- reporte o la aprobación de un vendedor que ya tenía 3.
create or replace function limitar_anuncios_activos() returns trigger language plpgsql as $$
declare activos int;
begin
  if auth.uid() is distinct from new.vendedor_id or new.estado not in ('en_revision', 'publicado', 'reservado') then
    return new;
  end if;
  if tg_op = 'UPDATE' then
    if old.estado in ('en_revision', 'publicado', 'reservado') then return new; end if;
  end if;
  select count(*) into activos from productos
    where vendedor_id = new.vendedor_id and id <> new.id and estado in ('en_revision', 'publicado', 'reservado');
  if activos >= 3 then raise exception 'Máximo 3 anuncios activos'; end if;
  return new;
end $$;

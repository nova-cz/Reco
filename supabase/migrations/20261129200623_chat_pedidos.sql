-- Mensajes para coordinar la entrega: solo dentro de un pedido, solo sus dos partes, cambios de punto u hora entre las
-- opciones del vendedor. La app no escribe la tabla: todo pasa por funciones que revisan las reglas.
create table mensajes (
  id                uuid primary key default gen_random_uuid(),
  pedido_id         uuid not null references pedidos(id) on delete cascade,
  autor_id          uuid not null references perfiles(id) on delete cascade,
  texto             text not null check (char_length(texto) between 1 and 300),
  propuesta_punto   uuid references puntos_entrega(id),
  propuesta_horario text,
  propuesta_estado  text check (propuesta_estado in ('pendiente', 'aceptada', 'reemplazada')),
  creado            timestamptz not null default clock_timestamp(),
  -- Un mensaje es texto o propuesta completa, nunca a medias.
  check (num_nulls(propuesta_punto, propuesta_horario, propuesta_estado) in (0, 3))
);
create index mensajes_del_pedido on mensajes (pedido_id, creado);

alter table mensajes enable row level security;
revoke all on mensajes from anon, authenticated;
grant select on mensajes to authenticated;
create policy "leer mensajes de mis pedidos" on mensajes for select to authenticated
  using (exists (select 1 from pedidos p where p.id = mensajes.pedido_id and auth.uid() in (p.comprador_id, p.vendedor_id)));

-- Devuelve el pedido (bloqueado) si quien llama es parte de él y la conversación sigue abierta.
create function pedido_para_chat(p_pedido uuid) returns pedidos
language plpgsql security definer set search_path = public as $$
declare ped pedidos;
begin
  select * into ped from pedidos where id = p_pedido and auth.uid() in (comprador_id, vendedor_id) for update;
  if not found then raise exception 'Esta conversación no es tuya'; end if;
  if ped.estado in ('liberado', 'cancelado') then
    raise exception 'El pedido ya se cerró: la conversación es de solo lectura';
  end if;
  if exists (select 1 from perfiles where id = auth.uid() and suspendido) then raise exception 'Tu cuenta está suspendida'; end if;
  return ped;
end $$;
revoke execute on function pedido_para_chat(uuid) from public, anon, authenticated;

-- El punto y la hora propuestos deben estar entre lo que ofrece el vendedor (sin elección: cualquier punto del campus).
create function validar_cita(p_vendedor uuid, p_punto uuid, p_horario text) returns void
language plpgsql security definer set search_path = public as $$
declare vend perfiles;
begin
  select * into vend from perfiles where id = p_vendedor;
  if p_punto is null or not exists (select 1 from puntos_entrega where id = p_punto)
     or (cardinality(vend.puntos_entrega_ids) > 0 and not p_punto = any (vend.puntos_entrega_ids)) then
    raise exception 'El vendedor no entrega en ese punto';
  end if;
  if p_horario is null or p_horario !~ '^(Lun|Mar|Mié|Jue|Vie) 1[0-8]:00$'
     or (cardinality(vend.horarios_entrega) > 0 and not p_horario = any (vend.horarios_entrega)) then
    raise exception 'El vendedor no entrega en ese horario';
  end if;
end $$;
revoke execute on function validar_cita(uuid, uuid, text) from public, anon, authenticated;

create function enviar_mensaje(p_pedido uuid, p_texto text) returns uuid
language plpgsql security definer set search_path = public as $$
declare texto_limpio text := btrim(coalesce(p_texto, ''), E' \t\r\n'); nuevo uuid;
begin
  perform pedido_para_chat(p_pedido);
  if char_length(texto_limpio) not between 1 and 300 then raise exception 'El mensaje debe tener de 1 a 300 caracteres'; end if;
  insert into mensajes (pedido_id, autor_id, texto) values (p_pedido, auth.uid(), texto_limpio) returning id into nuevo;
  return nuevo;
end $$;

create function proponer_cambio(p_pedido uuid, p_punto uuid, p_horario text) returns uuid
language plpgsql security definer set search_path = public as $$
declare ped pedidos; nuevo uuid; nombre_punto text;
begin
  ped := pedido_para_chat(p_pedido);
  if ped.estado <> 'pagado_retenido' then raise exception 'La entrega ya se hizo: no se puede cambiar la cita'; end if;
  perform validar_cita(ped.vendedor_id, p_punto, p_horario);
  if p_punto is not distinct from ped.punto_id and p_horario is not distinct from ped.horario then
    raise exception 'Es el mismo punto y horario que ya tiene el pedido';
  end if;
  update mensajes set propuesta_estado = 'reemplazada' where pedido_id = p_pedido and propuesta_estado = 'pendiente';
  select nombre into nombre_punto from puntos_entrega where id = p_punto;
  insert into mensajes (pedido_id, autor_id, texto, propuesta_punto, propuesta_horario, propuesta_estado)
    values (p_pedido, auth.uid(), 'Propongo entregar en ' || nombre_punto || ', ' || p_horario || '.', p_punto, p_horario, 'pendiente')
    returning id into nuevo;
  return nuevo;
end $$;

create function aceptar_cambio(p_mensaje uuid) returns void
language plpgsql security definer set search_path = public as $$
declare ped pedidos; msg mensajes; id_pedido uuid;
begin
  select pedido_id into id_pedido from mensajes where id = p_mensaje;
  ped := pedido_para_chat(id_pedido);                        -- bloquea el pedido antes de leer la propuesta
  select * into msg from mensajes where id = p_mensaje for update;
  if msg.propuesta_estado is distinct from 'pendiente' then raise exception 'Esa propuesta ya no está pendiente'; end if;
  if msg.autor_id = auth.uid() then raise exception 'La propuesta la acepta la otra persona'; end if;
  if ped.estado <> 'pagado_retenido' then raise exception 'La entrega ya se hizo: no se puede cambiar la cita'; end if;
  perform validar_cita(ped.vendedor_id, msg.propuesta_punto, msg.propuesta_horario);   -- pudo cambiar sus puntos
  update pedidos set punto_id = msg.propuesta_punto, horario = msg.propuesta_horario where id = ped.id;
  update mensajes set propuesta_estado = 'aceptada' where id = p_mensaje;
end $$;

revoke execute on function enviar_mensaje(uuid, text), proponer_cambio(uuid, uuid, text), aceptar_cambio(uuid) from public, anon;
grant execute on function enviar_mensaje(uuid, text), proponer_cambio(uuid, uuid, text), aceptar_cambio(uuid) to authenticated;

-- ---------------------------------------------------------------- Reportar una conversación
alter table reportes
  add column conversacion boolean not null default false,
  add column reportado_id uuid references perfiles(id) on delete cascade;   -- la persona reportada
update reportes set reportado_id = vendedor_id;
drop index reportes_uno_por_perfil;
create unique index reportes_uno_por_perfil on reportes (vendedor_id, usuario_id)
  where producto_id is null and not conversacion and not resuelto;
create unique index reportes_uno_por_conversacion on reportes (pedido_id, usuario_id) where conversacion and not resuelto;

create or replace function preparar_reporte() returns trigger language plpgsql security definer set search_path = public as $$
declare ped pedidos;
begin
  new.resuelto := false;
  new.creado := now();
  if new.conversacion then
    -- Cualquiera de las dos partes; no cuenta contra el anuncio.
    select * into ped from pedidos where id = new.pedido_id and new.usuario_id in (comprador_id, vendedor_id);
    if not found then raise exception 'Solo puedes reportar conversaciones de tus pedidos'; end if;
    new.producto_id := null;
    new.vendedor_id := ped.vendedor_id;
    new.reportado_id := case when new.usuario_id = ped.comprador_id then ped.vendedor_id else ped.comprador_id end;
    return new;
  end if;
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
  new.reportado_id := new.vendedor_id;
  return new;
end $$;

-- Los moderadores solo leen las conversaciones con un reporte pendiente.
create policy "moderador lee conversaciones reportadas" on mensajes for select to authenticated
  using (es_moderador() and exists (select 1 from reportes r where r.pedido_id = mensajes.pedido_id and r.conversacion and not r.resuelto));

create function conversaciones_reportadas()
returns table (pedido_id uuid, producto text, comprador_id uuid, comprador text, vendedor text, motivos text[])
language plpgsql security definer set search_path = public as $$
begin
  if not es_moderador() then raise exception 'Solo un moderador puede revisar conversaciones'; end if;
  return query
    select p.id, m.marca || ' ' || m.modelo, p.comprador_id, c.nombre, v.nombre,
           array_agg(case when r.usuario_id = p.comprador_id then 'Comprador' else 'Vendedor' end || ' · ' || r.motivo
                     || coalesce(': ' || r.comentario, '') order by r.creado)
    from reportes r
    join pedidos p on p.id = r.pedido_id
    join productos pr on pr.id = p.producto_id
    join modelos m on m.id = pr.modelo_id
    join perfiles c on c.id = p.comprador_id
    join perfiles v on v.id = p.vendedor_id
    where r.conversacion and not r.resuelto
    group by p.id, m.marca, m.modelo, p.comprador_id, c.nombre, v.nombre
    order by min(r.creado);
end $$;

create function revisar_conversacion(p_pedido uuid) returns void
language plpgsql security definer set search_path = public as $$
begin
  if not es_moderador() then raise exception 'Solo un moderador puede revisar conversaciones'; end if;
  update reportes set resuelto = true where pedido_id = p_pedido and conversacion and not resuelto;
end $$;

revoke execute on function conversaciones_reportadas(), revisar_conversacion(uuid) from public, anon;
grant execute on function conversaciones_reportadas(), revisar_conversacion(uuid) to authenticated;

-- Realtime: la app se entera de mensajes nuevos y propuestas aceptadas (Realtime respeta las políticas de arriba).
alter publication supabase_realtime add table mensajes;

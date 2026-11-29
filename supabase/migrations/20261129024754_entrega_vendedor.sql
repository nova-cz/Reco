-- Puntos y horarios de entrega de cada vendedor: se usan en Comprar y en las preguntas rápidas del Detalle.
alter table perfiles
  add column puntos_entrega_ids uuid[] not null default '{}',
  add column horarios_entrega   text[] not null default '{}';

-- Horarios "Lun 11:00": de lunes a viernes, de 10:00 a 18:00.
alter table perfiles add constraint horarios_entrega_formato check (
  array_to_string(horarios_entrega, '|', '?') ~ '^((Lun|Mar|Mié|Jue|Vie) 1[0-8]:00(\|(Lun|Mar|Mié|Jue|Vie) 1[0-8]:00)*)?$');

grant update (puntos_entrega_ids, horarios_entrega) on perfiles to authenticated;

-- Los demás los ven en la vista pública (las columnas nuevas van al final).
create or replace view perfiles_publicos with (security_invoker = false) as
  select id, nombre, apodo, acerca_de, carrera, universidad_id, verificado, es_vendedor, reputacion, ventas_completadas,
         donde_entregas, horario, acepta_tarjeta, punto_preferido_id, creado, puntos_entrega_ids, horarios_entrega
  from perfiles;

-- El pedido debe caer en un punto y un horario que el vendedor eligió (si no ha elegido, vale cualquiera).
create or replace function crear_pedido(p_producto uuid, p_punto uuid, p_horario text)
returns uuid language plpgsql security definer set search_path = public as $$
declare prod productos; vend perfiles; pid uuid;
begin
  if auth.uid() is null then raise exception 'Inicia sesión primero'; end if;
  if not exists (select 1 from perfiles where id = auth.uid() and verificado and not suspendido) then
    raise exception 'Verifica tu cuenta de estudiante primero';
  end if;
  select * into prod from productos where id = p_producto and estado = 'publicado';
  if not found or prod.precio <= 0 then raise exception 'El equipo ya no está disponible'; end if;
  select * into vend from perfiles where id = prod.vendedor_id;
  if cardinality(vend.puntos_entrega_ids) > 0 and (p_punto is null or not p_punto = any (vend.puntos_entrega_ids)) then
    raise exception 'El vendedor no entrega en ese punto';
  end if;
  if cardinality(vend.horarios_entrega) > 0 and (p_horario is null or not p_horario = any (vend.horarios_entrega)) then
    raise exception 'El vendedor no entrega en ese horario';
  end if;
  insert into pedidos (producto_id, comprador_id, vendedor_id, monto, comision, punto_id, horario)
    values (prod.id, auth.uid(), prod.vendedor_id, prod.precio, 0, p_punto, p_horario) returning id into pid;
  return pid;
end $$;

-- Revisión de seguridad: quien modera no ve ni cierra los reportes que lo involucran.
drop policy "moderador lee reportes" on reportes;
create policy "moderador lee reportes" on reportes for select to authenticated
  using (es_moderador() and reportado_id is distinct from auth.uid());

create or replace function conversaciones_reportadas()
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
    where r.conversacion and not r.resuelto and auth.uid() not in (p.comprador_id, p.vendedor_id)
    group by p.id, m.marca, m.modelo, p.comprador_id, c.nombre, v.nombre
    order by min(r.creado);
end $$;

create or replace function revisar_conversacion(p_pedido uuid) returns void
language plpgsql security definer set search_path = public as $$
begin
  if not es_moderador() then raise exception 'Solo un moderador puede revisar conversaciones'; end if;
  if exists (select 1 from pedidos where id = p_pedido and auth.uid() in (comprador_id, vendedor_id)) then
    raise exception 'No puedes revisar un reporte de tu propio pedido';
  end if;
  update reportes set resuelto = true where pedido_id = p_pedido and conversacion and not resuelto;
end $$;

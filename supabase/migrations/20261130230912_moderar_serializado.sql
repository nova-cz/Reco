-- Revisión de seguridad: un reporte que llegara a la vez no debe quedar cerrado por la persona reportada.
create or replace function moderar_anuncio(p_producto uuid, p_aprobar boolean, p_motivo text default null)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not es_moderador() then raise exception 'Solo un moderador puede revisar anuncios'; end if;
  if p_aprobar is null then raise exception 'Indica si se aprueba o se rechaza'; end if;
  if not p_aprobar and btrim(coalesce(p_motivo, '')) = '' then raise exception 'Escribe el motivo del rechazo'; end if;
  -- Bloquea el anuncio antes de mirar sus reportes (un reporte nuevo espera en ocultar_por_reportes).
  perform 1 from productos where id = p_producto for no key update;
  if exists (select 1 from productos pr join reportes r on r.producto_id = pr.id
             where pr.id = p_producto and pr.vendedor_id = auth.uid() and not r.resuelto) then
    raise exception 'Tu anuncio tiene reportes: lo debe revisar otro moderador';
  end if;
  update productos
     set estado = case when p_aprobar then 'publicado'::estado_anuncio else 'rechazado'::estado_anuncio end,
         motivo_rechazo = case when p_aprobar then null else left(btrim(p_motivo), 200) end,
         certificado = p_aprobar and certificar
   where id = p_producto and estado = 'en_revision';
  if not found then raise exception 'El anuncio ya no está en revisión'; end if;
  update reportes set resuelto = true
   where producto_id = p_producto and not resuelto and reportado_id is distinct from auth.uid();
end $$;

-- Aprobar un anuncio que pidió certificación lo deja certificado (como en la demo sin internet).
create or replace function moderar_anuncio(p_producto uuid, p_aprobar boolean, p_motivo text default null)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not es_moderador() then raise exception 'Solo un moderador puede revisar anuncios'; end if;
  if p_aprobar is null then raise exception 'Indica si se aprueba o se rechaza'; end if;
  if not p_aprobar and btrim(coalesce(p_motivo, '')) = '' then raise exception 'Escribe el motivo del rechazo'; end if;
  update productos
     set estado = case when p_aprobar then 'publicado'::estado_anuncio else 'rechazado'::estado_anuncio end,
         motivo_rechazo = case when p_aprobar then null else left(btrim(p_motivo), 200) end,
         certificado = p_aprobar and certificar
   where id = p_producto and estado = 'en_revision';
  if not found then raise exception 'El anuncio ya no está en revisión'; end if;
  update reportes set resuelto = true where producto_id = p_producto and not resuelto;
end $$;

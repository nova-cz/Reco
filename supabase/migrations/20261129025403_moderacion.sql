-- Moderación mínima: quién modera, qué puede leer y la única forma de aprobar o rechazar.
-- Para agregar un moderador (desde el panel o la CLI, nunca desde la app):
--   insert into moderadores (usuario_id) select id from auth.users where email = '<correo>';
create table moderadores (
  usuario_id uuid primary key references auth.users(id) on delete cascade,
  creado     timestamptz not null default now()
);
alter table moderadores enable row level security;   -- sin políticas: solo la leen las funciones del servidor
revoke all on moderadores from anon, authenticated;

create function es_moderador() returns boolean language sql stable security definer set search_path = public as $$
  select exists (select 1 from moderadores where usuario_id = auth.uid())
$$;
revoke execute on function es_moderador() from public, anon;
grant execute on function es_moderador() to authenticated;

-- Además de lo que ya puede leer cualquiera, un moderador ve los anuncios en revisión (y con ellos sus fotos)
-- y los reportes.
create policy "moderador lee anuncios en revision" on productos for select to authenticated
  using (estado = 'en_revision' and es_moderador());
create policy "moderador lee reportes" on reportes for select to authenticated using (es_moderador());

create function moderar_anuncio(p_producto uuid, p_aprobar boolean, p_motivo text default null)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not es_moderador() then raise exception 'Solo un moderador puede revisar anuncios'; end if;
  if p_aprobar is null then raise exception 'Indica si se aprueba o se rechaza'; end if;
  if not p_aprobar and btrim(coalesce(p_motivo, '')) = '' then raise exception 'Escribe el motivo del rechazo'; end if;
  update productos
     set estado = case when p_aprobar then 'publicado'::estado_anuncio else 'rechazado'::estado_anuncio end,
         motivo_rechazo = case when p_aprobar then null else left(btrim(p_motivo), 200) end
   where id = p_producto and estado = 'en_revision';
  if not found then raise exception 'El anuncio ya no está en revisión'; end if;
  update reportes set resuelto = true where producto_id = p_producto and not resuelto;
end $$;
revoke execute on function moderar_anuncio(uuid, boolean, text) from public, anon;
grant execute on function moderar_anuncio(uuid, boolean, text) to authenticated;

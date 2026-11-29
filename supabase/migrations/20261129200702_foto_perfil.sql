-- Foto de perfil: la de Google al crear el perfil (o al ligar Google) y la que el estudiante elija después.
alter table perfiles
  add column avatar_url     text,
  add column avatar_elegido boolean not null default false;   -- ya la cambió o la quitó: Google no la pisa

-- Los metadatos de la cuenta los puede editar el propio usuario: solo se aceptan fotos servidas por Google.
create function avatar_de_google(p_metadatos jsonb) returns text language sql immutable as $$
  select u from (select coalesce(p_metadatos ->> 'avatar_url', p_metadatos ->> 'picture') as u) x
  where char_length(u) <= 500 and u ~ '^https://lh[0-9]\.googleusercontent\.com/[A-Za-z0-9_=/.-]+$'
$$;

create function foto_al_crear_perfil() returns trigger language plpgsql security definer set search_path = public, auth as $$
begin
  if es_cliente_jwt() then
    new.avatar_url := null;
    new.avatar_elegido := false;
  end if;
  if new.avatar_url is null then
    new.avatar_url := avatar_de_google((select raw_user_meta_data from auth.users where id = new.id));
  end if;
  return new;
end $$;
create trigger perfiles_foto_alta before insert on perfiles for each row execute function foto_al_crear_perfil();

-- Cuenta que ya existía y entra con Google por primera vez. Nunca debe impedir el inicio de sesión.
create function foto_al_ligar_google() returns trigger language plpgsql security definer set search_path = public as $$
begin
  begin
    update perfiles set avatar_url = avatar_de_google(new.raw_user_meta_data)
     where id = new.id and not avatar_elegido and avatar_url is null and avatar_de_google(new.raw_user_meta_data) is not null;
  exception when others then
    raise warning 'No se pudo copiar la foto de perfil';
  end;
  return new;
end $$;
create trigger usuarios_foto_google after update of raw_user_meta_data on auth.users
  for each row execute function foto_al_ligar_google();

-- Desde la app solo se puede quitar la foto o poner una de la propia carpeta de Storage.
create function validar_avatar() returns trigger language plpgsql security definer set search_path = public as $$
declare base text; resto text;
begin
  if es_cliente_jwt() and new.avatar_url is distinct from old.avatar_url then
    if new.avatar_url is not null then
      base := 'https://otkbruduudshhnoagadi.supabase.co/storage/v1/object/public/fotos/' || new.id::text || '/perfil/';
      resto := substr(new.avatar_url, length(base) + 1);
      if left(new.avatar_url, length(base)) <> base or resto !~ '^[A-Za-z0-9._-]+$' or position('..' in resto) > 0 then
        raise exception 'La foto debe estar en tu carpeta de Storage';
      end if;
    end if;
    new.avatar_elegido := true;
  end if;
  return new;
end $$;
create trigger perfiles_foto_valida before update of avatar_url on perfiles for each row execute function validar_avatar();

grant update (avatar_url) on perfiles to authenticated;

-- Se ve en el perfil público (la columna nueva va al final).
create or replace view perfiles_publicos with (security_invoker = false) as
  select id, nombre, apodo, acerca_de, carrera, universidad_id, verificado, es_vendedor, reputacion, ventas_completadas,
         donde_entregas, horario, acepta_tarjeta, punto_preferido_id, creado, puntos_entrega_ids, horarios_entrega, avatar_url
  from perfiles;

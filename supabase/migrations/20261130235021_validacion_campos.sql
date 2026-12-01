-- Las mismas reglas de domain/Campos.kt y ValidadorPublicacion.kt, aplicadas en la base a lo que escriben los clientes
-- (es_cliente_jwt): los scripts y el seed del proyecto no pasan por aquí. En un UPDATE solo se revisa lo que cambia,
-- para que un dato anterior no bloquee los demás.

create or replace function texto_entre(texto text, minimo int, maximo int) returns boolean language sql immutable as $$
  select texto = btrim(texto, E' \t\r\n') and char_length(texto) between minimo and maximo
     and texto !~ '[\x01-\x09\x0B-\x1F\x7F]'
$$;

-- Letras, números, espacios, saltos de línea y puntuación común: sin comillas, signos raros ni emojis.
create or replace function sin_signos_raros(texto text) returns boolean language sql immutable as $$
  select texto ~ '^[A-Za-zÀ-ÖØ-öø-ÿ0-9 \n.,;:()¿?¡!%#$+/-]*$'
$$;

create or replace function imei_con_luhn(imei text) returns boolean language sql immutable as $$
  select imei ~ '^[0-9]{15}$' and (
    select sum(case when i % 2 = 0 then (d * 2) / 10 + (d * 2) % 10 else d end) % 10 = 0
    from (select i, substr(imei, i, 1)::int d from generate_series(1, 15) i) x)
$$;

create or replace function validar_perfil() returns trigger language plpgsql set search_path = public as $$
declare nuevo boolean := tg_op = 'INSERT'; letras constant text := 'A-Za-zÀ-ÖØ-öø-ÿ';
begin
  if not es_cliente_jwt() then return new; end if;
  if nuevo or new.nombre is distinct from old.nombre then
    -- Al crear la cuenta el nombre sale del correo y puede ser una sola palabra; al editarlo, nombre y apellido.
    if new.nombre is null or char_length(new.nombre) > 60
       or new.nombre !~ ('^[' || letras || ']+( [' || letras || ']+)' || case when nuevo then '*$' else '+$' end) then
      raise exception 'Nombre no válido: solo letras, con nombre y apellido';
    end if;
  end if;
  if (nuevo or new.apodo is distinct from old.apodo) and new.apodo is not null
     and (char_length(new.apodo) not between 2 and 24
          or new.apodo !~ ('^[' || letras || '0-9_.-]+( [' || letras || '0-9_.-]+)*$')) then
    raise exception 'Apodo no válido';
  end if;
  if (nuevo or new.acerca_de is distinct from old.acerca_de) and new.acerca_de is not null
     and not texto_entre(new.acerca_de, 0, 160) then raise exception 'Acerca de ti: máximo 160 caracteres'; end if;
  if (nuevo or new.carrera is distinct from old.carrera) and new.carrera is not null
     and not texto_entre(new.carrera, 0, 80) then raise exception 'Carrera no válida'; end if;
  if (nuevo or new.telefono is distinct from old.telefono) and new.telefono is not null
     and new.telefono !~ '^[0-9]{10}$' then raise exception 'El teléfono debe tener 10 dígitos'; end if;
  if (nuevo or new.clabe_simulada is distinct from old.clabe_simulada) and new.clabe_simulada is not null
     and new.clabe_simulada !~ '^[0-9]{18}$' then raise exception 'La CLABE debe tener 18 dígitos'; end if;
  if (nuevo or new.donde_entregas is distinct from old.donde_entregas) and new.donde_entregas is not null
     and char_length(new.donde_entregas) > 600 then raise exception 'Texto de entrega demasiado largo'; end if;
  if (nuevo or new.horario is distinct from old.horario) and new.horario is not null
     and char_length(new.horario) > 300 then raise exception 'Texto de horario demasiado largo'; end if;
  return new;
end $$;
create trigger perfiles_validar before insert or update on perfiles for each row execute function validar_perfil();

create or replace function validar_anuncio() returns trigger language plpgsql security definer set search_path = public as $$
declare m modelos; revisar boolean;
begin
  if not es_cliente_jwt() or new.estado not in ('en_revision', 'publicado') then return new; end if;
  -- Al crear, al cambiar el contenido o al (re)enviar a revisión; pausar, reanudar o moderar no vuelven a revisarlo.
  if tg_op = 'INSERT' then revisar := true;
  else revisar := (new.modelo_id, new.color, new.salud_bateria, new.imei, new.accesorios, new.descripcion, new.precio)
                    is distinct from
                  (old.modelo_id, old.color, old.salud_bateria, old.imei, old.accesorios, old.descripcion, old.precio)
                  or (old.estado in ('borrador', 'rechazado') and new.estado = 'en_revision');
  end if;
  if not revisar then return new; end if;
  select * into m from modelos where id = new.modelo_id;
  if new.descripcion is null or not texto_entre(new.descripcion, 20, 500) then
    raise exception 'La descripción debe tener de 20 a 500 caracteres';
  end if;
  if new.precio is null or new.precio < (m.precio_referencia * 30) / 100 or new.precio > m.precio_referencia then
    raise exception 'El precio está fuera del rango permitido';
  end if;
  if m.categoria in ('laptops', 'celulares', 'tablets', 'audio', 'accesorios')
     and (new.salud_bateria is null or new.salud_bateria not between 1 and 100) then
    raise exception 'Falta la salud de la batería (1 a 100)';
  end if;
  if new.imei is null or (m.categoria in ('celulares', 'tablets') and not imei_con_luhn(new.imei))
     or (m.categoria not in ('celulares', 'tablets') and new.imei !~ '^[A-Za-z0-9]{6,20}$') then
    raise exception 'IMEI o número de serie no válido';
  end if;
  if new.color is null or not texto_entre(new.color, 1, 40) then raise exception 'Color no válido'; end if;
  if cardinality(new.accesorios) > 10 or exists (select 1 from unnest(new.accesorios) a where not texto_entre(a, 1, 30)) then
    raise exception 'Accesorios no válidos';
  end if;
  return new;
end $$;
-- El nombre hace que corra después de productos_estado (orden alfabético), con el estado ya definitivo.
create trigger productos_validar_datos before insert or update on productos for each row execute function validar_anuncio();

create or replace function validar_motivo_rechazo() returns trigger language plpgsql set search_path = public as $$
begin
  if es_cliente_jwt() and new.motivo_rechazo is not null and new.motivo_rechazo is distinct from old.motivo_rechazo
     and not (texto_entre(new.motivo_rechazo, 5, 200) and sin_signos_raros(new.motivo_rechazo)) then
    raise exception 'El motivo debe tener de 5 a 200 caracteres, sin comillas, emojis ni signos raros';
  end if;
  return new;
end $$;
create trigger productos_validar_motivo before update on productos for each row execute function validar_motivo_rechazo();

create or replace function validar_reporte() returns trigger language plpgsql set search_path = public as $$
begin
  if not es_cliente_jwt() then return new; end if;
  new.comentario := nullif(btrim(coalesce(new.comentario, ''), E' \t\r\n'), '');
  if new.comentario is null and new.motivo = 'Otro' then raise exception 'Explica qué pasó'; end if;
  if new.comentario is not null and not (texto_entre(new.comentario, 10, 500) and sin_signos_raros(new.comentario)) then
    raise exception 'El comentario debe tener de 10 a 500 caracteres, sin comillas, emojis ni signos raros';
  end if;
  if not (texto_entre(new.motivo, 1, 80) and sin_signos_raros(new.motivo)) then raise exception 'Motivo no válido'; end if;
  return new;
end $$;
create trigger reportes_validar before insert on reportes for each row execute function validar_reporte();

create or replace function validar_calificacion() returns trigger language plpgsql set search_path = public as $$
begin
  if not es_cliente_jwt() then return new; end if;
  new.comentario := nullif(btrim(coalesce(new.comentario, ''), E' \t\r\n'), '');
  if new.comentario is not null and not texto_entre(new.comentario, 5, 200) then
    raise exception 'El comentario debe tener de 5 a 200 caracteres';
  end if;
  if cardinality(new.etiquetas) > 6 or exists (select 1 from unnest(new.etiquetas) e where not texto_entre(e, 1, 30)) then
    raise exception 'Etiquetas no válidas';
  end if;
  return new;
end $$;
create trigger calificaciones_validar before insert on calificaciones for each row execute function validar_calificacion();

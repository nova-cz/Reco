-- Ajustes de validacion_campos: en SQL un NULL hacía que la comparación no fallara, así que se aceptaban listas con
-- elementos nulos o anidadas; y un número de serie en minúsculas se saltaba la lista de bloqueados (la app los manda en
-- mayúsculas).
create or replace function lista_valida(lista text[], maximo int) returns boolean language sql immutable as $$
  select lista is not null and coalesce(array_ndims(lista), 1) = 1 and cardinality(lista) <= maximo
     and not exists (select 1 from unnest(lista) x where texto_entre(x, 1, 30) is not true)
$$;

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
     or (m.categoria not in ('celulares', 'tablets') and new.imei !~ '^[A-Z0-9]{6,20}$') then
    raise exception 'IMEI o número de serie no válido';
  end if;
  if new.color is null or not texto_entre(new.color, 1, 40) then raise exception 'Color no válido'; end if;
  if not lista_valida(new.accesorios, 10) then
    raise exception 'Accesorios no válidos';
  end if;
  return new;
end $$;

create or replace function validar_calificacion() returns trigger language plpgsql set search_path = public as $$
begin
  if not es_cliente_jwt() then return new; end if;
  new.comentario := nullif(btrim(coalesce(new.comentario, ''), E' \t\r\n'), '');
  if new.comentario is not null and not texto_entre(new.comentario, 5, 200) then
    raise exception 'El comentario debe tener de 5 a 200 caracteres';
  end if;
  if not lista_valida(new.etiquetas, 6) then
    raise exception 'Etiquetas no válidas';
  end if;
  return new;
end $$;

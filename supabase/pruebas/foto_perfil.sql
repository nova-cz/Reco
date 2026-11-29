-- La foto de Google se guarda al crear el perfil (o al ligar Google) y el estudiante puede cambiarla, solo por una
-- foto suya.
do $prueba$
declare
  google uuid := gen_random_uuid(); correo uuid := gen_random_uuid(); trampa uuid := gen_random_uuid(); uni uuid;
  foto text := 'https://lh3.googleusercontent.com/a/ACg8ocPrueba_-123=s96-c';
  base text := 'https://otkbruduudshhnoagadi.supabase.co/storage/v1/object/public/fotos/';
begin
  select id into uni from universidades limit 1;
  insert into auth.users (instance_id, id, aud, role, email, raw_user_meta_data) values
    ('00000000-0000-0000-0000-000000000000', google, 'authenticated', 'authenticated', google || '@example.invalid',
       json_build_object('picture', foto, 'name', 'Con Google')),
    ('00000000-0000-0000-0000-000000000000', correo, 'authenticated', 'authenticated', correo || '@example.invalid', '{}'),
    ('00000000-0000-0000-0000-000000000000', trampa, 'authenticated', 'authenticated', trampa || '@example.invalid',
       '{"avatar_url":"https://malo.example.com/rastreo.png"}');

  execute 'set local role authenticated';
  perform set_config('request.jwt.claims', json_build_object('sub', google, 'role', 'authenticated')::text, true);
  insert into perfiles (id, nombre, avatar_url) values (google, 'Con Google', 'https://malo.example.com/x.png');
  assert (select avatar_url = foto from perfiles where id = google), 'no tomó la foto de Google al crear el perfil';
  perform set_config('request.jwt.claims', json_build_object('sub', correo, 'role', 'authenticated')::text, true);
  insert into perfiles (id, nombre) values (correo, 'Con correo');
  assert (select avatar_url is null from perfiles where id = correo), 'sin Google no hay foto';
  perform set_config('request.jwt.claims', json_build_object('sub', trampa, 'role', 'authenticated')::text, true);
  insert into perfiles (id, nombre) values (trampa, 'Trampa');
  assert (select avatar_url is null from perfiles where id = trampa), 'aceptó una foto de otro sitio desde los metadatos';

  -- Ligar Google a una cuenta que ya existía le pone la foto.
  execute 'reset role';
  perform set_config('request.jwt.claims', '', true);
  update auth.users set raw_user_meta_data = json_build_object('avatar_url', foto) where id = correo;
  assert (select avatar_url = foto from perfiles where id = correo), 'al ligar Google no tomó la foto';

  -- El estudiante la cambia por una de su carpeta; no por una ajena ni externa.
  execute 'set local role authenticated';
  perform set_config('request.jwt.claims', json_build_object('sub', correo, 'role', 'authenticated')::text, true);
  begin
    update perfiles set avatar_url = 'https://malo.example.com/x.png' where id = correo;
    raise exception 'FALLA: aceptó una URL externa';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;
  begin
    update perfiles set avatar_url = base || google || '/perfil/a.jpg' where id = correo;
    raise exception 'FALLA: aceptó la carpeta de otro';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;
  begin
    update perfiles set avatar_url = base || correo || '/perfil/../../x.jpg' where id = correo;
    raise exception 'FALLA: aceptó una ruta con ..';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;
  begin
    update perfiles set avatar_elegido = false where id = correo;
    raise exception 'FALLA: cambió avatar_elegido';
  exception when insufficient_privilege then null; end;
  update perfiles set avatar_url = base || correo || '/perfil/abc123.jpg' where id = correo;
  assert (select avatar_url like '%/perfil/abc123.jpg' from perfiles where id = correo), 'no guardó su foto';
  assert (select avatar_url like '%/perfil/abc123.jpg' from perfiles_publicos where id = correo), 'la vista pública no la muestra';

  -- Volver a entrar con Google no pisa lo que eligió, ni si la quitó.
  execute 'reset role';
  perform set_config('request.jwt.claims', '', true);
  update auth.users set raw_user_meta_data = json_build_object('picture', foto, 'x', 1) where id = correo;
  assert (select avatar_url like '%/perfil/abc123.jpg' from perfiles where id = correo), 'Google pisó su foto';
  execute 'set local role authenticated';
  perform set_config('request.jwt.claims', json_build_object('sub', google, 'role', 'authenticated')::text, true);
  update perfiles set avatar_url = null where id = google;
  execute 'reset role';
  perform set_config('request.jwt.claims', '', true);
  update auth.users set raw_user_meta_data = json_build_object('picture', foto, 'x', 2) where id = google;
  assert (select avatar_url is null from perfiles where id = google), 'regresó una foto que había quitado';

  raise exception 'PRUEBAS_OK';
end
$prueba$;

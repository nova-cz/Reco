-- La contraseña escrita antes de confirmar el correo no sirve después: quien confirma con el código pone la suya.
do $prueba$
declare
  pendiente uuid := gen_random_uuid(); directo uuid := gen_random_uuid();
begin
  -- Registro que espera confirmación (se le mandó un código).
  insert into auth.users (instance_id, id, aud, role, email, encrypted_password, confirmation_sent_at)
    values ('00000000-0000-0000-0000-000000000000', pendiente, 'authenticated', 'authenticated',
            pendiente || '@example.invalid', 'clave-de-quien-registro', now());
  -- Reenviar el código no toca la contraseña.
  update auth.users set confirmation_sent_at = now() where id = pendiente;
  assert (select encrypted_password = 'clave-de-quien-registro' from auth.users where id = pendiente), 'se borró antes de confirmar';
  update auth.users set email_confirmed_at = now() where id = pendiente;
  assert (select coalesce(encrypted_password, '') = '' from auth.users where id = pendiente),
    'la contraseña previa a la confirmación sigue sirviendo';
  -- La que se pone ya confirmada se queda, también si luego cambian otras cosas.
  update auth.users set encrypted_password = 'clave-nueva' where id = pendiente;
  update auth.users set last_sign_in_at = now(), email_confirmed_at = now() where id = pendiente;
  assert (select encrypted_password = 'clave-nueva' from auth.users where id = pendiente), 'se borró una contraseña ya confirmada';

  -- Sin confirmación de correo (no se manda código) el registro conserva su contraseña.
  insert into auth.users (instance_id, id, aud, role, email, encrypted_password)
    values ('00000000-0000-0000-0000-000000000000', directo, 'authenticated', 'authenticated',
            directo || '@example.invalid', 'clave-directa');
  update auth.users set email_confirmed_at = now() where id = directo;
  assert (select encrypted_password = 'clave-directa' from auth.users where id = directo), 'se borró un registro directo';

  raise exception 'PRUEBAS_OK';
end
$prueba$;

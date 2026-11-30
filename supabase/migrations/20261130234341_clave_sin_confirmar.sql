-- Alguien podía registrar un correo ajeno con su propia contraseña: no podía entrar sin el código, pero cuando el dueño
-- del correo confirmaba (al registrarse, pedir un código o recuperar la cuenta) esa contraseña quedaba sirviendo.
-- Al confirmarse con el código se borra la contraseña escrita antes; la app guarda enseguida la de quien confirmó.
-- Los registros sin confirmación de correo (no se manda código) no cambian.
create or replace function public.descartar_clave_sin_confirmar()
returns trigger language plpgsql security definer set search_path = '' as $$
begin
  new.encrypted_password := '';
  return new;
end $$;

revoke all on function public.descartar_clave_sin_confirmar() from public, anon, authenticated;

drop trigger if exists reco_clave_sin_confirmar on auth.users;
create trigger reco_clave_sin_confirmar before update on auth.users
  for each row
  when (old.email_confirmed_at is null and new.email_confirmed_at is not null and old.confirmation_sent_at is not null)
  execute function public.descartar_clave_sin_confirmar();

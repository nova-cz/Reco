-- Solo quien está en `moderadores` ve los anuncios en revisión y los aprueba o rechaza.
do $prueba$
declare
  vendedor uuid := gen_random_uuid(); moderador uuid := gen_random_uuid(); otro uuid := gen_random_uuid();
  r1 uuid := gen_random_uuid(); r2 uuid := gen_random_uuid(); r3 uuid := gen_random_uuid();
  uni uuid; modelo uuid; equipo uuid := gen_random_uuid(); u uuid; fila productos;
begin
  select id into uni from universidades limit 1;
  select id into modelo from modelos where categoria = 'laptops' and precio_referencia between 5000 and 16000 limit 1;
  insert into auth.users (instance_id, id, aud, role, email)
    select '00000000-0000-0000-0000-000000000000', x, 'authenticated', 'authenticated', x || '@example.invalid'
    from unnest(array[vendedor, moderador, otro, r1, r2, r3]) x;
  insert into perfiles (id, nombre, universidad_id, verificado, es_vendedor)
    select x, 'Prueba', uni, true, x = vendedor from unnest(array[vendedor, moderador, otro, r1, r2, r3]) x;
  insert into moderadores (usuario_id) values (moderador);
  insert into productos (id, vendedor_id, modelo_id, color, grado, imei, precio, estado, certificar, salud_bateria, descripcion)
    values (equipo, vendedor, modelo, 'Negro', 'A', 'PRUEBAMOD1', 5000, 'en_revision', true, 90, 'Equipo de prueba para la moderación.');
  insert into productos (vendedor_id, modelo_id, color, grado, imei, precio, estado)
    select vendedor, modelo, 'Negro', 'A', 'PRUEBAMOD' || n, 5000, 'publicado' from generate_series(2, 4) n;
  insert into fotos (producto_id, url, orden, es_portada) values (equipo, 'https://ejemplo.invalid/1.jpg', 0, true);

  execute 'set local role authenticated';
  -- Un estudiante cualquiera no puede ni ver ni decidir.
  perform set_config('request.jwt.claims', json_build_object('sub', otro, 'role', 'authenticated')::text, true);
  assert not es_moderador(), 'un estudiante no es moderador';
  assert not exists (select 1 from productos where id = equipo), 'no debe ver anuncios ajenos en revisión';
  begin
    perform moderar_anuncio(equipo, true);
    raise exception 'FALLA: aprobó sin ser moderador';
  exception when others then
    if sqlerrm like 'FALLA:%' then raise; end if;
    assert sqlerrm like '%moderador%', sqlerrm;
  end;
  begin
    insert into moderadores (usuario_id) values (otro);
    raise exception 'FALLA: se hizo moderador solo';
  exception when insufficient_privilege then null;
  end;
  -- El vendedor tampoco aprueba lo suyo.
  perform set_config('request.jwt.claims', json_build_object('sub', vendedor, 'role', 'authenticated')::text, true);
  begin
    update productos set estado = 'publicado' where id = equipo;
    raise exception 'FALLA: el vendedor se aprobó';
  exception when others then
    if sqlerrm like 'FALLA:%' then raise; end if;
  end;

  perform set_config('request.jwt.claims', json_build_object('sub', moderador, 'role', 'authenticated')::text, true);
  assert es_moderador(), 'el moderador no se reconoce';
  assert exists (select 1 from productos where id = equipo), 'el moderador no ve el anuncio en revisión';
  assert exists (select 1 from fotos where producto_id = equipo), 'el moderador no ve sus fotos';
  begin
    perform moderar_anuncio(equipo, false, '   ');
    raise exception 'FALLA: rechazó sin motivo';
  exception when others then
    if sqlerrm like 'FALLA:%' then raise; end if;
    assert sqlerrm like '%motivo%', sqlerrm;
  end;
  perform moderar_anuncio(equipo, false, ' Fotos borrosas ');
  begin
    perform moderar_anuncio(equipo, true);
    raise exception 'FALLA: decidió dos veces';
  exception when others then
    if sqlerrm like 'FALLA:%' then raise; end if;
    assert sqlerrm like '%revisión%', sqlerrm;
  end;

  -- El vendedor corrige y reenvía; se aprueba aunque ya tenga 3 activos y se limpia el motivo.
  execute 'reset role';
  select * into fila from productos where id = equipo;
  assert fila.estado = 'rechazado' and fila.motivo_rechazo = 'Fotos borrosas', 'no quedó rechazado con motivo';
  update productos set estado = 'en_revision' where id = equipo;
  execute 'set local role authenticated';
  perform moderar_anuncio(equipo, true);
  execute 'reset role';
  select * into fila from productos where id = equipo;
  assert fila.estado = 'publicado' and fila.motivo_rechazo is null, 'no quedó publicado y sin motivo';
  assert fila.certificado, 'pidió certificación y se aprobó: debe quedar certificado';

  -- 3 reportes lo regresan; al aprobarlo quedan resueltos y un reporte nuevo no basta para ocultarlo.
  execute 'set local role authenticated';
  foreach u in array array[r1, r2, r3] loop
    perform set_config('request.jwt.claims', json_build_object('sub', u, 'role', 'authenticated')::text, true);
    insert into reportes (producto_id, usuario_id, motivo) values (equipo, u, 'Parece falso');
  end loop;
  perform set_config('request.jwt.claims', json_build_object('sub', moderador, 'role', 'authenticated')::text, true);
  assert (select count(*) = 3 from reportes where producto_id = equipo and not resuelto), 'el moderador no ve los reportes';
  perform moderar_anuncio(equipo, true);
  perform set_config('request.jwt.claims', json_build_object('sub', r1, 'role', 'authenticated')::text, true);
  insert into reportes (producto_id, usuario_id, motivo) values (equipo, r1, 'Parece falso');
  execute 'reset role';
  assert (select estado = 'publicado' from productos where id = equipo), 'un solo reporte nuevo no debe ocultarlo';

  -- Conflicto de interés: quien modera no cierra los reportes contra su propio anuncio (ni aprobando ni rechazando).
  insert into moderadores (usuario_id) values (vendedor);
  update productos set estado = 'en_revision' where id = equipo;
  insert into reportes (producto_id, usuario_id, motivo) values (equipo, r2, 'Parece robado o falso');
  execute 'set local role authenticated';
  perform set_config('request.jwt.claims', json_build_object('sub', vendedor, 'role', 'authenticated')::text, true);
  begin
    perform moderar_anuncio(equipo, true);
    raise exception 'FALLA: aprobó su anuncio reportado';
  exception when others then
    if sqlerrm like 'FALLA:%' then raise; end if;
    assert sqlerrm like '%otro moderador%', sqlerrm;
  end;
  begin
    perform moderar_anuncio(equipo, false, 'x');
    raise exception 'FALLA: rechazó su anuncio reportado';
  exception when others then
    if sqlerrm like 'FALLA:%' then raise; end if;
    assert sqlerrm like '%otro moderador%', sqlerrm;
  end;
  perform set_config('request.jwt.claims', json_build_object('sub', moderador, 'role', 'authenticated')::text, true);
  assert (select count(*) >= 1 from reportes where producto_id = equipo and not resuelto), 'los reportes deben seguir pendientes';
  perform moderar_anuncio(equipo, true);
  execute 'reset role';
  assert not exists (select 1 from reportes where producto_id = equipo and not resuelto), 'otro moderador sí los cierra';

  execute 'set local role anon';
  begin
    perform es_moderador();
    raise exception 'FALLA: anon ejecuta es_moderador';
  exception when insufficient_privilege then null;
  end;
  execute 'reset role';

  raise exception 'PRUEBAS_OK';
end
$prueba$;

-- Reportes de anuncios, perfiles y pedidos: con 3 estudiantes distintos el anuncio vuelve a revisión.
do $prueba$
declare
  vendedor uuid := gen_random_uuid(); r1 uuid := gen_random_uuid(); r2 uuid := gen_random_uuid(); r3 uuid := gen_random_uuid();
  sin_verificar uuid := gen_random_uuid(); uni uuid; modelo uuid;
  a uuid := gen_random_uuid(); b uuid := gen_random_uuid(); c uuid := gen_random_uuid(); d uuid := gen_random_uuid(); e uuid := gen_random_uuid();
  pedido uuid; fila reportes;
begin
  select id into uni from universidades limit 1;
  select id into modelo from modelos where categoria = 'laptops' limit 1;
  insert into auth.users (instance_id, id, aud, role, email)
    select '00000000-0000-0000-0000-000000000000', u, 'authenticated', 'authenticated', u || '@example.invalid'
    from unnest(array[vendedor, r1, r2, r3, sin_verificar]) u;
  insert into perfiles (id, nombre, universidad_id, verificado, es_vendedor)
    select u, 'Prueba', uni, u <> sin_verificar, u = vendedor from unnest(array[vendedor, r1, r2, r3, sin_verificar]) u;
  -- 4 anuncios activos (como los vendedores de la carga inicial) y uno pausado.
  insert into productos (id, vendedor_id, modelo_id, color, grado, imei, precio, estado)
    select x.id, vendedor, modelo, 'Negro', 'A', 'PRUEBAREP' || x.n, 5000, x.estado::estado_anuncio
    from (values (a, 1, 'publicado'), (b, 2, 'publicado'), (c, 3, 'publicado'), (d, 4, 'publicado'), (e, 5, 'pausado')) x(id, n, estado);

  execute 'set local role authenticated';
  perform set_config('request.jwt.claims', json_build_object('sub', sin_verificar, 'role', 'authenticated')::text, true);
  begin
    insert into reportes (producto_id, usuario_id, motivo) values (a, sin_verificar, 'Parece falso');
    raise exception 'FALLA: reportó una cuenta sin verificar';
  exception when insufficient_privilege then null;
  end;

  perform set_config('request.jwt.claims', json_build_object('sub', vendedor, 'role', 'authenticated')::text, true);
  begin
    insert into reportes (producto_id, usuario_id, motivo) values (a, vendedor, 'Parece falso');
    raise exception 'FALLA: el vendedor se reportó a sí mismo';
  exception when others then
    if sqlerrm like 'FALLA:%' then raise; end if;
  end;

  perform set_config('request.jwt.claims', json_build_object('sub', r1, 'role', 'authenticated')::text, true);
  insert into reportes (producto_id, usuario_id, motivo, comentario, resuelto) values (a, r1, 'No es lo anunciado', 'Pantalla rota', true);
  select * into fila from reportes where producto_id = a and usuario_id = r1;
  assert fila.vendedor_id = vendedor and not fila.resuelto, 'el servidor debe llenar el vendedor y dejarlo sin resolver';
  begin
    insert into reportes (producto_id, usuario_id, motivo) values (a, r1, 'Parece falso');
    raise exception 'FALLA: la misma persona reportó dos veces';
  exception when unique_violation then null;
  end;

  perform set_config('request.jwt.claims', json_build_object('sub', r2, 'role', 'authenticated')::text, true);
  insert into reportes (producto_id, usuario_id, motivo) values (a, r2, 'Parece falso');
  -- Un reporte del perfil en general no cuenta contra ningún anuncio.
  perform set_config('request.jwt.claims', json_build_object('sub', r3, 'role', 'authenticated')::text, true);
  insert into reportes (vendedor_id, usuario_id, motivo) values (vendedor, r3, 'Parece falso');
  execute 'reset role';
  assert (select estado = 'publicado' from productos where id = a), 'con 2 reportes sigue publicado';

  execute 'set local role authenticated';
  insert into reportes (producto_id, usuario_id, motivo) values (a, r3, 'Parece falso');
  execute 'reset role';
  assert (select estado = 'en_revision' from productos where id = a), 'con 3 reportes debe volver a revisión';

  -- Un anuncio pausado con 3 reportes no se activa solo (así no se salta el límite de anuncios)...
  execute 'set local role authenticated';
  perform set_config('request.jwt.claims', json_build_object('sub', r1, 'role', 'authenticated')::text, true);
  insert into reportes (producto_id, usuario_id, motivo) values (e, r1, 'Parece falso');
  perform set_config('request.jwt.claims', json_build_object('sub', r2, 'role', 'authenticated')::text, true);
  insert into reportes (producto_id, usuario_id, motivo) values (e, r2, 'Parece falso');
  perform set_config('request.jwt.claims', json_build_object('sub', r3, 'role', 'authenticated')::text, true);
  insert into reportes (producto_id, usuario_id, motivo) values (e, r3, 'Parece falso');
  execute 'reset role';
  assert (select estado = 'pausado' from productos where id = e), 'el pausado se queda pausado';

  -- ...y el límite de 3 activos sigue valiendo para el vendedor.
  execute 'set local role authenticated';
  perform set_config('request.jwt.claims', json_build_object('sub', vendedor, 'role', 'authenticated')::text, true);
  begin
    update productos set estado = 'publicado' where id = e;
    raise exception 'FALLA: el vendedor pasó de 3 anuncios activos';
  exception when others then
    if sqlerrm like 'FALLA:%' then raise; end if;
    assert sqlerrm like '%3 anuncios%', sqlerrm;
  end;
  -- Con lugar libre, reactivarlo no lo publica: lo manda a revisión.
  execute 'reset role';
  update productos set estado = 'pausado' where id in (a, b, c);
  execute 'set local role authenticated';
  update productos set estado = 'publicado' where id = e;
  execute 'reset role';
  assert (select estado = 'en_revision' from productos where id = e), 'el reportado debe ir a revisión al reactivarlo';
  -- Uno sin reportes sí se reactiva directo.
  execute 'set local role authenticated';
  update productos set estado = 'publicado' where id = b;
  execute 'reset role';
  assert (select estado = 'publicado' from productos where id = b), 'un anuncio sin reportes se reactiva';
  perform set_config('request.jwt.claims', '', true);   -- cambio hecho desde el panel
  update productos set estado = 'publicado' where id = c;

  -- Reportar un pedido: solo quien compró; el servidor llena equipo y vendedor.
  perform set_config('request.jwt.claims', json_build_object('sub', r1, 'role', 'authenticated')::text, true);
  pedido := crear_pedido(c, null, 'Lun 11:00');
  insert into reportes (pedido_id, usuario_id, motivo) values (pedido, r1, 'No se presentó a la entrega');
  select * into fila from reportes where pedido_id = pedido;
  assert fila.producto_id = c and fila.vendedor_id = vendedor, 'el reporte del pedido debe apuntar al equipo y al vendedor';
  perform set_config('request.jwt.claims', json_build_object('sub', r2, 'role', 'authenticated')::text, true);
  begin
    insert into reportes (pedido_id, usuario_id, motivo) values (pedido, r2, 'Parece falso');
    raise exception 'FALLA: reportó un pedido ajeno';
  exception when others then
    if sqlerrm like 'FALLA:%' then raise; end if;
    assert sqlerrm like '%tus pedidos%', sqlerrm;
  end;
  execute 'reset role';

  raise exception 'PRUEBAS_OK';
end
$prueba$;

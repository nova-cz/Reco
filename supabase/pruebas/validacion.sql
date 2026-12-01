-- La base rechaza lo que la app no deja escribir (solo a clientes; los scripts del proyecto no pasan por aquí).
do $prueba$
declare
  v uuid := gen_random_uuid(); c uuid := gen_random_uuid(); uni uuid; laptop uuid; cel uuid; ref int; ref_cel int; punto uuid;
  equipo uuid := gen_random_uuid(); pedido uuid; q text;
  -- Cada sentencia debe fallar; si pasa, la prueba falla y dice cuál.
  malas text[];
begin
  select id into uni from universidades limit 1;
  select id, precio_referencia into laptop, ref from modelos where categoria = 'laptops' limit 1;
  select id, precio_referencia into cel, ref_cel from modelos where categoria = 'celulares' limit 1;
  select id into punto from puntos_entrega order by nombre limit 1;
  insert into auth.users (instance_id, id, aud, role, email)
    select '00000000-0000-0000-0000-000000000000', u, 'authenticated', 'authenticated', u || '@example.invalid' from unnest(array[v, c]) u;
  insert into perfiles (id, nombre, universidad_id, verificado, es_vendedor)
    values (v, 'Vendedora Prueba', uni, true, true), (c, 'Estudiante', uni, true, false);

  perform set_config('request.jwt.claims', json_build_object('sub', v, 'role', 'authenticated')::text, true);
  execute 'set local role authenticated';

  update perfiles set nombre = 'María José Ñúñez', apodo = 'Andy_Retro', acerca_de = 'Todo probado.', telefono = '2221234567',
    clabe_simulada = '012180012345678914', carrera = 'Ing. Civil' where id = v;
  malas := array[
    format($q$update perfiles set nombre = 'Maria2 Lopez' where id = %L$q$, v),
    format($q$update perfiles set nombre = 'Maria' where id = %L$q$, v),
    format($q$update perfiles set nombre = ' Maria Lopez' where id = %L$q$, v),
    format($q$update perfiles set apodo = 'Va"le' where id = %L$q$, v),
    format($q$update perfiles set apodo = 'a' where id = %L$q$, v),
    format($q$update perfiles set acerca_de = repeat('a', 161) where id = %L$q$, v),
    format($q$update perfiles set telefono = '222 123 4567' where id = %L$q$, v),
    format($q$update perfiles set clabe_simulada = '123' where id = %L$q$, v),
    -- Anuncio: descripción, precio, batería, IMEI o serie y color.
    format($q$insert into productos (vendedor_id, modelo_id, color, grado, salud_bateria, imei, precio, estado, descripcion) values (%L, %L, 'Negro', 'A', 90, 'SERIE123456', %s, 'en_revision', 'corta')$q$, v, laptop, ref),
    format($q$insert into productos (vendedor_id, modelo_id, color, grado, salud_bateria, imei, precio, estado) values (%L, %L, 'Negro', 'A', 90, 'SERIE123456', %s, 'en_revision')$q$, v, laptop, ref),
    format($q$insert into productos (vendedor_id, modelo_id, color, grado, salud_bateria, imei, precio, estado, descripcion) values (%L, %L, 'Negro', 'A', 90, 'SERIE123456', %s, 'en_revision', 'Una descripción suficientemente larga.')$q$, v, laptop, ref + 1),
    format($q$insert into productos (vendedor_id, modelo_id, color, grado, salud_bateria, imei, precio, estado, descripcion) values (%L, %L, 'Negro', 'A', 90, 'SERIE123456', %s, 'en_revision', 'Una descripción suficientemente larga.')$q$, v, laptop, ref * 30 / 100 - 1),
    format($q$insert into productos (vendedor_id, modelo_id, color, grado, imei, precio, estado, descripcion) values (%L, %L, 'Negro', 'A', 'SERIE123456', %s, 'en_revision', 'Una descripción suficientemente larga.')$q$, v, laptop, ref),
    format($q$insert into productos (vendedor_id, modelo_id, color, grado, salud_bateria, imei, precio, estado, descripcion) values (%L, %L, 'Negro', 'A', 90, 'AB-1', %s, 'en_revision', 'Una descripción suficientemente larga.')$q$, v, laptop, ref),
    format($q$insert into productos (vendedor_id, modelo_id, color, grado, salud_bateria, imei, precio, estado, descripcion) values (%L, %L, 'Negro', 'A', 90, '490154203237519', %s, 'en_revision', 'Una descripción suficientemente larga.')$q$, v, cel, ref_cel),
    -- Serie en minúsculas (se saltaría la lista de bloqueados), accesorios nulos o anidados.
    format($q$insert into productos (vendedor_id, modelo_id, color, grado, salud_bateria, imei, precio, estado, descripcion, accesorios) values (%L, %L, 'Negro', 'A', 90, 'serie123456', %s, 'en_revision', 'Una descripción suficientemente larga.', array['Cargador'])$q$, v, laptop, ref),
    format($q$insert into productos (vendedor_id, modelo_id, color, grado, salud_bateria, imei, precio, estado, descripcion, accesorios) values (%L, %L, 'Negro', 'A', 90, 'SERIE123456', %s, 'en_revision', 'Una descripción suficientemente larga.', array['Cargador', null]::text[])$q$, v, laptop, ref),
    format($q$insert into productos (vendedor_id, modelo_id, color, grado, salud_bateria, imei, precio, estado, descripcion, accesorios) values (%L, %L, 'Negro', 'A', 90, 'SERIE123456', %s, 'en_revision', 'Una descripción suficientemente larga.', array[array['Caja'], array['Funda']])$q$, v, laptop, ref)
  ];
  foreach q in array malas loop
    begin
      execute q;
      raise exception 'FALLA: la base aceptó: %', q;
    exception when others then
      if sqlerrm like 'FALLA:%' then raise; end if;
    end;
  end loop;

  insert into productos (id, vendedor_id, modelo_id, color, grado, salud_bateria, imei, precio, estado, descripcion)
    values (equipo, v, cel, 'Negro', 'A', 90, '490154203237518', ref_cel, 'en_revision', 'Una descripción suficientemente larga.');

  -- Reportes y calificaciones.
  perform set_config('request.jwt.claims', json_build_object('sub', c, 'role', 'authenticated')::text, true);
  execute 'reset role';
  update productos set estado = 'publicado' where id = equipo;
  execute 'set local role authenticated';
  pedido := crear_pedido(equipo, punto, 'Lun 11:00');
  execute 'reset role';
  update pedidos set estado = 'liberado' where id = pedido;
  execute 'set local role authenticated';
  malas := array[
    format($q$insert into reportes (vendedor_id, usuario_id, motivo, comentario) values (%L, %L, 'Otro', 'feo')$q$, v, c),
    format($q$insert into reportes (vendedor_id, usuario_id, motivo) values (%L, %L, 'Otro')$q$, v, c),
    format($q$insert into reportes (vendedor_id, usuario_id, motivo, comentario) values (%L, %L, 'Otro', 'Me dijo "paga ya" ayer')$q$, v, c),
    format($q$insert into calificaciones (pedido_id, estrellas, comentario) values (%L, 2, 'mal')$q$, pedido),
    format($q$insert into calificaciones (pedido_id, estrellas, comentario) values (%L, 5, repeat('a', 201))$q$, pedido),
    format($q$insert into calificaciones (pedido_id, estrellas, etiquetas) values (%L, 5, array['Amable', null]::text[])$q$, pedido),
    format($q$insert into calificaciones (pedido_id, estrellas, etiquetas) values (%L, 5, array[array['Amable'], array['Puntual']])$q$, pedido)
  ];
  foreach q in array malas loop
    begin
      execute q;
      raise exception 'FALLA: la base aceptó: %', q;
    exception when others then
      if sqlerrm like 'FALLA:%' then raise; end if;
    end;
  end loop;
  insert into reportes (vendedor_id, usuario_id, motivo, comentario) values (v, c, 'Otro', 'Me pidió pagar por fuera: $200.');
  insert into calificaciones (pedido_id, estrellas, comentario) values (pedido, 5, '');

  raise exception 'PRUEBAS_OK';
end
$prueba$;

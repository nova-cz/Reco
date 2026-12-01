-- Chat de un pedido: solo sus dos partes; cambios solo entre las opciones del vendedor; se cierra al confirmar o
-- cancelar; los moderadores solo ven las conversaciones reportadas.
do $prueba$
declare
  vendedor uuid := gen_random_uuid(); comprador uuid := gen_random_uuid(); ajeno uuid := gen_random_uuid(); moderador uuid := gen_random_uuid();
  uni uuid; modelo uuid; p1 uuid; p2 uuid; p3 uuid; equipo uuid := gen_random_uuid(); otro uuid := gen_random_uuid();
  pedido uuid; pedido2 uuid; m1 uuid; m2 uuid; n int; fila reportes;
begin
  select id into uni from universidades limit 1;
  select id into modelo from modelos where categoria = 'laptops' limit 1;
  select id into p1 from puntos_entrega order by nombre limit 1;
  select id into p2 from puntos_entrega order by nombre offset 1 limit 1;
  select id into p3 from puntos_entrega order by nombre offset 2 limit 1;
  insert into auth.users (instance_id, id, aud, role, email)
    select '00000000-0000-0000-0000-000000000000', u, 'authenticated', 'authenticated', u || '@example.invalid'
    from unnest(array[vendedor, comprador, ajeno, moderador]) u;
  insert into perfiles (id, nombre, universidad_id, verificado, es_vendedor, puntos_entrega_ids, horarios_entrega)
    values (vendedor, 'Vendedora Prueba', uni, true, true, array[p1, p2], array['Lun 11:00', 'Mié 16:00']);
  insert into perfiles (id, nombre, universidad_id, verificado)
    select u, 'Prueba', uni, true from unnest(array[comprador, ajeno, moderador]) u;
  insert into moderadores (usuario_id) values (moderador);
  insert into productos (id, vendedor_id, modelo_id, color, grado, imei, precio, estado)
    values (equipo, vendedor, modelo, 'Negro', 'A', 'PRUEBACHAT1', 5000, 'publicado'),
           (otro, vendedor, modelo, 'Negro', 'A', 'PRUEBACHAT2', 5000, 'publicado');

  execute 'set local role authenticated';
  perform set_config('request.jwt.claims', json_build_object('sub', comprador, 'role', 'authenticated')::text, true);
  pedido := crear_pedido(equipo, p1, 'Lun 11:00');
  pedido2 := crear_pedido(otro, p1, 'Lun 11:00');
  perform enviar_mensaje(pedido, '  Hola, ¿llevas el cargador?  ');
  assert (select texto = 'Hola, ¿llevas el cargador?' and autor_id = comprador from mensajes where pedido_id = pedido), 'el mensaje no se guardó recortado';
  begin
    perform enviar_mensaje(pedido, '   ');
    raise exception 'FALLA: aceptó un mensaje vacío';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;
  begin
    perform enviar_mensaje(pedido, repeat('a', 301));
    raise exception 'FALLA: aceptó un mensaje largo';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;
  -- La app no escribe la tabla directamente.
  begin
    insert into mensajes (pedido_id, autor_id, texto) values (pedido, vendedor, 'suplantado');
    raise exception 'FALLA: insertó directo en mensajes';
  exception when insufficient_privilege then null; end;
  begin
    update mensajes set texto = 'editado' where pedido_id = pedido;
    raise exception 'FALLA: editó un mensaje';
  exception when insufficient_privilege then null; end;

  -- Ni un ajeno ni un moderador (sin reporte) leen ni escriben.
  perform set_config('request.jwt.claims', json_build_object('sub', ajeno, 'role', 'authenticated')::text, true);
  assert not exists (select 1 from mensajes where pedido_id = pedido), 'un ajeno lee la conversación';
  begin
    perform enviar_mensaje(pedido, 'hola');
    raise exception 'FALLA: un ajeno escribió';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;
  perform set_config('request.jwt.claims', json_build_object('sub', moderador, 'role', 'authenticated')::text, true);
  assert not exists (select 1 from mensajes where pedido_id = pedido), 'un moderador lee sin reporte';
  begin
    perform enviar_mensaje(pedido, 'hola');
    raise exception 'FALLA: un moderador escribió en un pedido ajeno';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;

  -- Propuestas: solo opciones del vendedor y distintas a la actual.
  perform set_config('request.jwt.claims', json_build_object('sub', comprador, 'role', 'authenticated')::text, true);
  begin
    perform proponer_cambio(pedido, p3, 'Lun 11:00');
    raise exception 'FALLA: propuso un punto que el vendedor no usa';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; assert sqlerrm like '%punto%', sqlerrm; end;
  begin
    perform proponer_cambio(pedido, p1, 'Vie 10:00');
    raise exception 'FALLA: propuso un horario que el vendedor no usa';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; assert sqlerrm like '%horario%', sqlerrm; end;
  begin
    perform proponer_cambio(pedido, p1, 'Lun 11:00');
    raise exception 'FALLA: propuso lo mismo que ya está';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; assert sqlerrm like '%mismo%', sqlerrm; end;
  m1 := proponer_cambio(pedido, p2, 'Lun 11:00');
  m2 := proponer_cambio(pedido, p2, 'Mié 16:00');
  assert (select propuesta_estado = 'reemplazada' from mensajes where id = m1), 'la propuesta anterior sigue pendiente';
  begin
    perform aceptar_cambio(m2);
    raise exception 'FALLA: aceptó su propia propuesta';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;
  perform set_config('request.jwt.claims', json_build_object('sub', ajeno, 'role', 'authenticated')::text, true);
  begin
    perform aceptar_cambio(m2);
    raise exception 'FALLA: un ajeno aceptó';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;

  perform set_config('request.jwt.claims', json_build_object('sub', vendedor, 'role', 'authenticated')::text, true);
  assert (select count(*) = 3 from mensajes where pedido_id = pedido), 'la vendedora no ve la conversación';
  begin
    perform aceptar_cambio(m1);
    raise exception 'FALLA: aceptó una propuesta reemplazada';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;
  perform aceptar_cambio(m2);
  assert (select punto_id = p2 and horario = 'Mié 16:00' from pedidos where id = pedido), 'el pedido no se actualizó';
  assert (select propuesta_estado = 'aceptada' from mensajes where id = m2), 'la propuesta no quedó aceptada';
  begin
    perform aceptar_cambio(m2);
    raise exception 'FALLA: aceptó dos veces';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;

  -- Entregado: se puede escribir, ya no cambiar la cita.
  perform marcar_entregado(pedido);
  perform enviar_mensaje(pedido, 'Ya te lo di');
  begin
    perform proponer_cambio(pedido, p1, 'Lun 11:00');
    raise exception 'FALLA: propuso un cambio ya entregado';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;

  -- Confirmado: solo lectura.
  perform set_config('request.jwt.claims', json_build_object('sub', comprador, 'role', 'authenticated')::text, true);
  perform confirmar_entrega(pedido);
  begin
    perform enviar_mensaje(pedido, 'gracias');
    raise exception 'FALLA: escribió en un pedido confirmado';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; assert sqlerrm like '%lectura%', sqlerrm; end;
  assert (select count(*) = 4 from mensajes where pedido_id = pedido), 'confirmado debe seguir siendo legible';

  -- Cancelado: solo lectura y la propuesta pendiente ya no se acepta.
  m1 := proponer_cambio(pedido2, p2, 'Mié 16:00');
  execute 'reset role';
  update pedidos set estado = 'cancelado' where id = pedido2;
  execute 'set local role authenticated';
  perform set_config('request.jwt.claims', json_build_object('sub', vendedor, 'role', 'authenticated')::text, true);
  begin
    perform aceptar_cambio(m1);
    raise exception 'FALLA: aceptó en un pedido cancelado';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;
  begin
    perform enviar_mensaje(pedido2, 'hola');
    raise exception 'FALLA: escribió en un pedido cancelado';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;

  -- Reportar la conversación: cualquiera de las dos partes; el moderador la ve hasta marcarla revisada.
  insert into reportes (pedido_id, usuario_id, motivo, conversacion) values (pedido, vendedor, 'Acoso o insultos', true);
  select * into fila from reportes where pedido_id = pedido and conversacion;
  assert fila.reportado_id = comprador and fila.vendedor_id = vendedor and fila.producto_id is null, 'el reporte apunta mal';
  begin
    insert into reportes (pedido_id, usuario_id, motivo, conversacion) values (pedido, vendedor, 'Parece falso', true);
    raise exception 'FALLA: reportó dos veces la misma conversación';
  exception when unique_violation then null; end;
  perform set_config('request.jwt.claims', json_build_object('sub', comprador, 'role', 'authenticated')::text, true);
  insert into reportes (pedido_id, usuario_id, motivo, conversacion) values (pedido, comprador, 'Parece falso', true);
  assert (select reportado_id = vendedor from reportes where pedido_id = pedido and usuario_id = comprador and conversacion), 'el comprador reporta a la vendedora';
  perform set_config('request.jwt.claims', json_build_object('sub', ajeno, 'role', 'authenticated')::text, true);
  begin
    insert into reportes (pedido_id, usuario_id, motivo, conversacion) values (pedido, ajeno, 'Parece falso', true);
    raise exception 'FALLA: un ajeno reportó la conversación';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;
  begin
    perform conversaciones_reportadas();
    raise exception 'FALLA: un estudiante listó conversaciones reportadas';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;
  begin
    perform revisar_conversacion(pedido);
    raise exception 'FALLA: un estudiante cerró un reporte';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;

  perform set_config('request.jwt.claims', json_build_object('sub', moderador, 'role', 'authenticated')::text, true);
  select count(*) into n from conversaciones_reportadas() c where c.pedido_id = pedido and cardinality(c.motivos) = 2;
  assert n = 1, 'el moderador no ve la conversación reportada';
  assert (select count(*) = 4 from mensajes where pedido_id = pedido), 'el moderador no lee la conversación reportada';
  assert not exists (select 1 from mensajes where pedido_id = pedido2), 'el moderador lee una conversación sin reporte';
  begin
    perform enviar_mensaje(pedido, 'hola');
    raise exception 'FALLA: el moderador escribió';
  exception when others then if sqlerrm like 'FALLA:%' then raise; end if; end;
  perform revisar_conversacion(pedido);
  assert not exists (select 1 from mensajes where pedido_id = pedido), 'revisada, el moderador ya no la lee';
  assert not exists (select 1 from conversaciones_reportadas()  c where c.pedido_id = pedido), 'sigue en la lista';

  -- Conflicto de interés: quien modera no ve ni cierra los reportes de sus propios pedidos.
  execute 'reset role';
  insert into moderadores (usuario_id) values (vendedor);
  execute 'set local role authenticated';
  perform set_config('request.jwt.claims', json_build_object('sub', comprador, 'role', 'authenticated')::text, true);
  insert into reportes (pedido_id, usuario_id, motivo, conversacion) values (pedido, comprador, 'Acoso o insultos', true);
  perform set_config('request.jwt.claims', json_build_object('sub', vendedor, 'role', 'authenticated')::text, true);
  assert not exists (select 1 from conversaciones_reportadas() c where c.pedido_id = pedido), 've el reporte de su propio pedido';
  assert not exists (select 1 from reportes where reportado_id = vendedor), 'lee reportes en su contra';
  begin
    perform revisar_conversacion(pedido);
    raise exception 'FALLA: cerró un reporte contra sí mismo';
  exception when others then
    if sqlerrm like 'FALLA:%' then raise; end if;
    assert sqlerrm like '%propio%', sqlerrm;
  end;
  perform set_config('request.jwt.claims', json_build_object('sub', moderador, 'role', 'authenticated')::text, true);
  assert exists (select 1 from conversaciones_reportadas() c where c.pedido_id = pedido), 'otro moderador sí debe verlo';
  execute 'reset role';

  execute 'set local role anon';
  begin
    perform count(*) from mensajes;
    raise exception 'FALLA: anon lee mensajes';
  exception when insufficient_privilege then null; end;
  execute 'reset role';
  assert exists (select 1 from pg_publication_tables where pubname = 'supabase_realtime' and tablename = 'mensajes'), 'mensajes no está en Realtime';

  raise exception 'PRUEBAS_OK';
end
$prueba$;

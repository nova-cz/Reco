-- El comprador solo puede pedir en los puntos y horarios que eligió el vendedor.
do $prueba$
declare
  vendedor uuid := gen_random_uuid(); comprador uuid := gen_random_uuid();
  uni uuid; modelo uuid; punto_si uuid; punto_no uuid; equipo uuid := gen_random_uuid(); n int;
begin
  select id into uni from universidades limit 1;
  select id into modelo from modelos where categoria = 'laptops' limit 1;
  select id into punto_si from puntos_entrega order by nombre limit 1;
  select id into punto_no from puntos_entrega order by nombre offset 1 limit 1;
  insert into auth.users (instance_id, id, aud, role, email)
    select '00000000-0000-0000-0000-000000000000', u, 'authenticated', 'authenticated', u || '@example.invalid' from unnest(array[vendedor, comprador]) u;
  insert into perfiles (id, nombre, universidad_id, verificado, es_vendedor)
    values (vendedor, 'Vendedora Prueba', uni, true, true), (comprador, 'Comprador Prueba', uni, true, false);
  insert into productos (id, vendedor_id, modelo_id, color, grado, imei, precio, estado)
    values (equipo, vendedor, modelo, 'Negro', 'A', 'PRUEBAENTREGA1', 5000, 'publicado');

  -- La vendedora guarda sus puntos y horarios con su propia sesión.
  perform set_config('request.jwt.claims', json_build_object('sub', vendedor, 'role', 'authenticated')::text, true);
  execute 'set local role authenticated';
  update perfiles set puntos_entrega_ids = array[punto_si], horarios_entrega = array['Lun 11:00', 'Mié 16:00'] where id = vendedor;
  get diagnostics n = row_count;
  assert n = 1, 'la vendedora no pudo guardar sus puntos';
  begin
    update perfiles set horarios_entrega = array['Dom 03:00'] where id = vendedor;
    raise exception 'FALLA: aceptó un horario fuera del campus';
  exception when check_violation then null;
  end;

  -- El comprador los ve en el perfil público (sin teléfono ni CLABE).
  perform set_config('request.jwt.claims', json_build_object('sub', comprador, 'role', 'authenticated')::text, true);
  assert (select puntos_entrega_ids = array[punto_si] and cardinality(horarios_entrega) = 2 from perfiles_publicos where id = vendedor),
    'el perfil público no muestra puntos y horarios';
  begin
    perform crear_pedido(equipo, punto_no, 'Lun 11:00');
    raise exception 'FALLA: aceptó un punto que el vendedor no eligió';
  exception when others then
    if sqlerrm like 'FALLA:%' then raise; end if;
    assert sqlerrm like '%punto%', sqlerrm;
  end;
  begin
    perform crear_pedido(equipo, punto_si, 'Vie 10:00');
    raise exception 'FALLA: aceptó un horario que el vendedor no eligió';
  exception when others then
    if sqlerrm like 'FALLA:%' then raise; end if;
    assert sqlerrm like '%horario%', sqlerrm;
  end;
  perform crear_pedido(equipo, punto_si, 'Mié 16:00');
  execute 'reset role';
  assert (select estado = 'vendido' from productos where id = equipo), 'el pedido válido no se creó';

  raise exception 'PRUEBAS_OK';
end
$prueba$;

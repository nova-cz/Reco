-- Al comprarse, el equipo sale del catálogo, queda Vendido para quien lo publicó y no se puede volver a vender.
do $prueba$
declare
  vendedor uuid := gen_random_uuid(); comprador uuid := gen_random_uuid(); otra uuid := gen_random_uuid();
  uni uuid; modelo uuid; punto uuid; equipo uuid := gen_random_uuid(); n int;
begin
  select id into uni from universidades limit 1;
  select id into modelo from modelos where categoria = 'laptops' limit 1;
  select id into punto from puntos_entrega order by nombre limit 1;
  insert into auth.users (instance_id, id, aud, role, email)
    select '00000000-0000-0000-0000-000000000000', u, 'authenticated', 'authenticated', u || '@example.invalid'
    from unnest(array[vendedor, comprador, otra]) u;
  insert into perfiles (id, nombre, universidad_id, verificado, es_vendedor) values
    (vendedor, 'Vendedora Prueba', uni, true, true), (comprador, 'Comprador Prueba', uni, true, false),
    (otra, 'Otra Prueba', uni, true, false);
  insert into productos (id, vendedor_id, modelo_id, color, grado, imei, precio, estado)
    values (equipo, vendedor, modelo, 'Negro', 'A', 'PRUEBACOMPRA1', 5000, 'publicado');

  perform set_config('request.jwt.claims', json_build_object('sub', comprador, 'role', 'authenticated')::text, true);
  execute 'set local role authenticated';
  perform crear_pedido(equipo, punto, 'Lun 11:00');
  assert (select estado = 'pagado_retenido' from pedidos where producto_id = equipo), 'el pago no quedó retenido';

  -- Otra persona ya no lo ve en el catálogo ni lo puede comprar.
  perform set_config('request.jwt.claims', json_build_object('sub', otra, 'role', 'authenticated')::text, true);
  assert not exists (select 1 from productos where id = equipo), 'el equipo vendido sigue visible';
  begin
    perform crear_pedido(equipo, punto, 'Lun 11:00');
    raise exception 'FALLA: se vendió dos veces';
  exception when others then
    if sqlerrm like 'FALLA:%' then raise; end if;
    assert sqlerrm like '%disponible%', sqlerrm;
  end;

  -- Quien lo publicó lo ve como Vendido y no puede regresarlo al catálogo.
  perform set_config('request.jwt.claims', json_build_object('sub', vendedor, 'role', 'authenticated')::text, true);
  assert (select estado = 'vendido' from productos where id = equipo), 'no quedó como vendido';
  begin
    update productos set estado = 'publicado' where id = equipo;
    get diagnostics n = row_count;
    assert n = 0, 'FALLA: un vendido volvió al catálogo';
  exception when others then
    if sqlerrm like 'FALLA:%' then raise; end if;
  end;
  execute 'reset role';
  assert (select estado = 'vendido' from productos where id = equipo), 'un vendido cambió de estado';

  raise exception 'PRUEBAS_OK';
end
$prueba$;

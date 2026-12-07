-- Actualización para una base existente. Selecciona la base del proyecto antes de ejecutar.
-- Detén el backend y resuelve cualquier intento Izipay pendiente antes de aplicar.
-- Agrega una columna y un índice; no elimina clientes, pedidos, productos ni pagos.
-- Los pedidos históricos conservan una cuenta individual. Los pedidos abiertos de
-- una misma mesa se agrupan usando como referencia el primer pedido de esa atención.

SET @columna_cuenta_existe = (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'pedido' AND column_name = 'cuenta_mesa');
SET @ddl_cuenta = IF(@columna_cuenta_existe = 0,
  'ALTER TABLE pedido ADD COLUMN cuenta_mesa INT NULL', 'SELECT 1');
PREPARE cambio_cuenta FROM @ddl_cuenta;
EXECUTE cambio_cuenta;
DEALLOCATE PREPARE cambio_cuenta;

SET @indice_cuenta_existe = (SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'pedido' AND index_name = 'idx_pedido_cuenta_mesa');
SET @ddl_indice = IF(@indice_cuenta_existe = 0,
  'CREATE INDEX idx_pedido_cuenta_mesa ON pedido(cuenta_mesa)', 'SELECT 1');
PREPARE cambio_indice FROM @ddl_indice;
EXECUTE cambio_indice;
DEALLOCATE PREPARE cambio_indice;

START TRANSACTION;
UPDATE pedido p
JOIN (
  SELECT p2.idmesa, MIN(p2.idpedido) AS cuenta
  FROM pedido p2 JOIN estado_pedido e2 ON e2.idestado = p2.idestado
  WHERE p2.idmesa IS NOT NULL AND UPPER(TRIM(e2.nombre)) NOT IN ('PAGADO','CANCELADO')
  GROUP BY p2.idmesa
) abiertas ON abiertas.idmesa = p.idmesa
JOIN estado_pedido e ON e.idestado = p.idestado
SET p.cuenta_mesa = abiertas.cuenta
WHERE p.cuenta_mesa IS NULL AND UPPER(TRIM(e.nombre)) NOT IN ('PAGADO','CANCELADO');

UPDATE pedido SET cuenta_mesa = idpedido
WHERE cuenta_mesa IS NULL AND idmesa IS NOT NULL;
COMMIT;

ALTER TABLE caja_intento ADD CONSTRAINT fk_caja_intento_izipay FOREIGN KEY (intento) REFERENCES izipay_intento(id);

ALTER TABLE caja_control ADD CONSTRAINT chk_caja_control_unico CHECK (id = 1);

ALTER TABLE caja_cobro ADD CONSTRAINT chk_caja_cobro_importes CHECK (monto > 0 AND efectivo >= 0 AND electronico >= 0 AND monto = efectivo + electronico);

ALTER TABLE caja_movimiento ADD CONSTRAINT chk_caja_movimiento_datos CHECK (monto > 0 AND tipo IN ('INGRESO','RETIRO'));

ALTER TABLE caja_turno ADD CONSTRAINT chk_caja_turno_importes CHECK (fondo >= 0 AND (contado IS NULL OR contado >= 0) AND (esperado IS NULL OR esperado >= 0) AND (activo IS NULL OR activo = 1));

ALTER TABLE izipay_intento ADD CONSTRAINT chk_izipay_importes CHECK (monto > 0 AND efectivo >= 0 AND recibido >= 0);

ALTER TABLE producto MODIFY nombre VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL, MODIFY precio DECIMAL(38,2) NOT NULL, ADD CONSTRAINT chk_producto_nombre CHECK (LENGTH(TRIM(nombre)) > 0);

ALTER TABLE categoria MODIFY nombre VARCHAR(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL, ADD CONSTRAINT chk_categoria_nombre CHECK (LENGTH(TRIM(nombre)) > 0);

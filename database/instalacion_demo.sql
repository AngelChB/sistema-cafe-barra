-- GESTIÓN RESTAURANTE: INSTALACIÓN DE DEMOSTRACIÓN
-- Importar en MySQL 8, en una base nueva llamada gestion_restaurante.
-- Si ya existe una base con datos, conserva esa base y crea otra para la demo:
-- cambia CREATE DATABASE / USE aquí y configura DB_URL en el backend.
-- No contiene clientes, pedidos, pagos, tokens ni cuentas del equipo original.
-- No ejecutar sobre una instalación existente. No contiene DROP ni DELETE.
SET NAMES utf8mb4;

-- Esquema sin datos. Los contadores se inicializan desde cero.
-- Importar en una base nueva. La configuración usa gestion_restaurante.
CREATE DATABASE IF NOT EXISTS `gestion_restaurante` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE `gestion_restaurante`;
SET FOREIGN_KEY_CHECKS=0;

CREATE TABLE `caja_cobro` (
  `idpago` int NOT NULL,
  `turno` bigint NOT NULL,
  `fecha` datetime(6) NOT NULL,
  `metodo` varchar(30) NOT NULL,
  `monto` decimal(10,2) NOT NULL,
  `efectivo` decimal(10,2) NOT NULL,
  `electronico` decimal(10,2) NOT NULL,
  `prueba` tinyint(1) NOT NULL,
  PRIMARY KEY (`idpago`),
  KEY `idx_caja_cobro` (`turno`,`fecha`),
  CONSTRAINT `caja_cobro_ibfk_1` FOREIGN KEY (`idpago`) REFERENCES `pago` (`idpago`),
  CONSTRAINT `caja_cobro_ibfk_2` FOREIGN KEY (`turno`) REFERENCES `caja_turno` (`id`),
  CONSTRAINT `chk_caja_cobro_importes` CHECK (((`monto` > 0) and (`efectivo` >= 0) and (`electronico` >= 0) and (`monto` = (`efectivo` + `electronico`))))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `caja_control` (
  `id` int NOT NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `chk_caja_control_unico` CHECK ((`id` = 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `caja_intento` (
  `intento` char(32) NOT NULL,
  `turno` bigint NOT NULL,
  PRIMARY KEY (`intento`),
  KEY `idx_caja_intento` (`turno`),
  CONSTRAINT `caja_intento_ibfk_1` FOREIGN KEY (`turno`) REFERENCES `caja_turno` (`id`),
  CONSTRAINT `fk_caja_intento_izipay` FOREIGN KEY (`intento`) REFERENCES `izipay_intento` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `caja_movimiento` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `turno` bigint NOT NULL,
  `tipo` varchar(10) NOT NULL,
  `monto` decimal(10,2) NOT NULL,
  `motivo` varchar(200) NOT NULL,
  `usuario` int NOT NULL,
  `fecha` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `usuario` (`usuario`),
  KEY `idx_caja_movimiento` (`turno`,`fecha`),
  CONSTRAINT `caja_movimiento_ibfk_1` FOREIGN KEY (`turno`) REFERENCES `caja_turno` (`id`),
  CONSTRAINT `caja_movimiento_ibfk_2` FOREIGN KEY (`usuario`) REFERENCES `usuario` (`idusuario`),
  CONSTRAINT `chk_caja_movimiento_datos` CHECK (((`monto` > 0) and (`tipo` in (_cp850'INGRESO',_cp850'RETIRO'))))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `caja_turno` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `activo` int DEFAULT NULL,
  `nombre` varchar(80) NOT NULL,
  `apertura` datetime(6) NOT NULL,
  `cierre` datetime(6) DEFAULT NULL,
  `fondo` decimal(10,2) NOT NULL,
  `abierto_por` int NOT NULL,
  `cerrado_por` int DEFAULT NULL,
  `contado` decimal(12,2) DEFAULT NULL,
  `esperado` decimal(12,2) DEFAULT NULL,
  `diferencia` decimal(12,2) DEFAULT NULL,
  `nota` varchar(500) DEFAULT NULL,
  `resumen_json` text,
  PRIMARY KEY (`id`),
  UNIQUE KEY `activo` (`activo`),
  KEY `idx_caja_fecha` (`apertura`),
  KEY `abierto_por` (`abierto_por`),
  KEY `cerrado_por` (`cerrado_por`),
  CONSTRAINT `caja_turno_ibfk_1` FOREIGN KEY (`abierto_por`) REFERENCES `usuario` (`idusuario`),
  CONSTRAINT `caja_turno_ibfk_2` FOREIGN KEY (`cerrado_por`) REFERENCES `usuario` (`idusuario`),
  CONSTRAINT `chk_caja_turno_importes` CHECK (((`fondo` >= 0) and ((`contado` is null) or (`contado` >= 0)) and ((`esperado` is null) or (`esperado` >= 0)) and ((`activo` is null) or (`activo` = 1))))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `categoria` (
  `idcategoria` int NOT NULL AUTO_INCREMENT,
  `nombre` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`idcategoria`),
  UNIQUE KEY `uk_categoria_nombre` (`nombre`),
  CONSTRAINT `chk_categoria_nombre` CHECK ((length(trim(`nombre`)) > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `cliente` (
  `idcliente` int NOT NULL AUTO_INCREMENT,
  `nombre` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `telefono` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `dni` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`idcliente`),
  UNIQUE KEY `uk_cliente_dni` (`dni`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `cocinero` (
  `idcocinero` int NOT NULL,
  PRIMARY KEY (`idcocinero`),
  CONSTRAINT `fk_cocinero_usuario` FOREIGN KEY (`idcocinero`) REFERENCES `usuario` (`idusuario`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `comprobante` (
  `idcomprobante` int NOT NULL AUTO_INCREMENT,
  `tipo` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `serie` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `numero` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `fecha` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `subtotal` decimal(10,2) DEFAULT NULL,
  `igv` decimal(10,2) DEFAULT NULL,
  `total` decimal(10,2) DEFAULT NULL,
  `idpedido` int NOT NULL,
  PRIMARY KEY (`idcomprobante`),
  UNIQUE KEY `uk_comprobante_serie_numero` (`tipo`,`serie`,`numero`),
  KEY `idx_comprobante_pedido` (`idpedido`),
  CONSTRAINT `fk_comprobante_pedido` FOREIGN KEY (`idpedido`) REFERENCES `pedido` (`idpedido`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `detalle_pedido` (
  `id_detalle` int NOT NULL AUTO_INCREMENT,
  `idproducto` int NOT NULL,
  `idpedido` int NOT NULL,
  `cantidad` int NOT NULL,
  `precio_unitario` decimal(10,2) NOT NULL,
  `observacion` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id_detalle`),
  KEY `idx_detalle_producto` (`idproducto`),
  KEY `idx_detalle_pedido` (`idpedido`),
  CONSTRAINT `fk_detalle_pedido` FOREIGN KEY (`idpedido`) REFERENCES `pedido` (`idpedido`),
  CONSTRAINT `fk_detalle_producto` FOREIGN KEY (`idproducto`) REFERENCES `producto` (`idproducto`),
  CONSTRAINT `chk_detalle_cantidad` CHECK ((`cantidad` > 0)),
  CONSTRAINT `chk_detalle_precio` CHECK ((`precio_unitario` >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `estado_pedido` (
  `idestado` int NOT NULL AUTO_INCREMENT,
  `nombre` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `glosa` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`idestado`),
  UNIQUE KEY `uk_estado_pedido_nombre` (`nombre`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `izipay_intento` (
  `id` char(32) NOT NULL,
  `idpedido` int NOT NULL,
  `activo` int DEFAULT NULL,
  `transaccion` varchar(40) NOT NULL,
  `orden` varchar(15) NOT NULL,
  `monto` decimal(10,2) NOT NULL,
  `estado` varchar(20) NOT NULL,
  `comercio` varchar(15) NOT NULL,
  `sandbox` tinyint(1) NOT NULL,
  `idusuario` int DEFAULT NULL,
  `idpago` int DEFAULT NULL,
  `referencia` varchar(100) DEFAULT NULL,
  `creado` datetime(6) NOT NULL,
  `efectivo` decimal(10,2) NOT NULL DEFAULT '0.00',
  `recibido` decimal(10,2) NOT NULL DEFAULT '0.00',
  PRIMARY KEY (`id`),
  UNIQUE KEY `transaccion` (`transaccion`),
  UNIQUE KEY `orden` (`orden`),
  UNIQUE KEY `activo` (`activo`),
  UNIQUE KEY `idpago` (`idpago`),
  UNIQUE KEY `uk_izipay_referencia` (`sandbox`,`comercio`,`referencia`),
  KEY `idx_izipay_pedido` (`idpedido`,`creado`),
  KEY `fk_izipay_usuario` (`idusuario`),
  CONSTRAINT `fk_izipay_pago` FOREIGN KEY (`idpago`) REFERENCES `pago` (`idpago`),
  CONSTRAINT `fk_izipay_pedido` FOREIGN KEY (`idpedido`) REFERENCES `pedido` (`idpedido`),
  CONSTRAINT `fk_izipay_usuario` FOREIGN KEY (`idusuario`) REFERENCES `usuario` (`idusuario`),
  CONSTRAINT `chk_izipay_importes` CHECK (((`monto` > 0) and (`efectivo` >= 0) and (`recibido` >= 0)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `mesa` (
  `idmesa` int NOT NULL AUTO_INCREMENT,
  `numero` int NOT NULL,
  `estado` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`idmesa`),
  UNIQUE KEY `uk_mesa_numero` (`numero`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `mesero` (
  `idmesero` int NOT NULL,
  PRIMARY KEY (`idmesero`),
  CONSTRAINT `fk_mesero_usuario` FOREIGN KEY (`idmesero`) REFERENCES `usuario` (`idusuario`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `opcion` (
  `idopcion` int NOT NULL AUTO_INCREMENT,
  `nombre` varchar(45) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `endpoint` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`idopcion`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `pago` (
  `idpago` int NOT NULL AUTO_INCREMENT,
  `fecha` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `monto` decimal(10,2) NOT NULL,
  `metodo_pago` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `estado_pago` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `idpedido` int NOT NULL,
  PRIMARY KEY (`idpago`),
  KEY `idx_pago_pedido` (`idpedido`),
  CONSTRAINT `fk_pago_pedido` FOREIGN KEY (`idpedido`) REFERENCES `pedido` (`idpedido`),
  CONSTRAINT `chk_pago_monto` CHECK ((`monto` >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `pedido` (
  `idpedido` int NOT NULL AUTO_INCREMENT,
  `cuenta_mesa` int DEFAULT NULL,
  `idcliente` int DEFAULT NULL,
  `idmesa` int DEFAULT NULL,
  `fecha` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `idestado` int NOT NULL,
  `idcocinero` int DEFAULT NULL,
  `idmesero` int DEFAULT NULL,
  `origen_pedido` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`idpedido`),
  KEY `idx_pedido_cuenta_mesa` (`cuenta_mesa`),
  KEY `idx_pedido_cliente` (`idcliente`),
  KEY `idx_pedido_mesa` (`idmesa`),
  KEY `idx_pedido_estado` (`idestado`),
  KEY `idx_pedido_cocinero` (`idcocinero`),
  KEY `idx_pedido_mesero` (`idmesero`),
  CONSTRAINT `fk_pedido_cliente` FOREIGN KEY (`idcliente`) REFERENCES `cliente` (`idcliente`),
  CONSTRAINT `fk_pedido_cocinero` FOREIGN KEY (`idcocinero`) REFERENCES `cocinero` (`idcocinero`),
  CONSTRAINT `fk_pedido_estado` FOREIGN KEY (`idestado`) REFERENCES `estado_pedido` (`idestado`),
  CONSTRAINT `fk_pedido_mesa` FOREIGN KEY (`idmesa`) REFERENCES `mesa` (`idmesa`),
  CONSTRAINT `fk_pedido_mesero` FOREIGN KEY (`idmesero`) REFERENCES `mesero` (`idmesero`),
  CONSTRAINT `chk_origen_pedido` CHECK ((`origen_pedido` in (_utf8mb4'QR',_utf8mb4'MESERO')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `pedido_cancelacion` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `idpedido` int NOT NULL,
  `activo` int DEFAULT NULL,
  `cliente` varchar(100) NOT NULL,
  `mesa` int DEFAULT NULL,
  `estado_anterior` varchar(40) NOT NULL,
  `estado` varchar(20) NOT NULL,
  `motivo` varchar(500) NOT NULL,
  `solicitado_por` int NOT NULL,
  `fecha` datetime(6) NOT NULL,
  `resuelto_por` int DEFAULT NULL,
  `resuelto` datetime(6) DEFAULT NULL,
  `nota` varchar(500) DEFAULT NULL,
  `productos_json` text NOT NULL,
  `evidencia` mediumblob,
  `devolucion` varchar(20) NOT NULL DEFAULT 'NO_APLICA',
  `efectivo` decimal(10,2) NOT NULL DEFAULT '0.00',
  `electronico` decimal(10,2) NOT NULL DEFAULT '0.00',
  `referencia` varchar(200) DEFAULT NULL,
  `devuelto` datetime(6) DEFAULT NULL,
  `devuelto_por` int DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `activo` (`activo`),
  KEY `solicitado_por` (`solicitado_por`),
  KEY `resuelto_por` (`resuelto_por`),
  KEY `devuelto_por` (`devuelto_por`),
  KEY `idx_cancelacion_pedido` (`idpedido`),
  CONSTRAINT `pedido_cancelacion_ibfk_1` FOREIGN KEY (`idpedido`) REFERENCES `pedido` (`idpedido`),
  CONSTRAINT `pedido_cancelacion_ibfk_2` FOREIGN KEY (`solicitado_por`) REFERENCES `usuario` (`idusuario`),
  CONSTRAINT `pedido_cancelacion_ibfk_3` FOREIGN KEY (`resuelto_por`) REFERENCES `usuario` (`idusuario`),
  CONSTRAINT `pedido_cancelacion_ibfk_4` FOREIGN KEY (`devuelto_por`) REFERENCES `usuario` (`idusuario`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `pedido_estado` (
  `idpedidoestado` int NOT NULL AUTO_INCREMENT,
  `fecha` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `idestado` int NOT NULL,
  `idpedido` int NOT NULL,
  `idmesero` int DEFAULT NULL,
  `idusuario` int DEFAULT NULL,
  PRIMARY KEY (`idpedidoestado`),
  KEY `idx_hist_estado` (`idestado`),
  KEY `idx_hist_pedido` (`idpedido`),
  KEY `idx_hist_mesero` (`idmesero`),
  KEY `idx_hist_usuario` (`idusuario`),
  CONSTRAINT `fk_hist_estado` FOREIGN KEY (`idestado`) REFERENCES `estado_pedido` (`idestado`),
  CONSTRAINT `fk_hist_mesero` FOREIGN KEY (`idmesero`) REFERENCES `mesero` (`idmesero`),
  CONSTRAINT `fk_hist_pedido` FOREIGN KEY (`idpedido`) REFERENCES `pedido` (`idpedido`),
  CONSTRAINT `fk_hist_usuario` FOREIGN KEY (`idusuario`) REFERENCES `usuario` (`idusuario`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `producto` (
  `idproducto` int NOT NULL AUTO_INCREMENT,
  `nombre` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `descripcion` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `precio` decimal(38,2) NOT NULL,
  `disponible` tinyint(1) NOT NULL DEFAULT '1',
  `idcategoria` int NOT NULL,
  PRIMARY KEY (`idproducto`),
  KEY `idx_producto_categoria` (`idcategoria`),
  CONSTRAINT `fk_producto_categoria` FOREIGN KEY (`idcategoria`) REFERENCES `categoria` (`idcategoria`),
  CONSTRAINT `chk_producto_disponible` CHECK ((`disponible` in (0,1))),
  CONSTRAINT `chk_producto_nombre` CHECK ((length(trim(`nombre`)) > 0)),
  CONSTRAINT `chk_producto_precio` CHECK ((`precio` >= 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `productoimagen` (
  `id` int NOT NULL AUTO_INCREMENT,
  `idprod` int NOT NULL,
  `urlimg` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_productoimagen_producto` (`idprod`),
  CONSTRAINT `fk_productoimagen_producto` FOREIGN KEY (`idprod`) REFERENCES `producto` (`idproducto`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `rol` (
  `idrol` int NOT NULL AUTO_INCREMENT,
  `nombre` varchar(45) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  PRIMARY KEY (`idrol`),
  UNIQUE KEY `uk_rol_nombre` (`nombre`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `rolopcion` (
  `idrol` int NOT NULL,
  `idopcion` int NOT NULL,
  `orden` int NOT NULL,
  PRIMARY KEY (`idrol`,`idopcion`),
  KEY `idx_rolopcion_opcion` (`idopcion`),
  CONSTRAINT `fk_rolopcion_opcion` FOREIGN KEY (`idopcion`) REFERENCES `opcion` (`idopcion`),
  CONSTRAINT `fk_rolopcion_rol` FOREIGN KEY (`idrol`) REFERENCES `rol` (`idrol`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `usuario` (
  `idusuario` int NOT NULL AUTO_INCREMENT,
  `nombre` varchar(45) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `login` varchar(45) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `clave` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'Almacenar hash de contrasena, nunca texto plano',
  PRIMARY KEY (`idusuario`),
  UNIQUE KEY `uk_usuario_login` (`login`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `usuario_recuperacion` (
  `idusuario` int NOT NULL,
  `correo` varchar(254) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL,
  `verificado` tinyint(1) NOT NULL DEFAULT '0',
  `token_hash` char(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `vence` datetime(6) DEFAULT NULL,
  `ultimo_envio` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`idusuario`),
  UNIQUE KEY `correo` (`correo`),
  UNIQUE KEY `token_hash` (`token_hash`),
  CONSTRAINT `fk_recuperacion_usuario` FOREIGN KEY (`idusuario`) REFERENCES `usuario` (`idusuario`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `usuariorol` (
  `idusuario` int NOT NULL,
  `idrol` int NOT NULL,
  PRIMARY KEY (`idusuario`,`idrol`),
  KEY `idx_usuariorol_rol` (`idrol`),
  CONSTRAINT `fk_usuariorol_rol` FOREIGN KEY (`idrol`) REFERENCES `rol` (`idrol`),
  CONSTRAINT `fk_usuariorol_usuario` FOREIGN KEY (`idusuario`) REFERENCES `usuario` (`idusuario`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
SET FOREIGN_KEY_CHECKS=1;


-- Cuentas de demostración y catálogo. No usar estas cuentas en una instalación pública.
-- Ejecutar una sola vez, después de esquema.sql, en una base nueva y vacía.
-- No elimina ni actualiza registros existentes.
SET NAMES utf8mb4;
START TRANSACTION;

INSERT INTO `rol` (`idrol`,`nombre`) VALUES
(1,'ADMINISTRADOR'),(2,'MESERO'),(3,'COCINERO'),(4,'CAJERO');

INSERT INTO `opcion` (`idopcion`,`nombre`,`endpoint`) VALUES
(1,'Productos','/'),(2,'Pedidos','/pedidos'),(3,'Cocina','/cocina'),
(4,'Seguimiento','/seguimiento'),(5,'Cobranza','/cobranza'),(6,'Personal','/personal');

INSERT INTO `rolopcion` (`idrol`,`idopcion`,`orden`) VALUES
(1,1,1),(1,2,2),(1,3,3),(1,4,4),(1,5,5),(1,6,6),
(2,2,1),(2,4,2),(3,3,1),(4,5,1);

INSERT INTO `estado_pedido` (`idestado`,`nombre`,`glosa`) VALUES
(1,'PENDIENTE','Pedido registrado'),(2,'EN_PREPARACION','Pedido en preparación'),
(3,'LISTO','Pedido listo para entregar'),(4,'ENTREGADO','Pedido entregado'),
(5,'PAGADO','Pago registrado'),(6,'CANCELADO','Pedido cancelado'),
(7,'POR_CONFIRMAR','Solicitud QR pendiente de confirmación'),(8,'EN_CAMINO','Pedido enviado a la mesa');

INSERT INTO `mesa` (`idmesa`,`numero`,`estado`) VALUES
(1,1,'LIBRE'),
(2,2,'LIBRE'),
(3,3,'LIBRE'),
(4,4,'LIBRE'),
(5,5,'LIBRE'),
(6,6,'LIBRE'),
(7,7,'LIBRE'),
(8,8,'LIBRE'),
(9,9,'LIBRE'),
(10,10,'LIBRE');

INSERT INTO `caja_control` (`id`) VALUES (1);

INSERT INTO `usuario` (`idusuario`,`nombre`,`login`,`clave`) VALUES
(1,'Administrador Demo','admin','PBKDF2$120000$ql6UixxcEf0ILMkMohje2g==$Wrn9gSkJlQ/xEmvgV/Co12NM4DZz4h3FQVowvRXZsj4='),
(2,'Cajero Demo','cajero','PBKDF2$120000$9g9Xguf8KEVnDwylzRLMHA==$liIbsAJaN5zHpNYWuUZzuFTGk3j+p0DvGyI++35RwR0='),
(3,'Mesero Demo','mesero','PBKDF2$120000$sMmRQ5Y4gX92o15a/HLOhQ==$e1de8Ymxq1TmbgAh8iH5MX0TqCtTENcEw4n4hMDCe4I='),
(4,'Cocinero Demo','cocinero','PBKDF2$120000$LzDj5dU7dA7IQ1T5Z37RdQ==$qtru4MkvtcmwX0G2ONjMHW6xYcv8GTnnmz4X33vTGlc=');

INSERT INTO `usuariorol` (`idusuario`,`idrol`) VALUES (1,1),(2,4),(3,2),(4,3);
INSERT INTO `mesero` (`idmesero`) VALUES (3);
INSERT INTO `cocinero` (`idcocinero`) VALUES (4);

-- Catálogo conservado: categorías, productos, precios, disponibilidad e imágenes.
INSERT INTO `categoria` VALUES (6,'Bebidas calientes'),(7,'Bebidas frías'),(4,'Desayunos'),(2,'Hamburguesas y sándwiches'),(3,'Piqueos y entradas'),(1,'Platos principales'),(5,'Waffles y crepes');

INSERT INTO `producto` VALUES (1,'Pechuga a la plancha',NULL,25.00,1,1),(2,'Tallarín saltado de pollo',NULL,27.00,1,1),(3,'Milanesa Restaurante',NULL,28.00,1,1),(4,'Pollo saltado',NULL,29.00,1,1),(5,'Trucha',NULL,30.00,1,1),(6,'Chicharrón',NULL,22.00,1,2),(7,'Sándwich de pavo',NULL,22.00,1,2),(8,'Tostón de palta',NULL,23.00,1,2),(9,'Royal',NULL,28.00,1,2),(10,'Club Sándwich',NULL,33.00,1,2),(11,'Tequeños clásicos',NULL,22.00,1,3),(12,'Quesadillas',NULL,28.00,1,3),(13,'Alitas BBQ',NULL,30.00,1,3),(14,'Alitas Buffalo',NULL,30.00,1,3),(15,'Alitas acevichadas',NULL,30.00,1,3),(16,'Americano',NULL,23.00,1,4),(17,'Huachana',NULL,23.00,1,4),(18,'Waffle Clásico',NULL,22.00,1,5),(19,'Waffle Fiesta',NULL,22.00,1,5),(20,'Creps dulce',NULL,22.00,1,5),(21,'Capuccino',NULL,8.00,1,6),(22,'Espresso Macchiato',NULL,6.00,1,6),(23,'Flat White',NULL,9.50,1,6),(24,'Hierba luisa',NULL,6.00,1,6),(25,'Iced Espresso',NULL,9.00,1,7),(26,'Frappe Oreo',NULL,17.00,1,7),(27,'Limonada',NULL,9.00,1,7),(28,'Fresa con leche',NULL,12.00,1,7),(29,'Maracuyá',NULL,10.00,1,7),(30,'Maracumango',NULL,14.00,1,7);

INSERT INTO `productoimagen` VALUES (1,1,'/assets/productos/platos-principales/pechuga-a-la-plancha.jpg'),(2,2,'/assets/productos/platos-principales/tallarin-saltado-de-pollo.jpg'),(3,3,'/assets/productos/platos-principales/milanesa-restaurante.jpg'),(4,4,'/assets/productos/platos-principales/pollo-saltado.jpeg'),(5,5,'/assets/productos/platos-principales/trucha.jpg'),(6,6,'/assets/productos/hamburguesas-sandwiches/chicharron.jpg'),(7,7,'/assets/productos/hamburguesas-sandwiches/sandwich-de-pavo.jpg'),(8,8,'/assets/productos/hamburguesas-sandwiches/toston-de-palta.jpg'),(9,9,'/assets/productos/hamburguesas-sandwiches/royal.jpg'),(10,10,'/assets/productos/hamburguesas-sandwiches/club-sandwich.jpg'),(11,11,'/assets/productos/piqueos-entradas/tequenos-clasicos.png'),(12,12,'/assets/productos/piqueos-entradas/quesadillas.jpg'),(13,13,'/assets/productos/piqueos-entradas/alitas-bbq.jpg'),(14,14,'/assets/productos/piqueos-entradas/alitas-buffalo.jpg'),(15,15,'/assets/productos/piqueos-entradas/alitas-acevichadas.jpg'),(16,16,'/assets/productos/desayunos/desayuno-americano.jpg'),(17,17,'/assets/productos/desayunos/huachana.jpg'),(18,18,'/assets/productos/waffles-crepes/waffle-clasico.jpg'),(19,19,'/assets/productos/waffles-crepes/waffle-fiesta.jpg'),(20,20,'/assets/productos/waffles-crepes/creps-dulce.jpg'),(21,21,'/assets/productos/bebidas-calientes/capuccino.jpg'),(22,22,'/assets/productos/bebidas-calientes/espresso-macchiato.jpg'),(23,23,'/assets/productos/bebidas-calientes/flat-white.jpg'),(24,24,'/assets/productos/bebidas-calientes/hierba-luisa.jpg'),(25,25,'/assets/productos/bebidas-frias/iced-espresso.jpeg'),(26,26,'/assets/productos/bebidas-frias/frappe-oreo.jpg'),(27,27,'/assets/productos/bebidas-frias/limonada.jpeg'),(28,28,'/assets/productos/bebidas-frias/fresa-con-leche.jpg'),(29,29,'/assets/productos/bebidas-frias/maracuya.jpg'),(30,30,'/assets/productos/bebidas-frias/maracumango.jpg');

COMMIT;

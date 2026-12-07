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

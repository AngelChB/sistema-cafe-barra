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

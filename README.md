<img src="frontend-restaurante/public/assets/logo-gestion-restaurante.png" alt="Gestión Restaurante" width="130" />

# Sistema Café-Barra

Proyecto académico de una aplicación web para gestionar la atención de un restaurante: carta QR, pedidos desde el teléfono, cocina, seguimiento, caja y cobro de una cuenta por mesa.

## Capturas del sistema

Pantallas reales de una instalación de demostración con clientes y operaciones ficticias.

### Gestión de productos

Catálogo con categorías, precios, disponibilidad e imágenes de los productos.

![Gestión de productos y resumen del catálogo](docs/capturas/02-productos.jpg)

### De la carta al cobro

| Carta QR | Una cuenta por mesa |
| --- | --- |
| ![Carta pública para seleccionar productos](docs/capturas/11-carta-qr.jpg) | ![Nuevo pedido vinculado a la cuenta de la mesa sin volver a ingresar el DNI](docs/capturas/12-cuenta-mesa.jpg) |
| Catálogo público accesible desde el QR de cada mesa. | Los siguientes pedidos se agregan a la cuenta abierta. |

| Pedidos y mesas | Cocina |
| --- | --- |
| ![Registro de pedidos y estado de las mesas](docs/capturas/03-pedidos.jpg) | ![Comandas nuevas, en preparación y listas](docs/capturas/04-cocina.jpg) |
| Consulta de mesas ocupadas y registro de consumos. | Tablero de comandas organizado por etapa de preparación. |

| Seguimiento | Cobranza |
| --- | --- |
| ![Seguimiento de pedidos con distintos estados](docs/capturas/05-seguimiento.jpg) | ![Cuenta pendiente de cobro por mesa](docs/capturas/06-cobranza.jpg) |
| Confirmación de solicitudes QR y control del avance. | Consulta de cuentas por mesa y pagos registrados. |

<details>
<summary><strong>Ver más: acceso, caja, estadísticas, comprobante y personal</strong></summary>

### Acceso por usuario

![Inicio de sesión del personal](docs/capturas/01-acceso.jpg)

### Caja y turnos

![Control de turno, fondo inicial y efectivo esperado](docs/capturas/07-caja-turnos.jpg)

### Estadísticas de ventas

![Filtros de fechas y resumen de ventas](docs/capturas/08-estadisticas.jpg)

![Gráficos de ventas, distribución del cobro y productos más vendidos](docs/capturas/13-graficos-ventas.jpg)

### Comprobante interno

El documento usa el logo del proyecto y datos ficticios; no tiene validez tributaria.

![Comprobante interno de un pago de demostración](docs/capturas/09-comprobante.jpg)

### Administración del personal

![Formulario de registro de personal y asignación de roles](docs/capturas/10-personal.jpg)

</details>

## Funcionalidades

- **Carta QR:** catálogo con categorías, imágenes y selección de productos desde el teléfono.
- **Una cuenta por mesa:** el primer pedido registra al cliente; los siguientes envíos reutilizan sus datos hasta cerrar la cuenta, incluso desde otro teléfono.
- **Atención y cocina:** confirmación del mesero y estados independientes por pedido, desde preparación hasta entrega.
- **Cobranza:** acumulación de los consumos en un solo pago y comprobante interno. Todos los pedidos de la cuenta deben estar entregados antes de cobrar.
- **Caja y estadísticas:** apertura y cierre de turnos, movimientos y resumen de ventas.
- **Personal:** acceso por roles de administrador, cajero, mesero y cocinero.
- **Pagos:** efectivo e integración opcional con Izipay, incluidos pagos mixtos y verificación de resultados.
- **Comprobantes:** vista de impresión con el logo del proyecto y datos de demostración, sin validez tributaria.

## Tecnologías

| Capa | Tecnologías |
| --- | --- |
| Frontend | Angular 22, TypeScript, Bootstrap |
| Backend | Java 21, Spring Boot, Spring Security, Spring Data JPA |
| Base de datos | MySQL 8 |
| Pruebas | Vitest, JUnit y H2 |
| Compilación | npm y Maven Wrapper |

La autenticación usa sesiones y protección CSRF. Las contraseñas se almacenan con PBKDF2-HMAC-SHA256 y sal aleatoria. Las consultas públicas de seguimiento solo muestran los pedidos enviados desde la sesión de ese navegador; el DNI del primer cliente no se expone a otros teléfonos de la mesa.

## Estructura

```text
frontend-restaurante/   Aplicación Angular y recursos visuales
backend-restaurante/    API Java / Spring Boot
database/               Esquema, datos de demostración y migración
```

El frontend usa `/api` y un proxy hacia el backend local en el puerto `8083`.

## Ejecutar localmente

### Requisitos

- Java 21. Configura `JAVA_HOME` si Maven selecciona otra versión.
- Node.js compatible con Angular 22; el proyecto se comprobó con Node 24.
- MySQL 8 y un usuario con acceso a la base del proyecto.

### 1. Base de datos

Importa **`database/instalacion_demo.sql`** desde MySQL Workbench en una base nueva y vacía. El script crea `gestion_restaurante`, sus 26 tablas y los datos de demostración.

Incluye cuatro cuentas, roles y permisos, diez mesas libres, siete categorías, treinta productos y sus imágenes asociadas. No contiene clientes reales, pedidos, pagos, movimientos de caja ni tokens de recuperación de cuentas.

También puedes ejecutar `esquema.sql` y después `semilla_demo.sql`. Elige un solo método de instalación: no ejecutes ambos sobre la misma base.

### 2. Backend

Abre una terminal en `backend-restaurante`:

```powershell
Copy-Item src/main/resources/application.properties.example src/main/resources/application.properties
$env:DB_USER="TU_USUARIO_MYSQL"
$env:DB_PASSWORD="TU_PASSWORD_MYSQL"
.\mvnw.cmd spring-boot:run
```

El backend utiliza el puerto `8083`. Para otra conexión puedes configurar `DB_URL`; por ejemplo, `jdbc:mysql://localhost:3306/gestion_restaurante`.

Las integraciones de consulta de DNI, correo e Izipay son opcionales. Sus variables usan el prefijo `RESTAURANTE_` y se describen en `backend-restaurante/.env.example`. Maven no carga `.env` automáticamente: configura el entorno de la terminal o del IDE. Sin el proveedor de DNI se permite ingresar el nombre manualmente. Los pagos Izipay están desactivados en la configuración de ejemplo.

### 3. Frontend

En otra terminal, desde `frontend-restaurante`:

```powershell
npm ci
npm start
```

Abre **http://localhost:4200**. La carta de la primera mesa está en **http://localhost:4200/carta/1**.

Para probar desde un teléfono conectado a la misma red del equipo:

```powershell
npm start -- --host 0.0.0.0
```

Usa la dirección de red que muestra Angular, con `/carta/1` al final. `0.0.0.0` es la dirección de escucha, no el enlace que se abre en el teléfono. Reinicia el backend si cambias de red para actualizar el origen LAN permitido.

## Cuentas de demostración

| Usuario | Contraseña | Rol |
| --- | --- | --- |
| `admin` | `admin123` | Administrador |
| `cajero` | `cajero123` | Cajero |
| `mesero` | `mesero123` | Mesero |
| `cocinero` | `cocinero123` | Cocinero |

Estas cuentas y el RUC ficticio del comprobante son para demostración local. Reemplaza las credenciales antes de usar una instalación con acceso público o datos reales.

## Flujo de una cuenta por mesa

1. El cliente escanea el QR y registra sus datos en el primer pedido.
2. Los pedidos siguientes se suman a la misma cuenta sin volver a pedir el DNI.
3. El mesero confirma cada envío y cocina prepara sus productos de forma independiente.
4. Al entregar todos los pedidos, caja puede cobrar la cuenta completa.
5. Se registra un pago y se genera un comprobante con los consumos agrupados.
6. La mesa queda libre; la siguiente visita vuelve a registrar al cliente.

Un pago Izipay en curso bloquea los cambios en los consumos hasta resolver su resultado. Se comprueban el total esperado y los pagos existentes para evitar cobros duplicados.

## Pruebas

```powershell
# Desde frontend-restaurante
npm test -- --watch=false

# Desde backend-restaurante, con Java 21
.\mvnw.cmd test
```

Se verificaron 148 pruebas del frontend y 161 del backend. Las comprobaciones adicionales en MySQL y navegador cubrieron pedidos simultáneos desde dos teléfonos, reutilización del cliente, privacidad del seguimiento, pago único ante intentos concurrentes, comprobante consolidado y apertura de una nueva atención.

## Compilación para Tomcat

```powershell
# Desde frontend-restaurante: genera dist/ROOT.war
npm run war

# Desde backend-restaurante: genera target/api.war
.\mvnw.cmd -Ptomcat package
```

El perfil `tomcat` del backend excluye `application.properties`: configura la conexión y las claves externamente en el servidor. No se incluyen dependencias instaladas ni compilaciones en el repositorio.

## Actualizar una instalación existente

Antes de habilitar cuentas por mesa, detén el backend, conserva un respaldo y resuelve los pagos Izipay pendientes. Ejecuta `database/migracion_cuentas_mesa.sql` en la base seleccionada y vuelve a iniciar el backend. La migración agrega `pedido.cuenta_mesa` y su índice, y agrupa los pedidos abiertos de cada mesa sin eliminar registros.

`database/catalogo_demo.sql` sirve únicamente para añadir el catálogo a una demo anterior que se instaló sin productos; sus tres tablas de catálogo deben estar vacías.

## Configuración privada

Las reglas de `.gitignore` excluyen configuraciones locales, claves, volcados privados, imágenes subidas a `uploads`, `node_modules`, `target`, `dist` y cachés. Los archivos `.example` permiten configurar una nueva instalación sin compartir credenciales reales.

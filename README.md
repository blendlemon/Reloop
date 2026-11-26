# Reloop

Aplicación web de gestión para tiendas de compraventa de artículos de segunda mano. Con un solo alta de compra, cada artículo entra en el inventario, queda anotado en el libro registro de objetos usados y está listo para venderse con su ticket.

Proyecto de fin de ciclo del CS de Desarrollo de Aplicaciones Web (IES Chan do Monte, curso 2025-2026). Autor: Diego González Soto.

---

## Índice

1. [Qué hace](#qué-hace)
2. [Reglas de negocio](#reglas-de-negocio)
3. [Arquitectura y tecnologías](#arquitectura-y-tecnologías)
4. [Instalación rápida con Docker](#instalación-rápida-con-docker)
5. [Usuarios y datos de demostración](#usuarios-y-datos-de-demostración)
6. [Configuración](#configuración)
7. [Desarrollo en local](#desarrollo-en-local)
8. [Pruebas automáticas](#pruebas-automáticas)
9. [API REST](#api-rest)
10. [Estructura del proyecto](#estructura-del-proyecto)
11. [Seguridad y protección de datos](#seguridad-y-protección-de-datos)
12. [Problemas frecuentes](#problemas-frecuentes)

---

## Qué hace

| Módulo | Funciones |
|---|---|
| **Compras** | Compra a un particular de uno o varios artículos en una sola operación. El vendedor se identifica por su documento (DNI, NIE o pasaporte): si ya existe, sus datos se rellenan solos. Lista de compras y anulación. |
| **Vendedores** | Lista con búsqueda por nombre, apellidos o documento y ficha de cada vendedor con sus compras y el historial de cambios de sus datos. El administrador los edita indicando si han cambiado (mudanza, teléfono nuevo) o si se tomaron mal. |
| **Libro registro** | Una entrada por artículo con número correlativo y sin huecos, creada sola al registrar la compra. Consulta por fechas y exportación a CSV (se abre en Excel o LibreOffice con tildes y columnas correctas). |
| **Inventario** | Búsqueda por texto en descripción, categoría, marca, modelo y número de serie, sin distinguir mayúsculas ni tildes y tolerando erratas («playstacion» encuentra «PlayStation»), con los resultados más parecidos primero. Filtro por estado y paginación. Ficha de cada artículo con sus datos, su vendedor y su historial completo en línea de tiempo. |
| **Precios y estados** | Cambio del precio de venta, retirada y reactivación de artículos, y corrección de datos mal registrados. Todo queda en el historial. |
| **Ventas** | Venta de uno o varios artículos con precio editable (descuentos), pago en efectivo o con tarjeta y ticket en PDF. Lista de ventas y detalle. |
| **Devoluciones y anulaciones** | Devolución por línea dentro de plazo, con destino a elegir (vuelve a la tienda o se retira). Anulación de una venta del mismo día. |
| **Estadísticas** | Para el administrador: gráfica de ventas (separadas en efectivo y tarjeta) y compras por día o por mes, en el rango de fechas que se elija, con las cifras del periodo (ventas, reparto por método de pago, ticket medio, compras y devoluciones) y la tabla con los mismos datos. |
| **Usuarios** | El administrador da de alta a los empleados, cambia contraseñas y desactiva cuentas. |

### Roles

| Acción | Empleado | Administrador |
|---|:---:|:---:|
| Registrar compras y ventas, consultar inventario, libro y ventas | ✔ | ✔ |
| Cambiar el precio de venta, registrar devoluciones, descargar tickets | ✔ | ✔ |
| Anular compras y ventas | | ✔ |
| Retirar y reactivar artículos | | ✔ |
| Consultar vendedores y su historial | ✔ | ✔ |
| Corregir datos de un artículo y editar los de un vendedor | | ✔ |
| Ver las estadísticas de ventas y compras | | ✔ |
| Gestionar usuarios | | ✔ |

La interfaz oculta lo que cada rol no puede hacer, pero **el control real está en el servidor**: cada operación protegida comprueba el rol en la API.

---

## Reglas de negocio

**Estados de un artículo.** Las transiciones las controla la propia entidad, así que ninguna parte del código puede saltárselas. Cualquier otra transición se rechaza con un error 409.

| Desde | Hacia | Operación |
|---|---|---|
| — | `EN_TIENDA` | Compra (alta) |
| `EN_TIENDA` | `VENDIDO` | Venta |
| `VENDIDO` | `EN_TIENDA` | Anulación de la venta, o devolución con destino «vuelve a la tienda» |
| `VENDIDO` | `RETIRADO` | Devolución con destino «se retira» |
| `EN_TIENDA` | `RETIRADO` | Retirada (administrador, regla I3): deterioro, pérdida o robo, intervención policial, donación u otro |
| `RETIRADO` | `EN_TIENDA` | Reactivación (administrador, regla I3) |
| `EN_TIENDA` | `ANULADO` | Anulación de la compra (administrador). Es un estado final |

**Nada se borra.** Las anulaciones y correcciones dejan rastro en el historial del artículo y se anotan en las observaciones del libro registro. El número de una entrada del libro nunca se reutiliza.

El detalle de cada regla (C1–C5, L1–L3, I1–I3, V1–V5, D1–D3, VE1–VE3 y U1–U3), con dónde se aplica en el código y qué prueba la comprueba, está en [docs/reglas.md](docs/reglas.md).

| Regla (código) | Detalle |
|---|---|
| Compra (C1–C4) | Un vendedor y al menos un artículo. Compra, artículos y entradas del libro se guardan en una sola transacción: o todo o nada. |
| Anulación de compra (C5) | Solo el administrador, con motivo y solo si todos sus artículos siguen en tienda. Los artículos pasan a anulados y sus entradas del libro quedan marcadas, con el mismo número. |
| Libro registro (L1–L3) | Numeración correlativa sin huecos ni repetidos, también con varias compras a la vez (tabla `contador` bloqueada dentro de la transacción). |
| Precios (I1–I2) | El precio de venta solo cambia en artículos en tienda. El precio de compra no se cambia, porque figura en el libro. |
| Venta (V1–V4) | Cada artículo una vez por venta y solo si está en tienda: si uno no lo está, no se vende ninguno. Ticket correlativo con formato `T2026-000001`. |
| Venta simultánea (V5) | Bloqueo optimista con `@Version`: si dos personas venden el mismo artículo a la vez, la segunda recibe un aviso y el artículo no se vende dos veces. |
| Devolución (D1) | Por línea, una sola vez, sobre una venta completada y dentro del plazo (30 días, configurable). El importe devuelto es el precio de la línea. |
| Anulación de venta (D2–D3) | Solo el administrador, el mismo día y si ninguna línea tiene devolución. Sirve para errores del registro; si el cliente devuelve algo, se usa la devolución. |
| Corrección de un artículo (I2) | Solo el administrador y con motivo. Se anota el valor anterior y el nuevo en el historial y en el libro. |
| Datos del vendedor en el libro | Cada entrada guarda los datos del vendedor **tal como eran al hacer la compra**. Si el vendedor se muda o cambia de teléfono, sus compras anteriores no cambian en el libro y las nuevas llevan los datos nuevos. Si un dato se tomó mal, se corrige en el libro de todas sus compras, con una anotación. Todo cambio queda en el historial del vendedor. |

---

## Arquitectura y tecnologías

```text
 Navegador ──► nginx (web, puerto 8081)
                 ├── /         React compilado (archivos estáticos)
                 └── /api/  ──► API Spring Boot (api, puerto 8080)
                                  controladores → servicios → repositorios
                                                                  │ JDBC
                                                                  ▼
                                                       PostgreSQL (db, puerto 5432)
```

- **Backend en capas y organizado por funcionalidad** (`compras`, `inventario`, `ventas`, `libro`, `seguridad`, `comun`). El controlador recibe y valida, el servicio aplica las reglas dentro de una transacción y el repositorio accede a la base de datos.
- **La API no expone entidades**: entra y sale con DTO (`record`), así no salen campos internos como la contraseña o la versión.
- **Errores en formato estándar** (*Problem Details*, RFC 9457) con su código HTTP: `400` datos no válidos (con el error de cada campo), `401` sin sesión, `403` sin permiso, `404` no existe y `409` choca con una regla de negocio.

| Capa | Tecnologías |
|---|---|
| Backend | Java 21, Spring Boot 4.1 (Web MVC, Data JPA, Validation, Security y OAuth2 Resource Server con JWT), Flyway, OpenPDF |
| Frontend | React 19, Vite 8, React Router 8, Bootstrap 5.3, Recharts (gráficas) |
| Base de datos | PostgreSQL 17 |
| Pruebas | JUnit 5, AssertJ, MockMvc, Spring Security Test, Testcontainers |
| Despliegue | Docker y Docker Compose, nginx |

---

## Instalación rápida con Docker

### Requisitos

- [Docker Desktop](https://www.docker.com/products/docker-desktop/) abierto (en Windows, macOS o Linux).
- Git.

No hace falta tener instalados Java, Node ni PostgreSQL: todo se compila y se ejecuta dentro de los contenedores.

### Pasos

```bash
git clone https://github.com/blendlemon/Reloop.git
cd Reloop
```

**1. Crea el fichero `.env`** a partir de la plantilla y rellena los dos valores obligatorios:

```bash
cp .env.example .env
```

```ini
JWT_SECRET=una-cadena-aleatoria-de-32-caracteres-o-mas   # openssl rand -base64 48
ADMIN_PASSWORD=la-contraseña-del-primer-administrador
```

**2. Arranca la aplicación.** En Windows, con el script incluido:

```powershell
.\demo.ps1               # construye las imágenes y arranca conservando los datos
.\demo.ps1 -BorrarDatos  # parte de cero: borra los datos y vuelve a cargar la demo
```

El script comprueba que Docker esté abierto y que exista el `.env`, construye las imágenes, arranca los tres contenedores y espera a que la API responda. Si PowerShell no permite ejecutar scripts: `powershell -ExecutionPolicy Bypass -File .\demo.ps1`.

En macOS o Linux, o a mano:

```bash
docker build -t reloop-api ./backend
docker build -t reloop-web ./frontend
docker compose up -d
```

**3. Abre <http://localhost:8081>** y entra con uno de los [usuarios de demostración](#usuarios-y-datos-de-demostración).

La primera construcción tarda unos minutos, porque descarga las dependencias de Maven y npm. Las siguientes son mucho más rápidas.

### Comandos útiles

| Comando | Qué hace |
|---|---|
| `docker compose ps` | Estado de los contenedores |
| `docker compose logs -f api` | Registro de la API en directo |
| `docker compose down` | Para la aplicación (conserva los datos) |
| `docker compose down -v` | Para la aplicación y **borra la base de datos** |

### Qué ocurre al arrancar

1. **PostgreSQL** arranca y el contenedor de la API espera a que esté listo.
2. **Flyway** crea las tablas con la migración `V1__esquema_inicial.sql`. Después, Hibernate solo comprueba que las entidades coinciden con las tablas.
3. **La API** crea el administrador y el empleado si no existen y, si la base de datos no tiene compras, carga los datos de demostración.
4. **nginx** sirve la interfaz y reenvía `/api` a la API.

---

## Usuarios y datos de demostración

| Rol | Email | Contraseña |
|---|---|---|
| Administrador | `admin@reloop.es` | la de `ADMIN_PASSWORD` en el `.env` |
| Empleado | `empleado@reloop.es` | `empleado123` |

Con `DEMO_DATOS=true` (el valor por defecto), una base de datos vacía arranca con contenido realista, creado llamando a los propios servicios para que el libro, el historial y los contadores queden coherentes:

- **3 vendedores** (con DNI, NIE y pasaporte).
- **15 compras con 18 artículos**: consola, móviles, guitarra, reloj, portátil, chaqueta *vintage*, cámara, bicicleta, libros, etc.
- **3 ventas**, una de ellas con descuento, y un portátil con tres rebajas de precio en su historial.

En una tienda real se arranca con `DEMO_DATOS=false`. El administrador entra con su `ADMIN_PASSWORD` y da de alta al resto de usuarios desde la pantalla **Usuarios**.

---

## Configuración

Variables del fichero `.env`, que lee `docker-compose.yml`:

| Variable | Obligatoria | Por defecto | Para qué sirve |
|---|:---:|---|---|
| `JWT_SECRET` | ✔ | | Firma de los tokens de sesión. Cadena aleatoria de 32 caracteres o más. |
| `ADMIN_PASSWORD` | ✔ | | Contraseña del primer administrador, que se crea al arrancar por primera vez. |
| `DB_PASSWORD` | | `reloop` | Contraseña de PostgreSQL. |
| `DEMO_DATOS` | | `true` | Carga los datos de demostración en una base de datos sin compras. |

El fichero `.env` no se sube al repositorio. `.env.example` es la plantilla sin valores reales.

Otros ajustes en `backend/src/main/resources/application.yaml`:

| Propiedad | Valor | Para qué sirve |
|---|---|---|
| `reloop.jwt.horas` | `8` | Duración de la sesión |
| `reloop.devoluciones.plazo-dias` | `30` | Plazo para devolver un artículo |
| `spring.datasource.url` | `jdbc:postgresql://localhost:5432/reloop` | Base de datos (variable `DB_URL`) |

---

## Desarrollo en local

Para programar con recarga automática se arrancan la API y el frontend fuera de Docker, y solo la base de datos dentro.

**Requisitos:** JDK 21 o posterior, Node.js 24 y Docker.

```bash
# 1. Base de datos (publicada en localhost:5432)
docker compose up -d db

# 2. API en http://localhost:8080
cd backend
./mvnw spring-boot:run          # en Windows: mvnw.cmd spring-boot:run

# 3. Frontend en http://localhost:5173 (en otra terminal)
cd frontend
npm install
npm run dev
```

El servidor de Vite reenvía `/api` a `http://localhost:8080`, así que el navegador ve un único origen y no hace falta configurar CORS. En desarrollo, el administrador entra con `admin123`, salvo que se defina la variable `ADMIN_PASSWORD`.

**Spring no recarga controladores nuevos en caliente.** Tras añadir un endpoint, hay que reiniciar la API; si no, la ruta responde 404.

**Probar la API sin interfaz.** `backend/peticiones.http` tiene peticiones de ejemplo para el recorrido principal (autenticación, compras, inventario, ventas y libro). Se lanza con la extensión *REST Client* de VS Code o con el cliente HTTP de IntelliJ. Primero, los dos *login*: el resto de peticiones usan su token y los identificadores que van devolviendo las respuestas.

**Comprobaciones del frontend:**

```bash
npm run lint     # ESLint, incluidas las reglas de React Hooks
npm run build    # compilación de producción en dist/
```

---

## Pruebas automáticas

```bash
cd backend
./mvnw test
```

Requieren **Docker abierto**: Testcontainers arranca un PostgreSQL 17 real, con las mismas migraciones de Flyway que producción, y lo descarta al terminar. No usan la base de datos de desarrollo.

| Tipo | Qué comprueba |
|---|---|
| Entidades (sin base de datos) | La máquina de estados del artículo y las reglas de compras, ventas y devoluciones |
| Validación | Que los datos de entrada no válidos se rechazan, con el error de cada campo |
| Repositorios | Consultas, cascadas, el filtro paginado del inventario y que la base de datos rechaza un documento repetido |
| Servicios | Cada regla de negocio contra PostgreSQL: libro sin huecos, anulaciones, devoluciones dentro y fuera de plazo, correcciones |
| Transacciones reales | Que una transacción fallida no deja huecos en el libro y que una venta con un artículo no disponible no vende ninguno |
| Concurrencia | Dos ventas simultáneas del mismo artículo: la segunda falla |
| Endpoints | Códigos HTTP, permisos por rol, formato JSON, el CSV del libro y el ticket PDF |
| Datos de demostración | Que una base de datos vacía arranca con la demo coherente y no se duplica al reiniciar |

---

## API REST

Todas las rutas empiezan por `/api` y, salvo el *login*, necesitan la cabecera `Authorization: Bearer <token>`. Los datos van en JSON y las fechas en formato `2026-11-30`.

| Método y ruta | Rol | Descripción |
|---|---|---|
| `POST /auth/login` | — | `{ email, password }` → `{ token, nombre, rol }` |
| `GET /vendedores?documento=…` | Todos | Vendedor por documento, para autocompletar (404 si no existe) |
| `GET /vendedores/lista?texto=&pagina=0` | Todos | Lista con búsqueda por nombre, apellidos o documento |
| `GET /vendedores/{id}` | Todos | Datos, compras e historial de cambios |
| `PATCH /vendedores/{id}` | Admin | Cambia los datos: `tipo` `ACTUALIZACION` (ha cambiado) o `CORRECCION` (se tomó mal), con motivo |
| `POST /compras` | Todos | Registra la compra, sus artículos y sus entradas del libro |
| `GET /compras?pagina=0` | Todos | Lista paginada, la más reciente primero |
| `POST /compras/{id}/anulacion` | Admin | `{ motivo }` |
| `GET /articulos?estado=&texto=&pagina=0` | Todos | Inventario con filtros opcionales |
| `GET /articulos/{id}` | Todos | Ficha con su vendedor y su historial |
| `PATCH /articulos/{id}/precio` | Todos | `{ precioVenta }` |
| `POST /articulos/{id}/retirada` | Admin | `{ motivo, detalle }` |
| `POST /articulos/{id}/reactivacion` | Admin | `{ detalle }` |
| `PATCH /articulos/{id}/correccion` | Admin | Corrige los datos descriptivos, con motivo |
| `POST /ventas` | Todos | `{ metodoPago, lineas: [{ articuloId, precio }] }`; sin precio se cobra el PVP |
| `GET /ventas?pagina=0` | Todos | Lista paginada |
| `GET /ventas/{id}` | Todos | Venta con sus líneas y devoluciones |
| `GET /ventas/{id}/ticket` | Todos | Ticket en PDF |
| `POST /ventas/{id}/devoluciones` | Todos | `{ lineaId, motivo, destino }` |
| `POST /ventas/{id}/anulacion` | Admin | `{ motivo }` |
| `GET /libro?desde=&hasta=` | Todos | Entradas del periodo |
| `GET /libro/exportacion?desde=&hasta=` | Todos | CSV (separador `;`, UTF-8 con BOM) |
| `GET /usuarios` | Admin | Usuarios de la tienda |
| `POST /usuarios` | Admin | `{ nombre, email, password, rol }` |
| `POST /usuarios/{id}/desactivacion` y `/reactivacion` | Admin | Impide o permite entrar |
| `PUT /usuarios/{id}/password` | Admin | `{ password }` |
| `GET /estadisticas?desde=&hasta=&agrupar=` | Admin | Ventas por método de pago, compras y devoluciones por día o mes (`agrupar`: `DIA` o `MES`; por defecto, por día hasta 62 días) |

---

## Estructura del proyecto

```text
Reloop/
├── docker-compose.yml        base de datos, API y web
├── demo.ps1                  arranque con un solo comando (Windows)
├── .env.example              plantilla de configuración
├── backend/                  API REST con Spring Boot
│   ├── Dockerfile
│   ├── peticiones.http       peticiones de ejemplo del recorrido principal
│   └── src/
│       ├── main/java/es/reloop/
│       │   ├── compras/      vendedores y compras
│       │   ├── inventario/   artículos, historial, precios, retiradas y correcciones
│       │   ├── ventas/       ventas, devoluciones, anulaciones y ticket PDF
│       │   ├── libro/        libro registro y exportación CSV
│       │   ├── estadisticas/ ventas y compras por día o por mes (administrador)
│       │   ├── seguridad/    login con JWT, roles y usuarios
│       │   └── comun/        errores, contador correlativo, paginación y datos iniciales
│       ├── main/resources/
│       │   ├── application.yaml
│       │   └── db/migration/ esquema de la base de datos (Flyway)
│       └── test/             pruebas automáticas
├── frontend/                 interfaz con React
│   ├── Dockerfile
│   ├── nginx.conf
│   └── src/
│       ├── api.js            cliente HTTP: token, JSON y errores
│       ├── auth.jsx          sesión y rutas protegidas
│       ├── App.jsx           rutas
│       ├── componentes/      barra de navegación, modal, paginación…
│       └── paginas/          una pantalla por fichero
└── docs/                     reglas de negocio (reglas.md) y diario de desarrollo
```

---

## Seguridad y protección de datos

- **Contraseñas** guardadas con BCrypt, nunca en claro.
- **Sesión con JWT** firmado y con caducidad (8 horas). Además de la firma y la caducidad, en cada petición se comprueba que la sesión sigue viva: al desactivar a un usuario o cambiar su contraseña, todos sus tokens dejan de valer al instante, también para consultar (versión de sesión dentro del token).
- **Control de acceso por rol en el servidor** en cada operación protegida.
- **Validación de toda la entrada** y consultas parametrizadas con JPA, sin riesgo de inyección SQL.
- **Secretos fuera del código**: van en variables de entorno, en un `.env` que no se sube al repositorio.
- **Integridad**: transacciones, restricciones en la base de datos (`CHECK`, `UNIQUE`, claves foráneas) e historial completo, porque nada se borra.
- **Minimización de datos**: del vendedor solo se piden los datos que exige el libro registro; el teléfono es opcional.

En una instalación en producción, además: HTTPS delante de nginx, el puerto 5432 sin publicar y copias de seguridad periódicas de la base de datos con `pg_dump`.

---

## Problemas frecuentes

| Problema | Solución |
|---|---|
| `docker compose up --build` falla con `additional privileges requested` o `failed to execute bake` | Pasa en Windows con Docker Compose v5. Usa `.\demo.ps1` o construye las imágenes con `docker build`, como se indica en la [instalación](#instalación-rápida-con-docker). |
| `Define JWT_SECRET en el fichero .env` | Falta el `.env` o le falta esa variable: copia `.env.example` y rellénalo. |
| Las pruebas fallan con `Could not find a valid Docker environment` | Docker Desktop está cerrado. Ábrelo y vuelve a lanzar `./mvnw test`. |
| Una ruta nueva de la API responde 404 | La API que está en marcha es anterior al cambio. Reiníciala. |
| La demo no se carga al arrancar | La base de datos ya tiene compras. Parte de cero con `.\demo.ps1 -BorrarDatos` o `docker compose down -v`. |
| El puerto 5432, 8080 u 8081 está ocupado | Para el otro programa que lo usa (otro PostgreSQL, otra API en marcha) o cambia el puerto en `docker-compose.yml`. |

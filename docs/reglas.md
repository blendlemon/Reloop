# Reglas de negocio de Reloop

Este documento recoge las reglas que aplica Reloop y su código (C1, L2, D1…). Los comentarios del código fuente citan estos códigos, y cada regla indica **dónde se aplica** y **qué prueba automática la comprueba**.

**Principio general: nada se borra.** Las compras, ventas, artículos, entradas del libro, vendedores y usuarios no se eliminan nunca. Una anulación, una devolución o una corrección cambian el estado y dejan rastro: en el historial del artículo (movimientos), en las observaciones del libro registro o en el historial del vendedor.

Cuando una operación incumple una regla, la API la rechaza sin guardar nada:

| Respuesta | Cuándo |
|---|---|
| `400` | Datos no válidos, con el error de cada campo |
| `403` | El rol no permite la operación |
| `404` | El elemento no existe |
| `409` | La operación choca con una regla de negocio |

---

## Índice

1. [Estados de un artículo](#estados-de-un-artículo)
2. [Compras (C1–C5)](#compras-c1c5)
3. [Libro registro de objetos usados (L1–L3)](#libro-registro-de-objetos-usados-l1l3)
4. [Inventario y precios (I1–I3)](#inventario-y-precios-i1i3)
5. [Ventas (V1–V5)](#ventas-v1v5)
6. [Devoluciones y anulaciones de venta (D1–D3)](#devoluciones-y-anulaciones-de-venta-d1d3)
7. [Datos de los vendedores (VE1–VE3)](#datos-de-los-vendedores-ve1ve3)
8. [Usuarios y roles (U1–U3)](#usuarios-y-roles-u1u3)

---

## Estados de un artículo

Cada artículo está siempre en uno de estos estados:

| Estado | Significado |
|---|---|
| `EN_TIENDA` | Está a la venta |
| `VENDIDO` | Se ha vendido |
| `RETIRADO` | No está a la venta (deterioro, pérdida, devolución no apta…), pero puede volver |
| `ANULADO` | Su compra se anuló. Es un estado final |

Solo se permiten estas transiciones:

| Desde | Hacia | Operación | Regla |
|---|---|---|---|
| — | `EN_TIENDA` | Alta al registrar la compra | C3 |
| `EN_TIENDA` | `VENDIDO` | Venta | V2 |
| `VENDIDO` | `EN_TIENDA` | Anulación de la venta, o devolución con destino «vuelve a la tienda» | D2, D1 |
| `VENDIDO` | `RETIRADO` | Devolución con destino «se retira» | D1 |
| `EN_TIENDA` | `RETIRADO` | Retirada | I3 |
| `RETIRADO` | `EN_TIENDA` | Reactivación | I3 |
| `EN_TIENDA` | `ANULADO` | Anulación de la compra | C5 |

Cualquier otra transición se rechaza con `409`; por ejemplo, vender un artículo retirado o cambiar el precio de uno vendido.

- **Dónde:** las transiciones son métodos de la propia entidad `Articulo` (`vender`, `volverATienda`, `retirarTrasDevolucion`, `retirar`, `reactivar`, `anular`), y cada uno comprueba el estado de partida. Ninguna otra parte del código puede cambiar el estado directamente.
- **Pruebas:** `ArticuloTest` (toda la máquina de estados, por ejemplo `noSeVendeRetiradoNiAnulado` y `anuladoEsUnEstadoFinal`).

---

## Compras (C1–C5)

### C1. Una compra tiene un vendedor y al menos un artículo
No se puede registrar una compra sin vendedor ni sin artículos.
- **Dónde:** validación de `NuevaCompraRequest`.
- **Pruebas:** `ValidacionTest.compraSinArticulos`.

### C2. El vendedor se identifica por su documento
El vendedor se identifica por su DNI, NIE o pasaporte. Si ya existe un vendedor con ese documento, se reutiliza; si no, se crea. Son obligatorios el nombre, los apellidos, el tipo y número de documento y el domicilio, que son los datos que exige el libro registro. El teléfono es opcional (minimización de datos). El número de documento no se puede repetir entre vendedores.
- **Dónde:** `CompraService.registrar`, `VendedorRequest` y la restricción `UNIQUE` de la base de datos.
- **Pruebas:** `CompraServiceTest.reutilizaElVendedorSiYaExiste`, `RepositoriosTest.laBaseDeDatosRechazaUnDocumentoRepetido`.

### C3. Cada artículo nace en tienda y genera su entrada del libro
Cada artículo comprado nace en `EN_TIENDA`, con precio de compra y precio de venta mayores o iguales que cero. Genera una entrada del libro registro con su número correlativo (L1) y un movimiento `ALTA` en su historial.
- **Dónde:** constructor de `Articulo` y `CompraService.registrar`.
- **Pruebas:** `CompraServiceTest.registrarCreaArticulosEntradasDelLibroConsecutivasYMovimientos`.

### C4. Todo en una sola transacción
La compra, sus artículos, sus entradas del libro y sus movimientos se guardan juntos: o se guarda todo o no se guarda nada. Si algo falla, tampoco se consume el número del libro.
- **Dónde:** `CompraService.registrar` (`@Transactional`).
- **Pruebas:** `ContadorYConcurrenciaTest.siLaTransaccionSeDeshaceElContadorNoAvanza`.

### C5. Anulación de compra
Una compra solo la puede anular el administrador, con motivo, y solo si **todos** sus artículos siguen en `EN_TIENDA`. Al anularla:
- los artículos pasan a `ANULADO` y cada uno anota un movimiento `ANULACION_COMPRA`;
- la compra pasa a `ANULADA`;
- sus entradas del libro quedan marcadas como anuladas, con el motivo, y **conservan su número**, que no se reutiliza ni se borra.

Una compra no se puede anular dos veces.
- **Dónde:** `Compra.anular` y `CompraService.anular`.
- **Pruebas:** `CompraTest.noSeAnulaConAlgunArticuloVendido`, `CompraServiceTest.anularMarcaCompraArticulosYLibro`, `CompraServiceTest.noSeAnulaUnaCompraConUnArticuloVendido`.

---

## Libro registro de objetos usados (L1–L3)

### L1. Numeración correlativa sin huecos ni repetidos
Cada entrada lleva un número correlativo, sin huecos y sin repetidos, también cuando se registran varias compras a la vez.

El número se pide a la tabla `contador` con un `UPDATE … RETURNING` dentro de la transacción de la compra. La fila queda bloqueada hasta que la compra termina, así que dos compras simultáneas esperan su turno. Si la compra falla, el incremento también se deshace. Una secuencia (`BIGSERIAL`) no sirve aquí, porque deja huecos al deshacer una transacción.
- **Dónde:** `Contador.siguiente("LIBRO")`.
- **Pruebas:** `RepositoriosTest.libroRegistroConNumerosConsecutivos`, `ContadorYConcurrenciaTest.siLaTransaccionSeDeshaceElContadorNoAvanza`, `DatosDemoTest.elLibroTieneUnaEntradaPorArticuloSinHuecos`.

### L2. Contenido de cada entrada
Cada entrada contiene:
- número, fecha y hora;
- el objeto: categoría, descripción, marca, modelo, número de serie y rasgos;
- el precio pagado;
- los datos del vendedor: nombre y apellidos, tipo y número de documento y domicilio;
- las observaciones (anulaciones y correcciones).

Los datos del vendedor se guardan **tal como eran al hacer la compra** (ver VE1). El libro se consulta por fechas y se exporta a CSV: separador `;`, UTF-8 con BOM para que Excel muestre las tildes, campos entre comillas y precios con coma decimal.
- **Dónde:** `EntradaLibro`, `EntradaLibroDto` y `LibroService`.
- **Pruebas:** `LibroServiceTest.consultaConTodosLosCamposDeL2`, `LibroServiceTest.csvConBomCabeceraTildesYCamposEscapados`.

### L3. Las entradas no se editan ni se borran
Una anulación o una corrección **se anotan** en las observaciones de la entrada («Anulada: …», «Corrección: …»), sin borrar lo anterior. Las anotaciones se acumulan, hasta 1000 caracteres.
- **Dónde:** `EntradaLibro.anotar`.
- **Pruebas:** `LibroServiceTest.incluyeLasObservacionesDeUnaAnulacion`, `CorreccionTest.lasAnotacionesSeAcumulanSinPasarDelTamanoDeLaColumna`.

---

## Inventario y precios (I1–I3)

### I1. Cambio del precio de venta
El precio de venta solo se puede cambiar en artículos `EN_TIENDA`. Cada cambio queda en el historial con el precio anterior y el nuevo («Precio de venta 299.00 € → 279.00 €»). Lo pueden hacer el empleado y el administrador.
- **Dónde:** `Articulo.cambiarPrecio` y `ArticuloService.cambiarPrecio`.
- **Pruebas:** `ArticuloServiceTest.cambiarPrecioGuardaAnteriorYNuevoEnElHistorial`, `ArticuloServiceTest.noSeCambiaElPrecioDeUnArticuloVendido`.

### I2. Corrección de datos de un artículo
El precio de compra no se cambia, porque figura en el libro. Si una compra se registró mal, se anula (C5) y se vuelve a registrar.

Los datos descriptivos (descripción, categoría, marca, modelo, número de serie, rasgos y conservación) se pueden **corregir**, pero solo el administrador y con motivo. La corrección:
- deja un movimiento `CORRECCION` con el valor anterior y el nuevo;
- se anota en las observaciones de su entrada del libro (L3);
- no se permite si el artículo está `ANULADO`;
- se rechaza si no cambia ningún dato.
- **Dónde:** `Articulo.corregir` y `ArticuloService.corregir`.
- **Pruebas:** `CorreccionTest.corregirUnArticuloDejaRastroEnElHistorialYEnElLibro`, `CorreccionTest.sinNingunCambioDa409`, `CorreccionTest.unArticuloAnuladoNoSeCorrige`.

### I3. Retirada y reactivación
Solo el administrador puede:
- **retirar** un artículo `EN_TIENDA`, con un motivo de la lista (deterioro, pérdida o robo, intervención policial, donación u otro) y un detalle opcional;
- **reactivar** un artículo `RETIRADO`, con motivo.

Las dos operaciones quedan en el historial.
- **Dónde:** `ArticuloService.retirar` y `ArticuloService.reactivar`.
- **Pruebas:** `ArticuloServiceTest.retirarYReactivarDejanRastro`, `ArticuloControllerTest.elEmpleadoNoPuedeRetirar`.

---

## Ventas (V1–V5)

### V1. Cada línea es un artículo distinto
Una venta tiene al menos una línea, y el mismo artículo no puede aparecer dos veces.
- **Dónde:** `NuevaVentaRequest`, `VentaService.vender` y `Venta.anadirLinea`.
- **Pruebas:** `VentaTest.noAdmiteElMismoArticuloDosVeces`, `VentaControllerTest.articuloRepetidoEnLaVentaDa409`.

### V2. Solo se venden artículos en tienda: todo o nada
Solo se venden artículos `EN_TIENDA`. Si alguno de la venta no lo está, se rechaza **toda** la venta y no se vende ninguno.
- **Dónde:** `Articulo.vender` y la transacción de `VentaService.vender`.
- **Pruebas:** `ArticuloTest.noSeVendeRetiradoNiAnulado`, `ContadorYConcurrenciaTest.unaVentaConUnArticuloNoDisponibleNoVendeNinguno`.

### V3. Precio de la línea
Si no se indica otro precio, cada línea se cobra al precio de venta del artículo (PVP). Se puede rebajar en el momento (descuento). El historial guarda los dos: «precio 229.00 € (PVP 249.00 €)».
- **Dónde:** `VentaService.vender`.
- **Pruebas:** `VentaControllerTest.venderDa201ConTicketYPrecios`.

### V4. Número de ticket correlativo
Cada venta recibe un número de ticket correlativo con el formato `T2026-000001`. El ticket se descarga en PDF. El de la demo es un justificante numerado, sin valor Verifactu.
- **Dónde:** `VentaService.vender` (`Contador.siguiente("TICKET")`) y `TicketPdf`.
- **Pruebas:** `VentaControllerTest.venderDa201ConTicketYPrecios`, `TicketPdfTest`.

### V5. Ventas simultáneas del mismo artículo
Si dos personas venden el mismo artículo a la vez, la segunda operación falla con un aviso (`409`) y el artículo no se vende dos veces.
- **Dónde:** bloqueo optimista con `@Version` en `Articulo` y `ManejadorErrores`.
- **Pruebas:** `ContadorYConcurrenciaTest.dosVentasALaVezDelMismoArticuloLaSegundaFalla`.

---

## Devoluciones y anulaciones de venta (D1–D3)

### D1. Devolución
Las condiciones de una devolución:
- se hace por artículo (línea);
- solo sobre una venta `COMPLETADA`;
- dentro del plazo, de 30 días por defecto (configurable con `reloop.devoluciones.plazo-dias`);
- **una sola vez** por línea;
- con motivo obligatorio;
- el importe devuelto es el precio de la línea.

Quien la registra decide el destino del artículo: vuelve a `EN_TIENDA` si se puede revender, o pasa a `RETIRADO` si no. La pueden registrar el empleado y el administrador.
- **Dónde:** `VentaService.devolver` y el constructor de `Devolucion`.
- **Pruebas:** `VentaServiceTest.devolucionDentroDePlazo`, `VentaServiceTest.devolucionFueraDePlazo`, `VentaServiceTest.unaLineaNoSeDevuelveDosVeces`.

### D2. Anulación de venta
Solo el administrador puede anular una venta, y solo **el mismo día** y si **ninguna línea tiene devolución**. La anulación sirve para errores del propio registro (artículo o precio equivocado). La venta pasa a `ANULADA` con su motivo, sus artículos vuelven a `EN_TIENDA` y el número de ticket no se reutiliza.
- **Dónde:** `Venta.anular` y `VentaService.anular`.
- **Pruebas:** `VentaServiceTest.anularDevuelveLosArticulosATiendaYAnotaElHistorial`, `VentaServiceTest.noSeAnulaUnaVentaDeOtroDia`, `VentaServiceTest.noSeAnulaUnaVentaConDevoluciones`, `VentaControllerTest.elEmpleadoNoPuedeAnularDa403`.

### D3. Devolución frente a anulación
- La **devolución** es un hecho comercial posterior: el cliente devuelve el artículo y se le reembolsa.
- La **anulación** corrige un error del registro y deja la venta sin efecto, como si no se hubiera hecho.

Por eso una venta con devoluciones ya no se puede anular (D2).

---

## Datos de los vendedores (VE1–VE3)

### VE1. El libro conserva los datos del vendedor de cada compra
Cada entrada del libro guarda una copia de los datos del vendedor (nombre, apellidos, tipo y número de documento, y domicilio) **en el momento de la compra**. Si el vendedor cambia después, sus compras anteriores siguen mostrando los datos de entonces.
- **Dónde:** constructor de `EntradaLibro` (migración V3).
- **Pruebas:** `VendedorTest.unCambioRealNoAlteraElLibroDeLasComprasAnteriores`.

### VE2. Cambio real frente a dato mal tomado
Solo el administrador puede cambiar los datos de un vendedor, siempre con motivo, e indicando por qué cambian:
- **Ha cambiado** (mudanza, teléfono nuevo…): se actualiza el vendedor. El libro **no se toca**: las compras anteriores conservan los datos de entonces y las nuevas llevan los nuevos.
- **Se tomó mal**: en cada entrada del libro se corrigen **solo los campos que tenían el valor erróneo**. Una compra anterior a una mudanza conserva su domicilio, que era correcto en su momento. La corrección se anota en la entrada (L3) y en el historial del artículo (movimiento `CORRECCION`).

El teléfono no figura en el libro, así que cambiarlo nunca toca el libro.
- **Dónde:** `VendedorService.cambiar` y `EntradaLibro.corregirVendedor`.
- **Pruebas:** `VendedorTest.corregirUnDatoMalTomadoLoCorrigeYAnotaEnElLibro`, `VendedorTest.unaCorreccionDespuesDeUnaMudanzaNoTocaLasComprasAnteriores`, `VendedorTest.elTelefonoNoFiguraEnElLibro`.

### VE3. Historial del vendedor
Cada cambio de datos queda en el historial del vendedor: tipo de cambio, valor anterior y nuevo, motivo, usuario y fecha. Un cambio que no modifica nada se rechaza, y no se puede usar un documento que ya pertenece a otro vendedor. Todos los usuarios pueden consultar los vendedores y su historial.
- **Dónde:** `VendedorService` y la tabla `cambio_vendedor`.
- **Pruebas:** `VendedorTest.sinCambiosODocumentoDeOtroVendedorDa409`, `VendedorTest.todosConsultanYSoloElAdministradorCambia`.

---

## Usuarios y roles (U1–U3)

### U1. Dos roles
| Acción | Empleado | Administrador |
|---|:---:|:---:|
| Registrar compras y ventas, consultar inventario, libro, ventas, compras y vendedores | ✔ | ✔ |
| Cambiar el precio de venta, registrar devoluciones y descargar tickets | ✔ | ✔ |
| Anular compras y ventas | | ✔ |
| Retirar y reactivar artículos | | ✔ |
| Corregir datos de artículos y cambiar los de vendedores | | ✔ |
| Ver las estadísticas de ventas y compras | | ✔ |
| Gestionar usuarios | | ✔ |

La interfaz oculta lo que cada rol no puede hacer, pero el control real está en el servidor: cada operación protegida lleva `@PreAuthorize`.
- **Pruebas:** las pruebas de cada controlador que comprueban el `403` del empleado, por ejemplo `VentaControllerTest.elEmpleadoNoPuedeAnularDa403`.

### U2. Los usuarios no se borran
Un usuario tiene compras y ventas a su nombre, así que no se borra: se **desactiva**. Un usuario desactivado no puede entrar, y las sesiones que tuviera abiertas se cierran al instante: su token deja de valer para todo, también para consultar, y sigue sin valer aunque se le reactive (tendrá que volver a entrar). Nadie puede desactivarse a sí mismo, para evitar que la tienda se quede sin administrador por un descuido.
- **Dónde:** `UsuarioService`, `Usuario.desactivar` y `ValidadorSesion`, que comprueba en cada petición la versión de sesión que lleva el token.
- **Pruebas:** `UsuarioControllerTest.desactivarImpideEntrarYReactivarLoDevuelve`, `UsuarioControllerTest.elAdministradorNoSePuedeDesactivarASiMismo`, `SesionTest.alDesactivarloSuTokenDejaDeValerTambienParaConsultar`, `SesionTest.trasReactivarloElTokenAntiguoSigueSinValer`.

### U3. Credenciales
- Las contraseñas tienen 8 caracteres o más y se guardan con BCrypt, nunca en claro.
- El email se guarda en minúsculas y es único.
- Si falla el login, el mensaje es el mismo tanto si el email no existe como si la contraseña es incorrecta, para no revelar qué cuentas existen.
- La sesión es un token JWT que caduca a las 8 horas. Cambiar la contraseña cierra las sesiones abiertas con la anterior (`SesionTest.alCambiarLaContrasenaSeCierranSusSesiones`).
- **Dónde:** `UsuarioService`, `AuthController` y `SeguridadConfig`.
- **Pruebas:** `UsuarioControllerTest.elUsuarioCreadoPuedeEntrar`, `UsuarioControllerTest.emailRepetidoYDatosNoValidos`.

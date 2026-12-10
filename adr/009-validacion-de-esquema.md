# ADR-009 · Toda entrada se valida contra un esquema antes de la logica (@Valid)

**Estado:** Aceptado · **Familia:** Seguridad en APIs · Validacion de esquema (OWASP API3/API4 · ASVS V5)

## Contexto
Despues de ADR-008 el cuerpo ya no es la entidad, pero los DTO no restringian nada: cualquier texto, longitud o numero llegaba a los servicios y a la base de datos (rol inventado como `SUPERADMIN`, precio negativo, stock de 99 millones, descuento negativo que **suma** al total, contrasenas de 1 caracter, correos y telefonos sin formato). Login, registro, checkout, pagos y cambio de contrasena recibian un `Map` libre. Un JSON mal formado o un texto donde iba un numero terminaba en **500** (el `catch (Exception)` del manejador de errores), y los parametros opcionales ausentes tambien.

## Decision
1. Cada cuerpo es un DTO con restricciones Jakarta Validation y se recibe con `@Valid`: `UsuarioDto`, `ProductoDto`, `ClienteDto`, `CategoriaDto`, `PasswordDto`, `LoginDto`, `RegistroDto`, `CheckoutDto`, `PagoDto`. Las longitudes coinciden con las columnas de `init.sql`.
2. **Lista cerrada** donde el dominio la tiene: `rol` (ADMIN|VENDEDOR), `metodo` de pago (TARJETA|EFECTIVO|TRANSFERENCIA). Formato para username, sku, documento, telefono, tarjeta, CVV y vencimiento. Rangos: precio/costo/monto no negativos con 2 decimales, stock 0..1.000.000, descuento >= 0.
3. Contrasenas: 8 a 72 caracteres al **crear o cambiar** (72 es el limite de BCrypt). El **login no impone minimo** para no bloquear cuentas existentes.
4. `ProductoDto` exige precio, costo, stock y stock minimo para que, al editar, un campo omitido no reinicie el valor a 0 en silencio.
5. Los parametros del carrito (`productoId`, `cantidad`, `precio`) llevan restricciones propias. `VentaServicio.checkout` rechaza un descuento mayor que el subtotal (depende del carrito, no del esquema).
6. `ManejadorGlobalDeErrores` convierte la entrada invalida en **400** con `{"error":"Datos invalidos","campos":{campo: mensaje}}` (JSON ilegible, tipo incorrecto, falta de parametro/parte → 400; tipo de contenido no soportado → 415). Los mensajes son fijos: **nunca se devuelve ni se registra el valor rechazado**, porque podria ser un PAN o una contrasena. Los `toString()` de los DTO sensibles tampoco los incluyen.
7. Los servicios de login/registro/checkout/pagos siguen recibiendo un `Map` (`aMapa()`) ya validado y sin campos extra, para no cambiar su contrato ni sus pruebas.

## Alternativas consideradas
- **Validar dentro de cada servicio a mano:** repetido y facil de olvidar; el DTO deja el esquema a la vista y en un solo lugar.
- **`FAIL_ON_UNKNOWN_PROPERTIES` = true:** rechazaria al frontend, que manda campos de mas (p. ej. el formulario de producto manda el objeto completo). Se ignoran (ADR-008).
- **Complejidad de contrasena (mayusculas, simbolos):** descartada; se prefiere longitud (NIST 800-63B) y se evita bloquear cuentas existentes.
- **Normalizar/escapar el texto aqui:** no es validacion de esquema; el XSS se corrige al **salir** (ADR-003 / familia XSS).

## Consecuencias
- (+) La logica de negocio solo ve datos con forma valida; los errores son 400 claros en vez de 500.
- (+) Un valor rechazado (PAN, contrasena) no se refleja ni se registra.
- (−) Un cliente que mandaba datos fuera de rango (precio negativo, rol libre) ahora recibe 400; el frontend ya manda valores validos.
- (−) El arnes `standaloneSetup` no ejecuta de forma fiable las restricciones de `@RequestParam`/`@PathVariable`; se prueban con el validador de Jakarta (`validateParameters`) en `ValidacionParametrosTest`.
- (−) Pendiente en otros pasos: RBAC por accion, rate limiting, y los filtros de busqueda `texto`, `desde`, `estado` (siguen concatenandose en SQL: familia inyeccion).

## Revision posterior (huecos cerrados)
Al revisar el ADR contra el codigo se encontraron entradas que seguian sin esquema:
8. **Parametros de consulta y de ruta.** `texto` de las busquedas (max. 100), `minimo`/`maximo` de `/productos/rango` (ahora `BigDecimal` no negativo con 2 decimales; ya no son `String` concatenados), `estado`/`tipo` (solo un codigo en mayusculas, max. 20) y `desde` (solo `AAAA-MM-DD` o `AAAA-MM-DD HH:MM[:SS]`) de ventas e inventario, `motivo` de anulacion (max. 500, la columna de observaciones), `numero` de `/pagos/tarjeta` (formato de tarjeta), todos los `id` de ruta (`@Positive`) y el indice/cantidad del carrito (`@Min(0)`). Esto **no sustituye** la correccion de la inyeccion SQL (consultas parametrizadas): solo reduce lo que puede llegar.
9. **Errores del cliente detectados por Spring antes del controlador** (metodo HTTP equivocado, ruta inexistente, `Accept` no soportado, archivo demasiado grande, `ConstraintViolationException`, multipart invalido) caian en el catch-all y respondian 500. Ahora: 405 (con `Allow`), 404, 406, 413 y 400.
10. **Contrasenas: el limite de BCrypt es de 72 BYTES, no de caracteres.** Una contrasena con acentos de 37 caracteres ocupa 74 bytes y BCrypt la truncaria en silencio. Se valida en bytes (`LimitesBcrypt`) en `UsuarioDto`, `RegistroDto` y `PasswordDto`; ademas, `UsuarioDto` rechaza contrasenas de solo espacios.

### Pendiente (no se pudo cerrar solo con los archivos revisados)
- **Subida de imagen de producto** (`imagen` en `POST /api/productos`): validar tipo real (firma del archivo, no solo `Content-Type`), extension permitida, tamano y nombre generado por el servidor. Vive en `ProductoServicio` y en `application.yml` (`spring.servlet.multipart.max-file-size`).
- **Limite de tamano del cuerpo JSON** y **paginacion** de los listados (`GET /api/ventas`, `/clientes`, `/pagos`...): hoy devuelven todo (API4).
- **`UsuarioDto.rol` ausente al crear:** confirmar que el valor por defecto de la entidad `Usuario` es `VENDEDOR` (minimo privilegio) y que `UsuarioServicio.actualizar` ignora un `rol` nulo.
- Vencimiento de tarjeta ya pasado y digito de control (Luhn) no se validan: se dejaron fuera porque las pruebas y los datos de demostracion usan tarjetas de prueba.

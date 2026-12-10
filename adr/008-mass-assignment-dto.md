# ADR-008 · El cliente no decide los campos sensibles (Mass Assignment)

**Estado:** Aceptado · **Familia:** Seguridad en APIs · Mass Assignment (OWASP API3:2023, propiedades a nivel de objeto)

## Contexto
Los controladores recibian la **entidad JPA** como cuerpo (`@RequestBody Usuario`, `Producto`, `Cliente`, `Categoria`; `@RequestPart Producto`). Jackson rellenaba cualquier propiedad del JSON, incluidos `id`, `creadoEn`/`actualizadoEn` e `imagenPath`. Un `POST` con `"id": 1` hacia que `save()` **actualizara el registro existente** en vez de crear uno nuevo. En `crear` de producto, un `imagenPath` enviado por el cliente se guardaba tal cual (apuntando a un archivo arbitrario). En `checkout` (un `Map`) se leian `usuarioId` y `estado` del cuerpo: se podia atribuir la venta a otro vendedor o crearla `ANULADA`.

## Decision
1. Un DTO por recurso (`UsuarioDto`, `ProductoDto`, `ClienteDto`, `CategoriaDto`) con **solo** los campos que el cliente puede decidir y `@JsonIgnoreProperties(ignoreUnknown = true)`. El controlador construye una **entidad nueva** con `aEntidad()`: `id`, fechas e `imagenPath` quedan nulos hasta que el servidor los asigna.
2. `checkout` ya no lee `usuarioId` ni `estado`: el vendedor es `UsuarioActual.id()` y el estado siempre `COMPLETADA`. El frontend dejo de pedir el "Vendedor (id)".
3. `rol` y `activo` si estan en `UsuarioDto` porque `/api/usuarios/**` es solo ADMIN (ADR-001) y son parte de administrar usuarios. El autoregistro no usa el DTO: construye la entidad a mano y fija `VENDEDOR` (ADR-001).
4. Las respuestas siguen devolviendo la entidad (la contrasena es `WRITE_ONLY`, ADR-003).

## Alternativas consideradas
- **`@JsonIgnore` / `@JsonProperty(READ_ONLY)` en la entidad:** descartada; mezcla el contrato de la API con la persistencia y es facil olvidar un campo nuevo.
- **`FAIL_ON_UNKNOWN_PROPERTIES = true` (rechazar con 400):** no sustituye al DTO y rompe clientes que mandan campos de mas. Se ignoran sin error.
- **Lista de campos en el servicio con `Map`:** mas codigo repetido y sin tipos.

## Consecuencias
- (+) Un campo nuevo en la entidad **no** queda expuesto automaticamente al cliente.
- (+) Un `id` enviado ya no puede pisar el registro de otro.
- (−) Hay que mantener cada DTO junto a su entidad.
- (−) Pendiente en otros pasos: validar los valores (`@Valid`) y el control por rol de cada accion (RBAC). `descuento` y `monto` siguen viniendo del cliente.

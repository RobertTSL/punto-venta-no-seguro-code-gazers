# ADR-007 · Cada objeto se autoriza en el servidor (BOLA)

**Estado:** Aceptado · **Familia:** Seguridad en APIs · BOLA (OWASP API1:2023)

## Contexto
Tras ADR-001 hay que iniciar sesion para usar la API, pero cualquier usuario autenticado podia pedir cualquier objeto cambiando el id de la URL: `GET /api/ventas/{id}`, `/{id}/items`, `POST /{id}/anular`, `GET /api/pagos/venta/{ventaId}`, y cobrar una venta ajena con `POST /api/pagos/procesar`. Los listados (`/api/ventas`, `/api/ventas/buscar`, `/api/ventas/cliente/{id}`, `/api/pagos`) devolvian las ventas y pagos de todos.

## Decision
1. Regla unica de propiedad en `UsuarioActual.puedeAccederA(propietarioId)`: el objeto es accesible si `venta.usuarioId` es el usuario de la **sesion** o si la sesion es ADMIN. Un objeto sin propietario solo lo ve un ADMIN.
2. Toda operacion por id pasa por `VentaServicio.ventaPropia(id)` / `PagoServicio.ventaPropia(ventaId)`. Si no existe o es ajeno lanza `RecursoNoEncontradoException`.
3. `ManejadorGlobalDeErrores` la convierte en **404** generico. Objeto ajeno e inexistente dan la misma respuesta, para que el atacante no pueda enumerar ids.
4. Los listados se acotan al propietario (`findByUsuarioId`, `findByClienteIdAndUsuarioId`, `findByVentaIdIn`); `buscar` filtra el resultado con `filtroDePropietario()`.

## Alternativas consideradas
- **403 para objeto ajeno:** descartada, confirma que el id existe.
- **`@PreAuthorize` con SpEL en cada metodo:** el `ManejadorGlobalDeErrores` captura toda `Exception`, y repetiria la regla en muchos sitios; una sola funcion es mas facil de auditar.
- **Confiar en el `usuarioId` del cuerpo:** nunca; el usuario sale de la sesion.

## Consecuencias
- (+) Un VENDEDOR solo ve, cobra y anula sus ventas; ADMIN conserva visibilidad total.
- (+) Una sola regla de propiedad que probar (`VentaBolaTest`, `PagoBolaTest`).
- (−) Una consulta extra a la BD por peticion (`UsuarioActual.usuario()` ya se consultaba antes).
- (−) Fuera de alcance de este paso, siguen pendientes: `usuarioId`/`estado` del cuerpo en `checkout` (Mass Assignment), `@Valid` y RBAC por accion.

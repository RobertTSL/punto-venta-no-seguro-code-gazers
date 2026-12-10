# ADR-010 · El rol se exige en el servidor, accion por accion (RBAC)

**Estado:** Aceptado · **Familia:** Seguridad en APIs · RBAC (OWASP API5 Broken Function Level Authorization · ASVS V4)

## Contexto
`SecurityConfig` ya filtra por URL (`/api/**` autenticado, `denyAll` por defecto, algunas rutas solo ADMIN), pero esa lista vive lejos de los controladores: un endpoint nuevo o una regla de URL mal escrita deja una accion de administracion abierta a cualquier VENDEDOR. Los controladores de usuarios y categorias todavia llevaban el comentario "VULNERABILIDAD (BAC)": nada en el propio metodo exigia el rol. El guard de rol del frontend es solo UX (ADR-001).

## Decision
1. **Segunda barrera en el metodo** (defensa en profundidad): `@SoloAdmin` (anotacion propia, = `@PreAuthorize("hasAuthority('ROL_ADMIN')")`) sobre cada accion de administracion. La seguridad por metodo se activa en `ConfiguracionSeguridadMetodos` (`@EnableMethodSecurity`); sin ella las anotaciones se ignoran en silencio, y por eso hay una prueba que las ejecuta de verdad (`RbacMetodosTest`).
2. **Matriz de permisos**

| Recurso | ADMIN | VENDEDOR |
|---|---|---|
| Usuarios (todo) | si | no, salvo cambiar **su propia** contrasena |
| Productos y categorias: crear, editar, eliminar | si | no |
| Productos y categorias: leer | si | si |
| Clientes: leer, crear, editar | si | si |
| Clientes: eliminar | si | no |
| Ventas: carrito, checkout, ver y anular las **propias** | si | si |
| Ventas ajenas | si | no (BOLA, ADR-007) |
| Pagos: procesar, listar, ver por venta | si | si (acotado al dueno, ADR-007) |
| Pagos: `/tarjeta` y `/configuracion` | si | no |

3. **Cambiar contrasena:** `@PreAuthorize("@autorizacion.adminOPropio(#id)")` (bean `Autorizacion`, que reutiliza `UsuarioActual.puedeAccederA`, el mismo criterio que BOLA). Reemplaza a `@SoloAdmin` de la clase porque la anotacion del metodo tiene precedencia.
4. Se niega con **403** (`ManejadorGlobalDeErrores` ya convierte `AccessDeniedException`). Para objetos de otro usuario sigue siendo 404 (ADR-007): el 403 es por *funcion*, el 404 por *objeto*.
5. Las reglas de `SecurityConfig` se mantienen: si una falla, la otra sigue cerrando.
6. **Excepcion en `SecurityConfig`:** `POST /api/usuarios/*/password` exige solo sesion iniciada y va antes de la regla de ADMIN sobre `/api/usuarios/**`. Sin ella el VENDEDOR recibia 403 por URL y nunca llegaba al `@PreAuthorize` que le permite cambiar **su propia** contrasena. Lo vigila `SeguridadAccesoTest`.

## Alternativas consideradas
- **Solo reglas por URL en `SecurityConfig`:** una sola barrera y lejos del codigo; se mantiene, pero no basta.
- **`if (!usuarioActual.esAdmin())` dentro de cada metodo:** repetido y facil de olvidar; la anotacion deja la regla a la vista.
- **Un permiso por accion (`PRODUCTO_ESCRIBIR`, ...):** mas fino, pero con dos roles es complejidad sin beneficio.

## Consecuencias
- (+) Llamar a un endpoint de administracion como VENDEDOR da 403 aunque se salte el frontend.
- (+) La regla esta junto al metodo y una prueba la vigila.
- (−) Si se agrega un endpoint nuevo hay que acordarse de anotarlo; `denyAll` y `/api/**` autenticado cubren lo demas.
- (−) **Pendiente / decision abierta:** `GET /api/ventas/inventario/movimientos` y `/inventario/producto/{id}` no estaban en la matriz y hoy los ve cualquier usuario autenticado, incluidos movimientos de ventas ajenas. Lo normal es dejarlos solo para ADMIN.
- (−) **Pendiente:** `DELETE /api/categorias/{id}` es un metodo vacio (aun no elimina); ahora exige ADMIN pero falta implementarlo.
- (−) Cambiar la propia contrasena no pide la contrasena actual.

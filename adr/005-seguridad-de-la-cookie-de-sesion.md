# ADR 005 · Seguridad de la cookie y del ciclo de vida de la sesión

**Estado:** Aceptado · **Familia:** Gestión segura de sesiones (OWASP A07:2021)

## Contexto
La autenticación es por sesión en el servidor con la cookie `PVSESSION`. Estaba configurada para ser robada y reutilizada:
`HttpOnly=false` (legible con `document.cookie`, así que cualquier XSS la roba), sin `Secure`, `SameSite=Lax`, vigencia
de 30 días y persistente; el login no renovaba el id (**fijación de sesión**); `POST /api/auth/fijar-sesion` dejaba
elegir el id; el logout no invalidaba la sesión (la cookie seguía funcionando); `GET /api/auth/sesion` devolvía el id;
HTTP Basic estaba habilitado (credenciales en cada petición y ventana emergente del navegador).

## Decisión
| Control | Antes | Ahora |
|---|---|---|
| `HttpOnly` | no | **sí**: JavaScript no puede leer la cookie |
| `Secure` | no | **sí** por defecto (`COOKIE_SECURE`, relajable solo por variable de entorno) |
| `SameSite` | Lax | **Strict**: no viaja en peticiones iniciadas desde otros sitios |
| Vigencia | 30 días, persistente | **30 min de inactividad**, no persiste al reiniciar |
| Fijación | el id no cambiaba | `request.changeSessionId()` al autenticar + `sessionFixation().changeSessionId()` |
| `fijar-sesion` | existía | **eliminado** |
| Logout | no invalidaba | `session.invalidate()` + `Set-Cookie` con `Max-Age=0` |
| Id de sesión en cuerpos | login y `/auth/sesion` | nunca; solo viaja en la cookie |
| HTTP Basic | habilitado | **deshabilitado**; 401 limpio con `HttpStatusEntryPoint` |

## Alternativas descartadas
- **JWT en localStorage:** lo lee cualquier XSS y no se revoca; la cookie HttpOnly con sesión en servidor es más segura aquí.
- **`SameSite=Lax`:** admite navegación de nivel superior desde otros sitios; el POS es de un solo origen, así que Strict no cuesta nada.
- **Activar CSRF con token:** valioso pero fuera del piso de esta unidad; `SameSite=Strict` ya mitiga la mayor parte. Queda como pendiente.

## Consecuencias
- (+) Un XSS ya no puede robar la sesión; un id plantado antes del login no sirve; cerrar sesión realmente la cierra.
- (−) `Secure` exige HTTPS. Chrome y Firefox lo aceptan en `http://localhost`; Safari o entrar por otra IP en HTTP requieren TLS (pendiente en nginx) o `COOKIE_SECURE=false` solo para pruebas locales.
- (−) Sesiones de 30 min: el usuario vuelve a iniciar sesión tras inactividad.

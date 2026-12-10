# ADR 003 · Minimizar la exposición de datos sensibles

**Estado:** Aceptado · **Familia:** Sensitive Data Exposure (OWASP A02:2021 / A09:2021)

## Contexto
El sistema devolvía, registraba y mostraba datos que nadie debería ver: la contraseña de cada usuario en
`GET /api/usuarios`, el PAN y el CVV completos de las tarjetas en `GET /api/pagos`, el objeto `Authentication`
(con el hash) en la respuesta del login, variables de entorno y contraseñas de BD en `/api/diagnostico`, el stack
trace de cualquier excepción, y contraseñas y tarjetas en los logs y en la tabla de auditoria.

## Decisión
Un dato sensible **no sale del servidor** salvo que sea estrictamente necesario, y entonces sale reducido:

| Dato | Antes | Ahora |
|---|---|---|
| Contraseña / hash | En el JSON de usuarios y del login | `@JsonProperty(WRITE_ONLY)`: se acepta, nunca se serializa |
| PAN | Completo en pagos, respuesta y facturas | Solo `**** **** **** 1111` (`Pago.getTarjetaEnmascarada`) |
| CVV | Guardado, devuelto y registrado | **No se guarda** ni se devuelve ni se registra |
| Clave de la pasarela | En código, log, respuesta y cookie | Variable de entorno; solo `****5b4c` en la vista de ADMIN |
| `/api/configuracion` | Secretos en claro | Valores de claves sensibles como `********` (`Enmascarador.esClaveSensible`) |
| `/api/diagnostico` | Variables de entorno, credenciales de BD | Solo versión de Java, SO y estado |
| Errores | Stack trace y clase de la excepción | Mensaje genérico + código de referencia (el detalle queda en el log) |
| Logs / auditoría | Contraseñas, PAN, CVV | Redactados (`Enmascarador.redactar`); el log ya no lleva el payload |
| Actuator | `*` (env, heapdump, configprops) | Solo `health` y `info`, sin detalles |
| Navegador | `console.log` de peticiones; secretos en localStorage, IndexedDB y cookie | Sin logs de datos; sin caché de secretos; CVV como `type="password"` |
| Contraseña por URL | `POST /usuarios/{id}/password?password=...` | En el cuerpo JSON |

## Alternativas descartadas
- **Filtrar solo en el frontend:** el atacante llama a la API directamente.
- **DTOs para toda la API:** más limpio pero toca todo el POS; se aplicó a lo sensible con anotaciones y vistas mínimas.
- **Mantener el CVV cifrado:** PCI DSS prohíbe almacenarlo después de la autorización; la única defensa válida es no tenerlo.

## Consecuencias
- (+) Un dump de respuestas, logs o auditoría ya no entrega credenciales ni tarjetas.
- (−) El historial anterior (`backend/logs/`) puede contener secretos: bórralo (ver README).
- (−) Editar un usuario ya no precarga su contraseña; dejarla vacía conserva la actual.

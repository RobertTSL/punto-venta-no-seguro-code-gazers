# ADR-001 · El control de acceso se decide en el servidor

**Estado:** Aceptado · **Familia:** Broken Access Control

## Contexto
La API era totalmente pública (`SecurityConfig`: `/api/**` → `permitAll`). La única "protección" era un guard en React que lee el rol de `localStorage`, que el usuario puede editar. Además el auto-registro aceptaba `"rol":"ADMIN"` del cliente.

## Decisión
1. En `SecurityConfig` la política es **deny by default**: solo `/api/auth/login`, `/api/auth/registro`, `/api/salud` y `/error` son públicas; el resto de `/api/**` exige sesión; las rutas sensibles (`/api/diagnostico`, `/api/configuracion/**`, `/api/reportes/base-datos`, `/api/usuarios/**`, `/actuator/**`) exigen `hasAuthority("ROL_ADMIN")`; cualquier otra ruta se deniega. Sin sesión → **401**; con sesión sin permiso → **403**.
2. El rol sale de la sesión del servidor (cargado de la BD al iniciar sesión). El cliente nunca decide su rol: `AuthServicio.registrar` siempre crea `VENDEDOR`.
3. El guard de React se conserva solo como mejora de interfaz, no como control de seguridad.

Se usa `hasAuthority("ROL_ADMIN")` y no `hasRole("ADMIN")` porque `hasRole` antepone `ROLE_` y este proyecto usa el prefijo `ROL_` (`AutoridadesDeRol.autoridadesDe`).

## Alternativas consideradas
- **Solo esconder las vistas en React:** descartada, el atacante llama a la API directo con `curl`.
- **`@PreAuthorize` en cada controlador:** válida, pero el `ManejadorGlobalDeErrores` atrapa toda `Exception` y devolvería el `AccessDeniedException` como 200 con stack trace. La regla en el filtro de seguridad corta antes de llegar al controlador.
- **Lista solo de rutas sensibles con el resto público:** descartada. Obliga a recordar cada ruta nueva; con deny by default lo olvidado queda protegido, no expuesto.

## Consecuencias
- (+) El control no se puede saltar manipulando el navegador; es fácil de auditar (una sola lista).
- (+) Autenticación (¿quién eres?) y autorización (¿qué puedes hacer?) quedan separadas: 401 vs 403.
- (−) Cada ruta pública nueva debe agregarse explícitamente a la lista de permitidas.
- (−) Un VENDEDOR que abra *Diagnóstico* ya no verá datos de configuración (devuelve 403).

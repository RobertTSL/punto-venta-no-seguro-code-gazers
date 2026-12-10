# Reporte de auditoría · Avance U2 (las seis familias de la Unidad 2)

**Sistema:** punto-venta-no-seguro (Spring Boot 4.1 + Java 21 · React 19 · MySQL 8.4)
**Alcance de este reporte:** *Broken Access Control* y *SSRF*, el endurecimiento contra *XSS* con cabeceras *CSP* (versión fusionada de las dos ramas de trabajo) *Exposición de datos sensibles*, *Cifrado en reposo* y *Gestión segura de sesiones*.
**Rama:** `endurecimiento-u2` · **Herramientas de IA usadas:** _(declara aquí la herramienta, p. ej. Claude, y conserva tus prompts)_

> Las líneas citadas son del código **original** (antes del fix), rama `main`.

## Resumen

| ID | Familia | Hallazgo | Severidad | STRIDE | OWASP Top 10 (2021) | Estado |
|---|---|---|---|---|---|---|
| BAC-01 | Broken Access Control | Endpoints sensibles sin autenticación ni rol | **Crítica** | I, E | A01 | Corregido (PR 1) |
| BAC-02 | Broken Access Control | Auto-registro permite elegir el rol ADMIN | **Crítica** | E | A01 | Corregido (PR 1) |
| BAC-03 | Broken Access Control | El rol "se valida" solo en el navegador | Alta | E | A01 | Mitigado por BAC-01 (el servidor decide) |
| SSRF-01 | SSRF | `/api/integraciones/consultar-url` consulta cualquier URL | **Alta** | I, E | A10 | Corregido (PR 2) |
| SSRF-02 | SSRF | `/api/integraciones/enviar` hace POST a cualquier URL | Alta | T, E | A10 | Corregido (PR 2) |
| SSRF-03 | SSRF | `/api/integraciones/verificar-host` permite escanear puertos | Media | I | A10 | Corregido (PR 2) |
| XSS-01 | XSS | Descripción de producto y reporte HTML se renderizan sin escapar; sesión en `localStorage`; sin CSP | Alta | T, I | A03 | Corregido (PR 3) |
| DATA-01 | Datos sensibles | `GET /api/usuarios` y registro devuelven la contraseña; el login devuelve el `Authentication` completo (principal con hash, credenciales) | **Crítica** | I | A02 | Corregido (PR 4) |
| DATA-02 | Datos sensibles | PAN y CVV completos en `GET /api/pagos`, en la respuesta de `procesar` y en facturas; `/pagos/tarjeta` enumera tarjetas | **Crítica** | I | A02 | Corregido (PR 4) |
| DATA-03 | Datos sensibles | `/api/diagnostico` y `/configuracion/variables` entregan variables de entorno, contraseña de BD y secretos; `/api/configuracion` devuelve claves en claro | **Crítica** | I | A02, A05 | Corregido (PR 4) |
| DATA-04 | Datos sensibles | Contraseñas, PAN, CVV y claves de la pasarela en logs y en la tabla `auditoria`; `show-sql`, DEBUG | Alta | I, R | A09 | Corregido (PR 4) |
| DATA-05 | Datos sensibles | Stack trace, clase y mensaje de excepciones devueltos al cliente (`ManejadorGlobalDeErrores`, `include-stacktrace: always`) | Alta | I | A05 | Corregido (PR 4) |
| DATA-06 | Datos sensibles | Secretos (claves de pasarela, JWT, SMTP, contraseña de BD) escritos en `application.yml`, `PagoServicio` y `docker-compose.yml`; Actuator expone `env` y `heapdump` | Alta | I | A05 | Corregido (PR 4) |
| DATA-07 | Datos sensibles | El navegador imprime peticiones (contraseñas, tarjetas) en consola y copia secretos a localStorage, IndexedDB y cookie legible; contraseña por URL | Alta | I | A02 | Corregido (PR 4) |
| CRYPTO-01 | Cifrado en reposo | Contraseñas en texto plano (`CodificadorEnClaro`) | **Crítica** | I, S | A02 | Corregido (PR 5) |
| CRYPTO-02 | Cifrado en reposo | PAN, titular y vencimiento sin cifrar; CVV almacenado | **Crítica** | I | A02 | Corregido (PR 5) |
| CRYPTO-03 | Cifrado en reposo | Datos personales de clientes y secretos de `configuracion` sin cifrar | Alta | I | A02 | Corregido (PR 5) |
| SES-01 | Sesiones | Cookie `PVSESSION` sin `HttpOnly` (legible con `document.cookie`), sin `Secure`, `SameSite=Lax` | **Alta** | S, I | A07 | Corregido (PR 6) |
| SES-02 | Sesiones | Fijación de sesión: el login no renueva el id y `POST /api/auth/fijar-sesion` permite elegirlo | **Alta** | S, E | A07 | Corregido (PR 6) |
| SES-03 | Sesiones | El logout no invalida la sesión en el servidor; vigencia de 30 días y persistente | Alta | S, R | A07 | Corregido (PR 6) |
| SES-04 | Sesiones | HTTP Basic habilitado (credenciales en cada petición); `/auth/sesion` y el login devuelven el id de sesión | Media | I, S | A07 | Corregido (PR 6) |
| CTRL-01 | Broken Access Control | Consultas de movimientos de inventario abiertas a cualquier usuario autenticado sin filtro BOLA (`VentaServicio.movimientosDe`, `buscarMovimientos`) | **Media** | I | A01 | Corregido |
| CTRL-02 | Broken Access Control | `UsuarioServicio.actualizar` permite modificar `rol` y `activo` sin validar el usuario actual ni proteger contra auto-degradación/auto-bloqueo; `eliminar` no valida existencia ni auto-borrado | **Media** | E, T | A01 | Corregido |
| CTRL-03 | Broken Access Control / IDOR | `UsuarioActual.usuarioForzado` devuelve el `idSolicitado` sin contrastarlo con la sesión actual | **Alta** | E, I | A01 | Pendiente |
| CTRL-04 | Identification and Authentication Failures | `UsuariosDetailsService` autentica usuarios sin verificar el estado `activo` de la cuenta (además usa consulta SQL concatenada) | **Alta** | S, E | A07 | Corregido |
| CTRL-05 | Security Misconfiguration | Protección CSRF deshabilitada (`csrf.disable()`) y política CORS abierta (`allowedOriginPatterns("*")` con `allowCredentials(true)`) | **Media** | S, T | A05 | Pendiente |
| CTRL-06 | Identification and Authentication Failures | Sin límite de sesiones concurrentes (`maximumSessions`) ni bloqueo o *rate limiting* ante intentos fallidos de login | **Media** | S, D | A07 | Corregido |
| CTRL-07 | Insecure Design / Business Logic | `VentaServicio` confía en el precio unitario enviado por el cliente al agregar al carrito y permite descontar stock dejándolo negativo | **Alta** | T | A04 | Corregido |
| SEC-01 | Git Leaks / Cryptographic Failures | Secretos históricos expuestos en commits anteriores del repositorio (`root123`, `app123`, `sk_live_…`, `correo-admin-2024`) sin escaneo `gitleaks` en CI | **Alta** | I, E | A02, A05 | Mitigado en rama actual (pendiente rotación/limpieza Git) |
| SEC-02 | Sensitive Data Exposure | Credenciales de prueba/semilla documentadas (`admin`/`admin`, `admin2`/`123456`) y posibles trazas en logs históricos (`backend/logs/`) | **Media** | I | A02, A09 | Pendiente |
| SEC-03 | Cryptographic Failures | `APP_CRYPTO_KEY` reside en variable de entorno y memoria sin rotación automática ni gestión mediante KMS/HSM | **Baja** | I | A02 | Riesgo residual aceptado |

*Nota:* en la edición 2025 del Top 10, SSRF se agrupa dentro de A01. Usa la versión que se vio en clase.

---

## BAC-01 · Endpoints sensibles sin autenticación ni rol

- **Dónde:** `SecurityConfig.java:39-43` (`/api/**` → `permitAll`), `ConfiguracionControlador.java:28` (`/api/configuracion`), `:41-67` (`/api/diagnostico`), `ReporteControlador.java:50` (`/api/reportes/base-datos`), `UsuarioControlador.java:16-19` (`/api/usuarios`), `application.yml:60-64` (Actuator expuesto).
- **Pasos para reproducir (sin sesión):**
  ```bash
  curl -s http://localhost:8080/api/diagnostico            # variables de entorno + usuario/clave de MySQL (root/root123)
  curl -s http://localhost:8080/api/configuracion          # secreto JWT, claves de la pasarela, clave del correo
  curl -s http://localhost:8080/api/reportes/base-datos    # estructura de la BD
  curl -s http://localhost:8080/api/usuarios               # todos los usuarios, con su contraseña
  ```
  _Evidencia: [pega aquí captura / salida de cada comando]_
- **Impacto en el negocio:** cualquiera en internet obtiene las credenciales de la base de datos, las claves de cobro con tarjeta y la lista de usuarios con sus contraseñas. Con eso puede robar o alterar ventas, cobrar a nombre de la tienda y entrar como administrador.
- **Severidad (Crítica):** no requiere cuenta, se explota con un solo `curl` (facilidad máxima) y expone secretos que dan control total del sistema (impacto máximo).
- **STRIDE:** **I**nformation disclosure (se filtran secretos) y **E**levation of privilege (los secretos permiten actuar como admin).

## BAC-02 · Escalada de privilegios en el auto-registro

- **Dónde:** `AuthServicio.java:36` (`datos.getOrDefault("rol", ...)`) y `:57` (`usuario.setRol(rol)`); `Registro.jsx:12-14` y `:60` (el formulario manda `rol`).
- **Pasos para reproducir:**
  ```bash
  curl -s -X POST http://localhost:8080/api/auth/registro \
    -H 'Content-Type: application/json' \
    -d '{"username":"intruso","password":"x","rol":"ADMIN"}'
  # la respuesta trae "rol":"ADMIN"; ahora inicia sesión como intruso/x y tendrás vistas de administrador
  ```
- **Impacto:** cualquier persona se convierte en administrador. Sin corregir esto, el control de BAC-01 se salta creando una cuenta ADMIN.
- **Severidad (Crítica):** anónimo, un request, privilegio máximo.
- **STRIDE:** **E**levation of privilege.

## BAC-03 · El rol se confía al cliente

- **Dónde:** `App.jsx:21-32` (`RutaProtegida`), `ContextoAuth.jsx:8-17` y `:56` (el rol sale de `localStorage`), `Layout.jsx:21-23`.
- **Pasos para reproducir:** inicia sesión como `vendedor/vendedor` → DevTools → *Application → Local Storage → `pv_usuario`* → cambia `authorities` a `[{"authority":"ROL_ADMIN"}]` → recarga: aparece el menú **Usuarios** y la ruta `/usuarios` abre.
- **Impacto:** la barrera es solo visual. Antes del fix la API tampoco comprobaba nada, así que además los datos se leían.
- **Severidad (Alta):** requiere sesión (cualquier vendedor), un cambio en DevTools.
- **STRIDE:** **E**levation of privilege.
- **Remediación:** el control real pasa al servidor (BAC-01). El guard de React se queda solo como comodidad de interfaz.

---

## SSRF-01 · Consulta de URL arbitraria

- **Dónde:** `IntegracionControlador.java:22-26`, `IntegracionServicio.java:26-48` (`cliente.getForObject(url, ...)` con la URL tal cual), `Reportes.jsx:9` y `:35-44` (pantalla *Reportes → Verificar URL de proveedor*).
- **Pasos para reproducir:**
  ```bash
  # El backend consulta a sí mismo (localhost dentro del contenedor) y devuelve el contenido:
  curl -s -X POST "http://localhost:8080/api/integraciones/consultar-url?url=http://localhost:8080/api/salud"
  # Servicios internos de la red de Docker que no se publican hacia afuera:
  curl -s -X POST "http://localhost:8080/api/integraciones/consultar-url?url=http://adminer:8080/"
  ```
  También desde la pantalla *Reportes*, campo "Verificar URL de proveedor".
  _Evidencia: [captura]_
- **Impacto:** el atacante usa al POS como "proxy" hacia la red interna: lee servicios que no deberían ser alcanzables, y en un servidor en la nube podría pedir `169.254.169.254` (metadatos con credenciales de la nube).
- **Severidad (Alta):** no necesita autenticación y alcanza la red interna. Sería Crítica en la nube por los metadatos.
- **STRIDE:** **I**nformation disclosure; **E**levation (pivote hacia servicios internos).

## SSRF-02 · POST a URL arbitraria
- **Dónde:** `IntegracionControlador.java:28`, `IntegracionServicio.java:54-71`. Misma causa que SSRF-01 pero además envía un cuerpo a un servicio interno (**T**ampering).
- **Reproducir:** `curl -s -X POST "http://localhost:8080/api/integraciones/enviar?url=http://localhost:8080/api/salud" -H 'Content-Type: application/json' -d '{}'`

## SSRF-03 · Escáner de puertos
- **Dónde:** `IntegracionControlador.java:34`, `IntegracionServicio.java:77-94`. La respuesta (`abierto`, `error`) permite mapear qué puertos/servicios existen.
- **Reproducir:** `curl -s "http://localhost:8080/api/integraciones/verificar-host?host=mysql&puerto=3306"`

---

## DATA-01 … DATA-07 · Exposición de datos sensibles

La API entregaba datos que el cliente nunca necesita, y el sistema los escribía en logs, auditoría y consola. Ver
`adr/003-exposicion-de-datos-sensibles.md` para la tabla antes/ahora. Resumen de la prueba de concepto original:

```
GET /api/usuarios            -> [{"username":"admin","password":"admin", ...}]
GET /api/pagos               -> [{"numeroTarjeta":"4111111111111111","cvv":"123", ...}]
GET /api/diagnostico         -> variablesEntorno, conexionBaseDatos.password="root123", configuracionSecreta
POST /api/pagos/procesar     -> { "numeroTarjeta": "...", "cvv": "...", "apiKeyUtilizada": "sk_live_..." }
cualquier excepcion          -> { "stackTrace": "java.lang.NullPointerException at com.curso.pv..." }
```

## CRYPTO-01 … CRYPTO-03 · Cifrado en reposo

Todo el contenido sensible de la BD estaba en claro, de modo que un volcado, un respaldo o una inyección SQL lo
entregaba completo. Ver `adr/004-cifrado-en-reposo.md` (BCrypt para contraseñas, AES-256-GCM para datos recuperables,
índice ciego HMAC para buscar por PAN, clave maestra en `APP_CRYPTO_KEY`, migración al arrancar).

## SES-01 … SES-04 · Gestión de sesiones

Pruebas de concepto originales:

```
# SES-01: con un XSS (o desde DevTools) la cookie se lee y se exfiltra
document.cookie                                  -> "PVSESSION=7B1F...; "
# SES-02: fijación. El atacante planta SU id y la victima inicia sesion con el
POST /api/auth/fijar-sesion?sessionId=ID-DEL-ATACANTE   (el id no cambia al hacer login)
# SES-03: cerrar sesion no sirve
POST /api/auth/logout  ->  GET /api/reportes/resumen  con la MISMA cookie  -> 200
```

Corrección y decisiones: `adr/005-seguridad-de-la-cookie-de-sesion.md` y `adr/006-secretos-y-configuracion.md`.

## Correcciones

| PR | Qué corrige | Archivos | Pruebas (rojo → verde) |
|---|---|---|---|
| 1 · `fix/bac-control-acceso-servidor` | BAC-01, BAC-02 (y BAC-03 al validar en servidor) | `SecurityConfig.java` (deny by default), `AuthServicio.java` | `SeguridadAccesoTest`, `RegistroEscaladaDePrivilegiosTest` |
| 2 · `fix/ssrf-allowlist` | SSRF-01, 02, 03 | `ValidadorUrlDestino.java` (nuevo), `IntegracionServicio.java`, `IntegracionControlador.java`, `application.yml` | `ValidadorUrlDestinoTest`, `IntegracionServicioSsrfTest` |
| 3 · `fix/xss-csp` | XSS-01 | `ReporteServicio.java` (escape HTML), `SecurityConfig.java` (CSP de la API), `nginx.conf` (CSP del frontend), `Productos.jsx`, `ContextoAuth.jsx` (sin `localStorage`) | `ReporteHtmlXssTest`, `xss.test.jsx`, `auth.test.jsx` |
| 4 · `fix/datos-sensibles` | DATA-01 … DATA-07 | `Usuario.java` (password write-only), `Pago.java`, `PagoServicio.java`, `PagoControlador.java`, `AuthControlador.java`, `ConfiguracionControlador.java`, `ManejadorGlobalDeErrores.java`, `ServicioAuditoria.java`, `Enmascarador.java` (nuevo), `application.yml`, `docker-compose.yml`, `.env.example`, `Pagos.jsx`, `Usuarios.jsx`, `Diagnostico.jsx`, `FacturaDetalle.jsx`, `client.js` | `EnmascaradorTest`, `PagoDatosSensiblesTest`, `ServicioAuditoriaRedactaTest`, `LoginNoExponeCredencialesTest`, `ManejadorGlobalDeErroresTest`, `datos-sensibles.test.jsx` |
| 5 · `fix/cifrado-en-reposo` | CRYPTO-01 … CRYPTO-03 | `ServicioCifrado.java`, `Convertidor*.java`, `MigradorDatosSensibles.java` (nuevos), `SecurityConfig.java` (BCrypt), `AuthServicio.java`, `UsuarioServicio.java`, `Cliente.java`, `Configuracion.java`, `Pago.java`, `init.sql` | `ServicioCifradoTest`, `UsuarioDatosSensiblesTest`, `RegistroEscaladaDePrivilegiosTest` |
| 6 · `fix/sesiones-seguras` | SES-01 … SES-04 | `application.yml` (cookie y timeout), `SecurityConfig.java` (anti-fijación, sin Basic), `AuthControlador.java` (`changeSessionId`, logout, sin `fijar-sesion`), `docker-compose.yml`, `.env.example` | `SesionSeguraTest`, `ConfiguracionSesionTest`, `SeguridadAccesoTest` |

ADRs: `adr/001-control-de-acceso-en-el-servidor.md`, `adr/002-prevencion-ssrf-allowlist.md`, `adr/003-exposicion-de-datos-sensibles.md`, `adr/004-cifrado-en-reposo.md`, `adr/005-seguridad-de-la-cookie-de-sesion.md`, `adr/006-secretos-y-configuracion.md`.

## Riesgo residual y pendientes (para la Unidad 3 / recomendación a la dirección)

- **Deny by default ya aplicado:** solo `/api/auth/login`, `/api/auth/registro`, `/api/salud` y `/error` son públicas; el resto de `/api/**` exige sesión y las rutas sensibles exigen `ROL_ADMIN`. Pendiente: autorización por rol/dueño en el resto de recursos (un VENDEDOR autenticado todavía puede llamar a endpoints que no son de su área).
- **CSRF desactivado y CORS abierto**: `SameSite=Strict` mitiga la mayor parte del CSRF, pero lo correcto es activar el token anti-CSRF (Unidad 3). HTTP Basic ya está deshabilitado.
- **SSRF, DNS rebinding:** el validador resuelve el DNS y la petición lo resuelve de nuevo. Un atacante que controle el DNS de un dominio *permitido* podría cambiar la respuesta entre ambos pasos. Mitigación futura: conectar directamente a la IP ya validada.
- Los hosts de la allowlist son confiables por definición: si el proveedor es comprometido, el POS le seguirá hablando.
- **Gestión de la clave de cifrado:** `APP_CRYPTO_KEY` vive en una variable de entorno y en la memoria del backend. No hay rotación automática ni KMS/HSM. Perderla implica perder los datos cifrados.
- **Transporte:** el tráfico navegador→nginx y backend→MySQL sigue sin TLS (`useSSL=false`, HTTP). El cifrado en reposo no protege los datos en tránsito (familia *Transporte / TLS*).
- **Usuario `root` de MySQL** sigue siendo el que usa el backend; falta una cuenta con privilegios mínimos.
- **`Secure` necesita HTTPS:** nginx aún no termina TLS. En HTTP solo funciona en `localhost` (Chrome/Firefox); en otros casos `COOKIE_SECURE=false` solo para pruebas locales.
- **Una sesión por usuario sin límite** (no hay `maximumSessions`) y no hay bloqueo por intentos fallidos de login.
- **SQL Injection:** las consultas `*ConsultasInseguras` siguen concatenando (incluida la del login). Con BCrypt la contraseña ya no se compara en claro, pero la inyección sigue siendo explotable.
- **Datos históricos fuera de la BD:** `backend/logs/` y los respaldos previos pueden contener contraseñas y tarjetas. Bórralos y rota las credenciales que ya estuvieron expuestas (`root123`, `sk_live_…`, `correo-admin-2024`).
- `documento` y `nombre` de clientes siguen sin cifrar porque se buscan con `LIKE`.

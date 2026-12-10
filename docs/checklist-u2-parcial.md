# Checklist U2 (las seis familias de la Unidad 2)

| Control | Familia | OWASP 2021 | STRIDE | Estado en el POS |
|---|---|---|---|---|
| Autenticación exigida en endpoints sensibles | BAC | A01 | I, E | ✅ Corregido (`SecurityConfig`) |
| Autorización por rol validada en el servidor | BAC | A01 | E | ✅ Corregido (`hasAuthority("ROL_ADMIN")`) |
| No confiar en el rol que manda el cliente (registro) | BAC | A01 | E | ✅ Corregido (`AuthServicio`) |
| Guard de rol en cliente solo como UX | BAC | A01 | E | ✅ Aceptado (ADR-001) |
| Deny by default en toda la API | BAC | A01 | E | ✅ Corregido (`anyRequest().denyAll()` + `/api/**` autenticado) |
| Actuator restringido | BAC / Config | A01, A05 | I | ✅ Restringido a ADMIN y reducido a `health` (ADR-011) |
| Allowlist de destinos salientes | SSRF | A10 | I, E | ✅ Corregido (`ValidadorUrlDestino`) |
| Bloqueo de IP privadas / loopback / link-local | SSRF | A10 | I, E | ✅ Corregido |
| Solo `https` y puerto 443 | SSRF | A10 | T | ✅ Corregido |
| Sin seguir redirecciones, con timeouts | SSRF | A10 | I | ✅ Corregido |
| Errores genéricos hacia el cliente | SSRF | A10 | I | ✅ Corregido |
| Protección contra DNS rebinding (conectar a la IP validada) | SSRF | A10 | I | ❌ Riesgo residual |
| Salida HTML escapada (reporte HTML, descripción de producto) | XSS | A03 | T, I | ✅ Corregido (`HtmlUtils.htmlEscape`, React sin `dangerouslySetInnerHTML`) |
| CSP estricta en el frontend (nginx) | XSS | A03, A05 | T, I | ✅ Corregido (`nginx.conf`) |
| CSP y anti-clickjacking en la API | XSS | A05 | T | ✅ Corregido (`SecurityConfig`) |
| Sesión/rol fuera de `localStorage` | XSS / BAC | A01, A03 | I, E | ✅ Corregido (`ContextoAuth.jsx`, rol desde `/auth/yo`) |
| Contraseña nunca en una respuesta (usuarios, registro, login) | Datos sensibles | A02 | I | ✅ Corregido (`@JsonProperty(WRITE_ONLY)`, login mínimo) |
| PAN enmascarado y CVV no almacenado ni devuelto | Datos sensibles | A02 | I | ✅ Corregido (`Pago`, `PagoServicio`) |
| Secretos fuera del código y del repositorio (`.env`) | Datos sensibles | A05 | I | ✅ Corregido (`application.yml`, `docker-compose.yml`) |
| Diagnóstico y configuración sin secretos; Actuator solo `health,info` | Datos sensibles | A05 | I | ✅ Corregido (`ConfiguracionControlador`) |
| Errores genéricos al cliente, detalle solo en el log | Datos sensibles | A05 | I | ✅ Corregido (`ManejadorGlobalDeErrores`) |
| Logs y auditoría sin contraseñas, tarjetas ni claves | Datos sensibles | A09 | I, R | ✅ Corregido (`ServicioAuditoria`, `Enmascarador`) |
| Navegador sin logs de datos ni caché de secretos | Datos sensibles | A02 | I | ✅ Corregido (`client.js`, `Diagnostico.jsx`) |
| Contraseñas con BCrypt (costo 12) | Cifrado en reposo | A02 | I, S | ✅ Corregido (`SecurityConfig`) |
| PAN, titular, vencimiento, PII de clientes y secretos con AES-256-GCM | Cifrado en reposo | A02 | I | ✅ Corregido (`ServicioCifrado`, convertidores JPA) |
| Clave de cifrado fuera del código; la app falla cerrada sin ella | Cifrado en reposo | A02 | I | ✅ Corregido (`APP_CRYPTO_KEY`) |
| Datos anteriores migrados al arrancar | Cifrado en reposo | A02 | I | ✅ Corregido (`MigradorDatosSensibles`) |
| Cookie de sesión `HttpOnly` + `Secure` + `SameSite=Strict` | Sesiones | A07 | S, I | ✅ Corregido (`application.yml`) |
| Sesión: id renovado al iniciar sesión (anti-fijación) y `fijar-sesion` eliminado | Sesiones | A07 | S, E | ✅ Corregido (`AuthControlador`, `SecurityConfig`) |
| Logout invalida la sesión y borra la cookie; expiración 30 min | Sesiones | A07 | S, R | ✅ Corregido (`AuthControlador`, `application.yml`) |
| HTTP Basic deshabilitado | Sesiones | A07 | S | ✅ Corregido (`SecurityConfig`) |
| Secretos fuera del código (`.env`) y prueba que lo vigila | Configuración | A05 | I | ✅ Corregido (`ConfiguracionSesionTest`) |
| BOLA: la venta/pago debe ser del usuario (404 si no); listados acotados al dueño | API (API1) | A01 | I, T, E | ✅ Corregido (`VentaServicio`, `PagoServicio`, `UsuarioActual`, ADR-007) |
| Mass Assignment: DTO sin `id`, fechas ni `imagenPath`; checkout sin `usuarioId` ni `estado` del cuerpo | API (API3) | A01, A04 | T, E | ✅ Corregido (`*Dto`, `VentaServicio`, ADR-008) |
| Validación de esquema: `@Valid` + DTO con formato, longitud y listas cerradas; errores 400 sin reflejar el valor | API (API3/API4) | A03, A04 | T, D | ✅ Corregido (`*Dto`, `ManejadorGlobalDeErrores`, ADR-009) |
| Validación de parámetros de consulta/ruta, errores del cliente (405/404/406/413) y contraseñas en bytes (BCrypt) | API (API3/API4) | A03, A04 | T, D | ✅ Corregido (`*Controlador`, `ManejadorGlobalDeErrores`, `LimitesBcrypt`, ADR-009 revisión) |
| Validación de la imagen de producto (tipo real, tamaño), límite del cuerpo JSON y paginación | API (API4) | A04, A05 | D | ❌ Pendiente |
| RBAC por accion en el servidor (`@SoloAdmin`, matriz ADMIN/VENDEDOR, contraseña propia) | API (API5) | A01 | E | ✅ Corregido (`*Controlador`, `Autorizacion`, `ConfiguracionSeguridadMetodos`, ADR-010) |
| Token anti-CSRF | Sesiones | A01 | T | ❌ Pendiente (mitigado con `SameSite=Strict`) |
| TLS en transporte (nginx y MySQL) | Transporte | A02 | I | ❌ Pendiente |
| Rotación de la clave / KMS | Cifrado en reposo | A02 | I | ❌ Pendiente |
| Backend sin root (contenedor con usuario 10001, sin capacidades) | Despliegue | A05 | E | ✅ Corregido (`backend/Dockerfile`, `docker-compose.yml`, ADR-011) |
| Base de datos sin usuario root: la app usa la cuenta `app`; root con clave aleatoria y solo local; sin `local-infile` ni claves en `init.sql` | Despliegue | A05, A07 | E, I | ✅ Corregido (`docker-compose.yml`, `init.sql`, ADR-011) |
| Una sola puerta: backend y MySQL sin puertos publicados; Adminer solo con perfil | Despliegue | A05 | I | ✅ Corregido (`docker-compose.yml`, ADR-011) |
| Pruebas de hardening (Dockerfile, compose, actuator, init.sql) | Pruebas | A05 | — | ✅ `HardeningDespliegueTest` |
| Análisis estático con SonarQube (backend + frontend, cobertura JaCoCo) | Automatización | A06 | — | 🟡 Configurado (`docker-compose.sonar.yml`, `scripts/analisis-sonar.*`); falta ejecutarlo y revisar hallazgos |

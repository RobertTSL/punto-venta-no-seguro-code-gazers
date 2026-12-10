# ADR 006 · Manejo de secretos y configuración

**Estado:** Aceptado · **Familia:** Gestión segura de sesiones / configuración (OWASP A05:2021)

## Contexto
Las claves de la pasarela, el secreto JWT, la contraseña SMTP y las credenciales de MySQL estaban escritas en
`application.yml`, en `PagoServicio.java` y en `docker-compose.yml`; es decir, en git para siempre. `.env.example`
traía valores reales y Actuator publicaba `env` y `heapdump`.

## Decisión
1. Los secretos entran **solo por variables de entorno** (`.env`, que está en `.gitignore`). `application.yml` solo tiene
   marcadores `${VARIABLE}`; `PagoServicio` recibe la clave con `@Value`.
2. `docker-compose.yml` **exige** `MYSQL_ROOT_PASSWORD`, `MYSQL_APP_PASSWORD` y `APP_CRYPTO_KEY` (falla con un mensaje
   claro si faltan) y ya no trae contraseñas escritas. `.env.example` solo trae marcadores.
3. La clave de cifrado en reposo (`APP_CRYPTO_KEY`) nunca vive en el código ni en la base de datos; sin ella el backend no arranca.
4. Actuator solo publica `health` e `info`, sin detalles. MySQL y Adminer se publican en `127.0.0.1`.
5. La prueba `ConfiguracionSesionTest` lee el `application.yml` real y falla si reaparece un secreto o se afloja la cookie.

## Consecuencias
- (+) El repositorio ya no contiene credenciales vigentes.
- (−) **Los secretos que estuvieron en el historial de git siguen ahí**: rótalos (`root123`, `app123`, `sk_live_…`, `correo-admin-2024`).
- (−) El backend sigue conectándose como `root`; falta una cuenta con privilegios mínimos.
- (−) Las variables de entorno son visibles para quien pueda ejecutar `docker inspect`; un gestor de secretos sería el siguiente paso.

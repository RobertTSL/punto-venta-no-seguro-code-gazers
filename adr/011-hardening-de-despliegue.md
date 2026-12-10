# ADR-011 · Hardening del despliegue y análisis estático (SonarQube)

**Estado:** Aceptado · **Familia:** Automatización y despliegue seguro (OWASP A05 Security Misconfiguration · ASVS V14)

## Contexto
El código ya estaba corregido, pero el despliegue seguía abierto: el contenedor del backend corría como **root**, la aplicación se conectaba a MySQL como **root** (con una clave que hasta aparecía en la documentación), `init.sql` traía una cuenta con contraseña escrita en el repositorio (`app123`), MySQL tenía `--local-infile=1`, el puerto 8080 del backend y el de MySQL estaban publicados en el equipo (saltándose al frontend) y Actuator exponía `health` e `info`. Un fallo de la aplicación (por ejemplo una inyección SQL o una ejecución de código) heredaba esos privilegios.

## Decisión
1. **Backend sin root.** `backend/Dockerfile` crea el usuario `10001:10001` sin shell ni home y hace `USER 10001:10001`; solo `/app/logs` y `/app/uploads` son escribibles. En compose: `cap_drop: ALL` y `no-new-privileges`. Los logs y las subidas van a volúmenes con nombre (con carpetas del host el usuario sin privilegios no podría escribir).
2. **Base de datos sin usuario root.** El backend usa la cuenta `app` (`MYSQL_USER`, clave en `.env`), con privilegios solo sobre su base (`GRANT ALL ON punto_venta.*`, sin privilegios globales como `FILE` o `SUPER`). `root` queda con clave aleatoria (`MYSQL_RANDOM_ROOT_PASSWORD`) y solo desde dentro del contenedor (`MYSQL_ROOT_HOST=localhost`). `init.sql` ya no crea usuarios ni contiene contraseñas. Se quitó `--local-infile=1`.
3. **Actuator mínimo.** `management.endpoints.access.default=none` y solo `health` habilitado y expuesto, sin detalles. Además `SecurityConfig` lo mantiene solo para ADMIN y nginx no reenvía `/actuator`.
4. **Una sola puerta.** Solo el frontend publica puerto (5173). Backend y MySQL no publican nada. Adminer no arranca salvo con `--profile herramientas`.
5. **Frontend sin root.** `nginxinc/nginx-unprivileged` (puerto 8080 dentro del contenedor) y `server_tokens off`.
6. **Análisis con SonarQube.** `docker-compose.sonar.yml` levanta SonarQube Community + PostgreSQL en un stack aparte; JaCoCo genera la cobertura y `scripts/analisis-sonar.*` lanza el análisis de backend y frontend. El token se pasa por variable de entorno, nunca en el repositorio.
7. **Prueba:** `HardeningDespliegueTest` lee los archivos reales de despliegue y falla si alguien vuelve a poner root, publicar puertos, ampliar Actuator o escribir credenciales en `init.sql`.

## Alternativas consideradas
- **Quitar solo el usuario root del backend y dejar la conexión como root:** deja a la aplicación como dueña de todo el servidor MySQL; no.
- **Permisos mínimos por tabla (solo SELECT/INSERT/UPDATE/DELETE):** mejor, pero `ddl-auto: update` necesita crear y alterar tablas; pasar a `validate` y separar la migración queda como paso futuro.
- **Actuator en otro puerto no publicado:** más aislado, pero añade configuración de seguridad extra para poco beneficio con `health` solamente.
- **Sistema de archivos del backend de solo lectura (`read_only`):** se valoró, pero requiere tmpfs y pruebas de arranque; queda como mejora.

## Consecuencias
- (+) Un compromiso del backend ya no da root en el contenedor ni sobre el servidor MySQL.
- (+) Nada de lo interno (backend, base de datos, Actuator) es alcanzable desde fuera sin pasar por nginx.
- (+) Cero credenciales en `init.sql`; `docker-compose.yml` solo referencia variables de `.env`.
- (−) **Hay que recrear el volumen de MySQL** para que `root` quede con clave aleatoria y local: `docker compose down -v && docker compose up --build`.
- (−) Los datos de `backend/logs` y `backend/uploads` del equipo ya no se usan (ahora son volúmenes de Docker).
- (−) Los comandos `curl http://localhost:8080/...` de la guía de demostración ya no funcionan: ahora es `http://localhost:5173/api/...`.
- (−) **Pendiente:** TLS entre backend y MySQL (`useSSL=false`), `ddl-auto: validate` con una cuenta de solo DML, límites de CPU/memoria, imagen del backend fijada por *digest*, y escaneo de secretos (gitleaks) en CI.

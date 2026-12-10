# SonarQube y hardening: cómo correrlo, verificarlo y defenderlo

Requisito del proyecto final, punto 4: *análisis con SonarQube y hardening (backend sin root, actuator mínimo, base de datos sin usuario root)*. Las decisiones están en `adr/011-hardening-de-despliegue.md`.

## 1. Levantar SonarQube (antes de la presentación)

1. En tu `.env` agrega `SONAR_DB_PASSWORD=<una clave>` (ya viene en `.env.example`).
2. `docker compose -f docker-compose.sonar.yml up -d` y espera 1-2 minutos: http://localhost:9000
3. Primer ingreso: `admin` / `admin` (pide cambiar la clave).
4. **Crear el proyecto:** *Create a local project* → nombre `Punto de Venta seguro`, **clave `punto-venta`**, rama principal `main` → *Use the global setting* para el código nuevo → *Create project*.
5. **Crear el token:** en el asistente elige *Locally* → *Generate* (o *Mi cuenta → Security → Generate Tokens*, tipo *Project Analysis Token*). Cópialo: solo se muestra una vez.

## 2. Correr el análisis

```powershell
# PowerShell (Windows)
$env:SONAR_TOKEN = "sqp_xxxxxxxx"
.\scripts\analisis-sonar.ps1
```
```bash
# bash / Git Bash / Linux / macOS
export SONAR_TOKEN=sqp_xxxxxxxx && ./scripts/analisis-sonar.sh
```
El script ejecuta `mvnw clean verify` (compila, corre **todas las pruebas con JaCoCo** y genera la cobertura) y luego el escáner de SonarQube sobre `backend/` y `frontend/src`. Al terminar imprime la URL del resultado: http://localhost:9000/dashboard?id=punto-venta

Si el análisis se queja de la carpeta base (`sonar.projectBaseDir`) o de rutas del frontend, comenta esas propiedades `sonar.*` del `backend/pom.xml` y analiza solo el backend; el resto sigue igual.

## 3. Qué esperar (predicción leyendo el código: **no es un escaneo real**, confírmalo con el tuyo)

| Posible hallazgo | Dónde | ¿Se corrige? | Qué decir |
|---|---|---|---|
| **Inyección SQL** (reglas de vulnerabilidad: consulta construida con texto del usuario) | los 8 `*ConsultasInseguras.java` | **Queda** | Es otra familia (inyección), fuera de las 6 de la Unidad 2 y de este proyecto. ADR-009 ya lo dice: la validación de parámetros reduce lo que llega pero **no sustituye** las consultas parametrizadas. Es la primera corrección recomendada. |
| **CSRF deshabilitado** (*Security Hotspot*) | `SecurityConfig` (`csrf.disable()`) | Se revisa y se marca | API con cookie `SameSite=Strict` + `HttpOnly`; mitigado, token anti-CSRF pendiente (checklist). |
| **CORS** (*Hotspot*) | `CorsConfig` | Se revisa | Confirmar que solo permite el origen del frontend. |
| Cobertura de código | todo | Parcial | Las pruebas están orientadas a seguridad; no cubren servicios ni entidades. |
| *Code smells* (inyección por campo, métodos largos, comentarios, `Optional`...) | varios | Se priorizan | No son vulnerabilidades; se explican por severidad. |

**Quality Gate:** en la primera ejecución todo el código cuenta como *código nuevo* y el *Sonar way* exige, entre otras cosas, ≥ 80 % de cobertura, calificación de seguridad A y 100 % de *hotspots* revisados. **Lo más probable es que falle**, y está bien: lo que se evalúa es explicar el resultado (qué corrigieron, qué queda y por qué), no maquillarlo. Revisa cada *Security Hotspot* y márcalo como *Safe*/*Fixed* **solo con una justificación real**.

## 4. Verificar el hardening en vivo

```bash
docker compose down -v && docker compose up --build -d     # -v: recrea MySQL para aplicar root aleatorio/local
docker exec pv-backend id                                   # uid=10001(pv) gid=10001(pv)  -> NO es root
docker compose ps                                           # backend y mysql sin "0.0.0.0:...->" (sin puertos publicados)
curl -i http://localhost:8080/api/salud                     # falla: conexion rechazada (el backend no se publica)
curl -i http://localhost:5173/api/salud                     # 200 por la unica puerta (nginx)
docker exec -it pv-mysql mysql -uapp -p -e "SELECT user,host FROM mysql.user; SHOW GRANTS;"
#   root solo en 'localhost'; app en '%' con privilegios solo sobre punto_venta.*
docker logs pv-mysql 2>&1 | findstr "GENERATED ROOT PASSWORD"   # (Linux/macOS: grep) la unica vez que existe la clave de root
```
Y la prueba automática que vigila todo lo anterior (falla si alguien lo deshace): `mvnw test -Dtest=HardeningDespliegueTest`.

Si el compose se queja de `SPRING_DATASOURCE_PASSWORD`, revisa que tu `.env` tenga `MYSQL_APP_PASSWORD` (ya no se usa `MYSQL_ROOT_PASSWORD`; si lo dejas, no pasa nada).

## 5. Guion corto para la defensa (por persona)

- **Hardening:** «El backend corría como root y se conectaba a MySQL como root. Ahora el contenedor usa el usuario 10001 sin capacidades, la aplicación entra con una cuenta que solo toca su base, root tiene clave aleatoria y solo local, Actuator expone únicamente `health`, y la única puerta es nginx.» Demuestra con `id`, `docker compose ps` y el `curl` al 8080.
- **SonarQube:** muestra el panel, el *Quality Gate* y qué condiciones fallan; abre una vulnerabilidad (inyección SQL), di por qué queda; abre un *hotspot* (CSRF) y di cómo se mitiga.
- **Pruebas:** corre `HardeningDespliegueTest`, cambia `USER 10001:10001` por `USER root` y muestra que la prueba falla.

## 6. Problemas frecuentes

| Síntoma | Causa / arreglo |
|---|---|
| SonarQube no arranca o se reinicia | Poca memoria en Docker Desktop (le conviene ≥ 4 GB). Ver `docker logs pv-sonarqube`. |
| `Not authorized` al analizar | Token mal copiado o caducado: genera otro. |
| El backend no escribe logs/archivos | Estás usando carpetas del host en vez de los volúmenes `backend-logs` / `backend-uploads`. |
| Aparece `Access denied for user 'app'` | El volumen de MySQL es viejo con otra clave: `docker compose down -v`. |

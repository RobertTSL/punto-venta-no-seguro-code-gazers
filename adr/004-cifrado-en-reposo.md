# ADR 004 · Cifrado en reposo y hash de contraseñas

**Estado:** Aceptado · **Familia:** Cryptographic Failures (OWASP A02:2021)

## Contexto
Todo se guardaba en claro: contraseñas (`CodificadorEnClaro`), PAN y CVV, datos personales de clientes y secretos
de `configuracion`. Un volcado de la BD, un respaldo robado o una inyección SQL (aún presente en otras rutas)
entregaba todo de inmediato.

## Decisión
1. **Contraseñas → BCrypt (costo 12).** Hash lento con sal propia; no reversible. Reemplaza a `CodificadorEnClaro`.
2. **Datos recuperables → AES-256-GCM** (`ServicioCifrado`), con convertidores JPA transparentes
   (`ConvertidorPan`, `ConvertidorDatoPersonal`, `ConvertidorSecreto`):
   - PAN, titular y vencimiento de `pagos`; email, teléfono y dirección de `clientes`; `configuracion.valor`.
   - IV aleatorio de 12 bytes por valor; GCM autentica: si alguien altera el dato, descifrar **falla**.
   - El contexto (`pagos.numero_tarjeta`, …) va como AAD: un cifrado copiado a otra columna no descifra.
   - Formato `enc:v1:<base64(IV‖cifrado‖etiqueta)>`; el prefijo versionado permite rotar.
3. **Buscar sin descifrar → índice ciego.** `pagos.numero_tarjeta_hash` = HMAC-SHA-256 del PAN con una subclave
   distinta. Reemplaza la búsqueda SQL por PAN en claro (que además era inyectable). `ultimos4` permite mostrar la tarjeta.
4. **Gestión de la clave.** Una sola clave maestra de 32 bytes en `APP_CRYPTO_KEY` (variable de entorno / `.env`,
   no versionada). De ella se derivan con HMAC dos subclaves (cifrado e índice). Sin clave válida la aplicación
   **no arranca** (falla cerrada). Docker Compose también se niega a iniciar si falta.
5. **Migración de lo existente** (`MigradorDatosSensibles`, al arrancar, idempotente): hashea contraseñas en claro,
   cifra lo anterior, ensancha columnas, elimina CVV y redacta la auditoría histórica. No imprime valores.
6. **Columnas ensanchadas** (`VARCHAR(512)`): el texto cifrado es más largo que el original.

## Alternativas descartadas
- **Cifrado de disco/volumen o TDE de MySQL:** protege el disco pero no un dump lógico ni una SQLi; es complementario.
- **AES-CBC / ECB:** sin autenticación (CBC) o con patrones visibles (ECB). GCM autentica.
- **SHA-256 simple para buscar:** un atacante prueba los 10^16 PAN posibles; HMAC con clave lo impide.
- **Clave en `application.yml` o en la BD:** quien lee uno lee el otro.

## Consecuencias
- (+) Un dump de la BD no revela tarjetas, datos de clientes, secretos ni contraseñas.
- (−) **Perder `APP_CRYPTO_KEY` = perder los datos cifrados.** Respáldala fuera del repositorio y de la BD.
- (−) Rotar la clave exige un proceso de re-cifrado (el prefijo `v1` lo deja preparado, no está implementado).
- (−) No se puede filtrar con `LIKE` por email/teléfono/dirección (se cifran); `documento` y `nombre` siguen en claro para la búsqueda.
- (−) La clave vive en memoria del backend: quien comprometa el proceso la obtiene. Un KMS/HSM sería el siguiente paso.

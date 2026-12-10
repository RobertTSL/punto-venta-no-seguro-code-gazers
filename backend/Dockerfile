# --- Imagen de build ---
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app

# Cache de dependencias
COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B clean package -DskipTests

# --- Imagen de ejecucion ---
FROM eclipse-temurin:21-jre

# Hardening (ADR-011): el proceso NO corre como root. UID/GID fijos y numericos (10001) para que
# tambien se pueda exigir "runAsNonRoot" en otros orquestadores; sin shell de login ni home.
RUN groupadd --system --gid 10001 pv \
 && useradd --system --uid 10001 --gid 10001 --no-create-home --shell /usr/sbin/nologin pv

WORKDIR /app

# Unicas carpetas donde la aplicacion puede escribir (logs y subidas)
RUN mkdir -p /app/logs /app/uploads && chown -R 10001:10001 /app

COPY --from=build --chown=10001:10001 /app/target/punto-venta-backend.jar app.jar

USER 10001:10001

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]

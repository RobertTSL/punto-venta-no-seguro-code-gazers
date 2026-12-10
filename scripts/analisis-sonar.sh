#!/usr/bin/env bash
# Analisis SonarQube del proyecto (backend + frontend). Linux / macOS / Git Bash.
#   1) docker compose -f docker-compose.sonar.yml up -d      (esperar a http://localhost:9000)
#   2) crear el proyecto "punto-venta" y un token en la interfaz (ver docs/sonarqube-y-hardening.md)
#   3) export SONAR_TOKEN=sqp_...   &&   ./scripts/analisis-sonar.sh
set -euo pipefail
: "${SONAR_TOKEN:?Define primero SONAR_TOKEN (el token se crea en SonarQube y no se guarda en el repo)}"

cd "$(dirname "$0")/../backend"
./mvnw -B clean verify org.sonarsource.scanner.maven:sonar-maven-plugin:sonar -Dsonar.token="$SONAR_TOKEN"

# Analisis SonarQube del proyecto (backend + frontend). Windows / PowerShell.
#   1) docker compose -f docker-compose.sonar.yml up -d      (esperar a http://localhost:9000)
#   2) crear el proyecto "punto-venta" y un token en la interfaz (ver docs/sonarqube-y-hardening.md)
#   3) $env:SONAR_TOKEN = "sqp_..."   ;   .\scripts\analisis-sonar.ps1
$ErrorActionPreference = "Stop"
if (-not $env:SONAR_TOKEN) { throw "Define primero la variable SONAR_TOKEN (el token se crea en SonarQube y no se guarda en el repo)." }

Push-Location (Join-Path $PSScriptRoot "..\backend")
try {
    # verify = compila, corre las pruebas con JaCoCo y genera el informe de cobertura; despues analiza
    .\mvnw.cmd -B clean verify org.sonarsource.scanner.maven:sonar-maven-plugin:sonar "-Dsonar.token=$env:SONAR_TOKEN"
} finally {
    Pop-Location
}

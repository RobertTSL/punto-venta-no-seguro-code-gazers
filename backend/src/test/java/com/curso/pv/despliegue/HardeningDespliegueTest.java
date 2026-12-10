package com.curso.pv.despliegue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Familia: hardening del despliegue (ADR-011). Lee los archivos reales de despliegue del repositorio
 * (Dockerfile, docker-compose.yml, application.yml, init.sql) y comprueba que la defensa sigue puesta.
 * Sin el hardening (backend como root, conexion a MySQL como root, puertos publicados, actuator completo)
 * estas pruebas FALLAN. Si se ejecutan fuera del repositorio (sin docker-compose.yml) se omiten.
 */
class HardeningDespliegueTest {

    private static Path raiz;

    @BeforeAll
    static void ubicarLaRaizDelRepositorio() {
        Path dir = Path.of("").toAbsolutePath();
        while (dir != null && !Files.exists(dir.resolve("docker-compose.yml"))) {
            dir = dir.getParent();
        }
        assumeTrue(dir != null, "No se encontro docker-compose.yml: prueba omitida fuera del repositorio");
        raiz = dir;
    }

    private static String leer(String relativa) throws IOException {
        return Files.readString(raiz.resolve(relativa)).replace("\r\n", "\n") + "\n";
    }

    /** Texto de un servicio de compose: desde "  nombre:" hasta el siguiente elemento de 2 espacios o raiz. */
    private static String servicio(String compose, String nombre) {
        Matcher m = Pattern.compile("(?m)^  " + Pattern.quote(nombre) + ":\n((?: {4}.*\n|\n)*)").matcher(compose);
        assertTrue(m.find(), "No existe el servicio " + nombre + " en docker-compose.yml");
        return m.group(1);
    }

    private static boolean tieneClave(String bloque, String clave) {
        return Pattern.compile("(?m)^ {4}" + Pattern.quote(clave) + ":").matcher(bloque).find();
    }

    // ---------- Backend sin root ----------

    @Test
    void elBackendNoCorreComoRoot() throws IOException {
        String dockerfile = leer("backend/Dockerfile");
        Matcher m = Pattern.compile("(?m)^USER\\s+(\\S+)\\s*$").matcher(dockerfile);
        String ultimo = null;
        while (m.find()) {
            ultimo = m.group(1);   // la ultima instruccion USER es la de la imagen final
        }
        assertTrue(ultimo != null, "El Dockerfile del backend no declara USER: correria como root");
        String usuario = ultimo.split(":")[0];
        assertFalse(usuario.equals("root") || usuario.equals("0"), "El backend corre como root: " + ultimo);
    }

    // ---------- Una sola puerta: solo el frontend publica puertos ----------

    @Test
    void soloElFrontendPublicaPuertosPorDefecto() throws IOException {
        String compose = leer("docker-compose.yml");
        assertFalse(tieneClave(servicio(compose, "backend"), "ports"), "El backend publica puertos en el host");
        assertFalse(tieneClave(servicio(compose, "mysql"), "ports"), "MySQL publica puertos en el host");
        assertTrue(tieneClave(servicio(compose, "frontend"), "ports"), "El frontend debe ser la puerta de entrada");
    }

    @Test
    void adminerNoArrancaSiNoSePideConElPerfilHerramientas() throws IOException {
        assertTrue(tieneClave(servicio(leer("docker-compose.yml"), "adminer"), "profiles"),
                "Adminer (administracion de la BD) arrancaria siempre");
    }

    // ---------- Base de datos sin usuario root ----------

    @Test
    void elBackendNoSeConectaAMysqlComoRoot() throws IOException {
        String backend = servicio(leer("docker-compose.yml"), "backend");
        assertFalse(Pattern.compile("SPRING_DATASOURCE_USERNAME:\\s*\"?root\"?\\s*$", Pattern.MULTILINE).matcher(backend).find(),
                "docker-compose conecta el backend como root");
        String yml = leer("backend/src/main/resources/application.yml");
        assertFalse(Pattern.compile("SPRING_DATASOURCE_USERNAME:\\s*root").matcher(yml).find(),
                "application.yml tiene root como usuario por defecto");
    }

    @Test
    void rootDeMysqlNoTieneClaveConocidaNiAceptaConexionesRemotas() throws IOException {
        String mysql = servicio(leer("docker-compose.yml"), "mysql");
        assertFalse(mysql.contains("MYSQL_ROOT_PASSWORD"), "La clave de root se define a mano en compose");
        assertTrue(Pattern.compile("MYSQL_RANDOM_ROOT_PASSWORD:\\s*\"?yes\"?").matcher(mysql).find(),
                "La clave de root debe ser aleatoria");
        assertTrue(Pattern.compile("MYSQL_ROOT_HOST:\\s*localhost").matcher(mysql).find(),
                "root solo debe poder conectarse desde dentro del contenedor");
    }

    @Test
    void mysqlNoPermiteLeerArchivosDelServidorConLoadDataLocal() throws IOException {
        String mysql = servicio(leer("docker-compose.yml"), "mysql");
        assertFalse(mysql.contains("local-infile=1"), "local-infile esta habilitado");
    }

    @Test
    void elScriptDeInicioNoCreaUsuariosNiGuardaContrasenasEnElRepositorio() throws IOException {
        String sql = leer("database/init.sql").toUpperCase();
        assertFalse(sql.contains("IDENTIFIED BY"), "init.sql contiene una contrasena escrita en el repositorio");
        assertFalse(sql.contains("CREATE USER"), "init.sql crea usuarios: deben salir de docker-compose/.env");
    }

    // ---------- Actuator minimo ----------

    @Test
    void actuatorSoloExponeHealth() throws IOException {
        String yml = leer("backend/src/main/resources/application.yml");
        Matcher m = Pattern.compile("(?m)^\\s+include:\\s*\"?([^\"\\n]+?)\"?\\s*$").matcher(yml);
        assertTrue(m.find(), "No se encontro management.endpoints.web.exposure.include");
        assertEquals("health", m.group(1).trim(), "Actuator expone mas que health");
    }

    @Test
    void actuatorTieneTodoDeshabilitadoPorDefecto() throws IOException {
        String yml = leer("backend/src/main/resources/application.yml");
        assertTrue(Pattern.compile("(?m)^\\s+default:\\s*none\\s*$").matcher(yml).find(),
                "management.endpoints.access.default debe ser none");
        assertTrue(Pattern.compile("(?m)^\\s+show-details:\\s*never\\s*$").matcher(yml).find(),
                "health no debe mostrar detalles");
    }
}

package com.curso.pv.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Familia: gestion segura de sesiones (y secretos fuera del codigo).
 * Lee el application.yml REAL: si alguien afloja la cookie o vuelve a escribir un secreto, se pone en rojo.
 */
class ConfiguracionSesionTest {

    private static Properties cargar() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        return yaml.getObject();
    }

    @Test
    void laCookieDeSesionEsHttpOnlySecureYSameSiteStrict() {
        Properties p = cargar();
        assertEquals("true", p.getProperty("server.servlet.session.cookie.http-only"));
        assertEquals("strict", p.getProperty("server.servlet.session.cookie.same-site"));
        // Secure por defecto: solo se relaja con la variable COOKIE_SECURE, nunca en el codigo
        assertEquals("${COOKIE_SECURE:true}", p.getProperty("server.servlet.session.cookie.secure"));
    }

    @Test
    void laSesionExpiraEnMinutosYNoSePersiste() {
        Properties p = cargar();
        assertEquals("30m", p.getProperty("server.servlet.session.timeout"));
        assertEquals("false", p.getProperty("server.servlet.session.persistent"));
    }

    @Test
    void ningunSecretoEstaEscritoEnElYml() {
        Properties p = cargar();
        for (String clave : new String[]{"spring.datasource.password", "app.pasarela-api-key", "app.pasarela-secret",
                "app.jwt-secret", "app.smtp-password", "app.facturacion.api-token", "app.crypto.key"}) {
            String valor = p.getProperty(clave);
            assertTrue(valor != null && valor.startsWith("${") && valor.endsWith("}"),
                    clave + " debe venir de una variable de entorno, no escrita en el yml");
        }
        String todo = p.toString();
        for (String filtrado : new String[]{"root123", "sk_live_", "s3cr3t", "correo-admin-2024", "tok_9a8b"}) {
            assertFalse(todo.contains(filtrado), "no debe aparecer en el yml: " + filtrado);
        }
    }

    @Test
    void erroresYActuatorNoRevelanDetalles() {
        Properties p = cargar();
        assertEquals("never", p.getProperty("server.error.include-stacktrace"));
        assertEquals("never", p.getProperty("server.error.include-message"));
        assertEquals("health", p.getProperty("management.endpoints.web.exposure.include"));
        assertEquals("never", p.getProperty("management.endpoint.health.show-details"));
    }
}

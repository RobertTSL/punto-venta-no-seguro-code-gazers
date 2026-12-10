package com.curso.pv.common;

import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

/**
 * Activa @PreAuthorize / @SoloAdmin. Sin esto las anotaciones se ignoran EN SILENCIO.
 * Es seguro que tambien este activado en SecurityConfig: Spring importa la configuracion una sola vez.
 */
@Configuration
@EnableMethodSecurity
public class ConfiguracionSeguridadMetodos {
}

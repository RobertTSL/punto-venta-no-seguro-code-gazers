package com.curso.pv.config;

import com.curso.pv.recurso.SaludController;
import com.curso.pv.reporte.ReporteControlador;
import com.curso.pv.reporte.ReporteServicio;
import com.curso.pv.security.UsuariosDetailsService;
import com.curso.pv.usuario.UsuarioControlador;
import com.curso.pv.usuario.UsuarioServicio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.mockito.Mockito.mock;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Familia: Broken Access Control + cabecera CSP.
 *
 * Usa la SecurityConfig REAL con controladores reales y dependencias simuladas
 * (sin base de datos). Sin el fix (permitAll en toda la API) estas pruebas FALLAN:
 * un anonimo recibiria 200 con secretos en vez de 401.
 */
@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = SeguridadAccesoTest.Config.class)
class SeguridadAccesoTest {

    @Configuration
    @EnableWebMvc
    @Import({SecurityConfig.class, ConfiguracionControlador.class, UsuarioControlador.class,
            ReporteControlador.class, SaludController.class})
    static class Config {
        @Bean ConfiguracionRepositorio configuracionRepositorio() { return mock(ConfiguracionRepositorio.class); }
        @Bean ConfiguracionConsultasInseguras configuracionConsultas() { return mock(ConfiguracionConsultasInseguras.class); }
        @Bean UsuariosDetailsService usuariosDetailsService() { return mock(UsuariosDetailsService.class); }
        @Bean UsuarioServicio usuarioServicio() { return mock(UsuarioServicio.class); }
        @Bean ReporteServicio reporteServicio() { return mock(ReporteServicio.class); }
    }

    @Autowired
    private WebApplicationContext contexto;

    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    // Las autoridades del POS se llaman "ROL_<rol>" (ver AutoridadesDeRol.autoridadesDe)
    private static RequestPostProcessor vendedor() {
        return user("vendedor").authorities(new SimpleGrantedAuthority("ROL_VENDEDOR"));
    }

    private static RequestPostProcessor admin() {
        return user("admin").authorities(new SimpleGrantedAuthority("ROL_ADMIN"));
    }

    private static final String[] SOLO_ADMIN = {
            "/api/diagnostico", "/api/configuracion", "/api/configuracion/variables",
            "/api/reportes/base-datos", "/api/usuarios",
            "/api/pagos/configuracion", "/api/pagos/tarjeta"
    };

    // ---------- Ataque 1: entrar sin sesion y leer datos internos ----------

    @Test
    void anonimoNoPuedeLeerEndpointsSensibles() throws Exception {
        for (String ruta : SOLO_ADMIN) {
            mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
        }
    }

    // Familia: sesiones. Sin sesion -> 401 limpio y SIN el desafio de HTTP Basic (ya no esta habilitado)
    @Test
    void sinSesionLaApiNoPideCredencialesBasic() throws Exception {
        mvc.perform(get("/api/reportes/resumen"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("WWW-Authenticate"));
        // enviar credenciales Basic ya no autentica
        mvc.perform(get("/api/reportes/resumen").header("Authorization", "Basic YWRtaW46YWRtaW4="))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anonimoNoPuedeLeerElResto_DeLaApi() throws Exception {
        mvc.perform(get("/api/reportes/resumen")).andExpect(status().isUnauthorized());
    }

    // ---------- Escalada vertical: un VENDEDOR no entra a rutas de ADMIN ----------

    @Test
    void vendedorNoPuedeEntrarARutasDeAdmin() throws Exception {
        for (String ruta : SOLO_ADMIN) {
            mvc.perform(get(ruta).with(vendedor())).andExpect(status().isForbidden());
        }
    }

    // ---------- Camino feliz: no se rompe lo legitimo ----------

    @Test
    void adminSiPuedeEntrarARutasDeAdmin() throws Exception {
        mvc.perform(get("/api/diagnostico").with(admin())).andExpect(status().isOk());
        mvc.perform(get("/api/configuracion").with(admin())).andExpect(status().isOk());
        mvc.perform(get("/api/usuarios").with(admin())).andExpect(status().isOk());
    }

    @Test
    void vendedorAutenticadoSiPuedeUsarLaApiNormal() throws Exception {
        mvc.perform(get("/api/reportes/resumen").with(vendedor())).andExpect(status().isOk());
    }

    // ADR-010: la regla de URL no debe bloquear que un VENDEDOR cambie SU contrasena (el metodo decide si es la suya),
    // pero el resto de /api/usuarios/** sigue siendo solo de ADMIN y un anonimo no pasa.
    @Test
    void vendedorPasaLaReglaDeUrlParaCambiarContrasenaPeroNoParaOtrasAccionesDeUsuarios() throws Exception {
        String cuerpo = "{\"password\":\"ClaveSegura123\"}";
        mvc.perform(post("/api/usuarios/5/password").with(vendedor())
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo)).andExpect(status().isOk());
        mvc.perform(post("/api/usuarios/5/password")
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo)).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/usuarios/5").with(vendedor())).andExpect(status().isForbidden());
        mvc.perform(get("/api/usuarios/5").with(vendedor())).andExpect(status().isForbidden());
    }

    @Test
    void healthCheckSigueSiendoPublico() throws Exception {
        mvc.perform(get("/api/salud")).andExpect(status().isOk());
    }

    // ---------- CSP ----------

    @Test
    void laApiEnvia_ContentSecurityPolicy() throws Exception {
        mvc.perform(get("/api/salud"))
                .andExpect(header().string("Content-Security-Policy", org.hamcrest.Matchers.containsString("default-src 'none'")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }
}

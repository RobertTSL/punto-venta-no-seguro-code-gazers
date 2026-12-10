package com.curso.pv.auth;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Familia: exposicion de datos sensibles en el login (respuesta y logs). */
class LoginNoExponeCredencialesTest {

    @Test
    void laRespuestaYElLogDelLoginNoLlevanContrasenaNiHash() throws Exception {
        var autoridad = new SimpleGrantedAuthority("ROL_ADMIN");
        var principal = User.withUsername("admin").password("$2a$HASH-SECRETO").authorities(autoridad).build();
        AuthenticationManager manager = mock(AuthenticationManager.class);
        when(manager.authenticate(any())).thenReturn(
                new UsernamePasswordAuthenticationToken(principal, "CREDENCIAL-SECRETA", List.of(autoridad)));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new AuthControlador(
                manager, mock(HttpSessionSecurityContextRepository.class), mock(AuthServicio.class))).build();

        Logger logger = (Logger) LoggerFactory.getLogger(AuthControlador.class);
        ListAppender<ILoggingEvent> capturador = new ListAppender<>();
        capturador.start();
        logger.addAppender(capturador);
        String cuerpo;
        try {
            cuerpo = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"admin\",\"password\":\"mi-clave-super-secreta\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value("admin"))
                    .andExpect(jsonPath("$.principal").doesNotExist())
                    .andExpect(jsonPath("$.credenciales").doesNotExist())
                    .andExpect(jsonPath("$.sessionId").doesNotExist())
                    .andReturn().getResponse().getContentAsString();
        } finally {
            logger.detachAppender(capturador);
        }

        for (String secreto : new String[]{"HASH-SECRETO", "CREDENCIAL-SECRETA", "mi-clave-super-secreta"}) {
            assertFalse(cuerpo.contains(secreto), "la respuesta no debe contener " + secreto);
        }
        String log = capturador.list.stream().map(ILoggingEvent::getFormattedMessage).collect(Collectors.joining("\n"));
        assertFalse(log.contains("mi-clave-super-secreta"), "el log no debe contener la contrasena");
    }
}

package com.curso.pv.auth;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Familia: gestion segura de sesiones.
 *  - Fijacion de sesion: el id plantado ANTES del login deja de servir.
 *  - Logout: invalida la sesion en el servidor y borra la cookie.
 *  - El endpoint que permitia elegir el id de sesion ya no existe.
 */
class SesionSeguraTest {

    private MockMvc mvc() {
        AuthenticationManager manager = mock(AuthenticationManager.class);
        when(manager.authenticate(any())).thenReturn(new UsernamePasswordAuthenticationToken(
                "admin", "x", List.of(new SimpleGrantedAuthority("ROL_ADMIN"))));
        return MockMvcBuilders.standaloneSetup(new AuthControlador(
                manager, mock(HttpSessionSecurityContextRepository.class), mock(AuthServicio.class))).build();
    }

    @Test
    void elLoginCambiaElIdentificadorDeLaSesionPreexistente() throws Exception {
        MockHttpSession sesionDelAtacante = new MockHttpSession();
        String idPlantado = sesionDelAtacante.getId();

        mvc().perform(post("/api/auth/login").session(sesionDelAtacante)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"x\"}"))
                .andExpect(status().isOk());

        assertNotEquals(idPlantado, sesionDelAtacante.getId(),
                "tras autenticarse, el id de sesion que conocia el atacante debe haber cambiado");
    }

    @Test
    void elLogoutInvalidaLaSesionYBorraLaCookie() throws Exception {
        MockHttpSession sesion = new MockHttpSession();

        mvc().perform(post("/api/auth/logout").session(sesion))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("PVSESSION="),
                        org.hamcrest.Matchers.containsString("Max-Age=0"),
                        org.hamcrest.Matchers.containsString("HttpOnly"),
                        org.hamcrest.Matchers.containsString("Secure"),
                        org.hamcrest.Matchers.containsString("SameSite=Strict"))));

        assertTrue(sesion.isInvalid(), "la sesion debe quedar invalidada en el servidor");
    }

    @Test
    void yaNoExisteElEndpointQueFijabaLaSesion() throws Exception {
        mvc().perform(post("/api/auth/fijar-sesion").param("sessionId", "ID-DEL-ATACANTE"))
                .andExpect(status().isNotFound());
    }

    @Test
    void elLoginNoDevuelveElIdentificadorDeSesionEnElCuerpo() throws Exception {
        String cuerpo = mvc().perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"x\"}"))
                .andReturn().getResponse().getContentAsString();
        assertFalse(cuerpo.contains("sessionId"));
    }
}

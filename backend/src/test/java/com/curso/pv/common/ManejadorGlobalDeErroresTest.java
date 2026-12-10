package com.curso.pv.common;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Familia: exposicion de datos sensibles. El cliente nunca recibe stack traces ni detalles internos. */
class ManejadorGlobalDeErroresTest {

    @RestController
    static class Falla {
        @GetMapping("/boom")
        public String boom() {
            throw new RuntimeException("jdbc:mysql://mysql:3306/punto_venta user=root password=root123");
        }

        @GetMapping("/credenciales")
        public String credenciales() {
            throw new BadCredentialsException("Bad credentials para admin");
        }

        @GetMapping("/invalido")
        public String invalido() {
            throw new IllegalArgumentException("detalle interno");
        }
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Falla())
            .setControllerAdvice(new ManejadorGlobalDeErrores()).build();

    @Test
    void unErrorInternoNoRevelaMensajeClaseNiStackTrace() throws Exception {
        String cuerpo = mvc.perform(get("/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("Error interno del servidor"))
                .andExpect(jsonPath("$.referencia").exists())
                .andExpect(jsonPath("$.stackTrace").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        for (String interno : new String[]{"root123", "jdbc:mysql", "RuntimeException", "com.curso", "at com."}) {
            assertFalse(cuerpo.contains(interno), "no debe filtrarse: " + interno);
        }
    }

    @Test
    void credencialesInvalidasDan401ConMensajeGenerico() throws Exception {
        String cuerpo = mvc.perform(get("/credenciales"))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        assertFalse(cuerpo.contains("BadCredentialsException"));
        assertFalse(cuerpo.contains("admin"));
    }

    @Test
    void unaSolicitudInvalidaDa400SinElDetalleInterno() throws Exception {
        String cuerpo = mvc.perform(get("/invalido"))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();
        assertTrue(cuerpo.contains("Solicitud invalida"));
        assertFalse(cuerpo.contains("detalle interno"));
    }
}

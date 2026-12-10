package com.curso.pv.api;

import com.curso.pv.common.ManejadorGlobalDeErrores;
import com.curso.pv.usuario.UsuarioControlador;
import com.curso.pv.usuario.UsuarioServicio;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Familia: API · Validacion de esquema. Los errores del CLIENTE que Spring detecta antes del controlador
 * (metodo HTTP equivocado, archivo enorme, ruta inexistente...) deben responderse con su 4xx y no con 500.
 * Sin los handlers nuevos de ManejadorGlobalDeErrores caian en el catch-all (Exception) y daban 500.
 */
class ManejadorErroresTest {

    private final ManejadorGlobalDeErrores manejador = new ManejadorGlobalDeErrores();

    @Test
    void metodoHttpNoPermitidoDa405ConLaCabeceraAllow() throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new UsuarioControlador(mock(UsuarioServicio.class)))
                .setControllerAdvice(manejador).build();
        // /api/usuarios solo acepta GET y POST
        mvc.perform(put("/api/usuarios"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().exists("Allow"))
                .andExpect(jsonPath("$.error").value("Metodo no permitido"));
    }

    @Test
    void archivoDemasiadoGrandeDa413() {
        ResponseEntity<Map<String, Object>> r = manejador.archivoDemasiadoGrande(new MaxUploadSizeExceededException(1L));
        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, r.getStatusCode());
    }

    @Test
    void rutaInexistenteDa404() {
        ResponseEntity<Map<String, Object>> r =
                manejador.rutaInexistente(new NoResourceFoundException(HttpMethod.GET, "/api/no-existe", "/api/no-existe"));
        assertEquals(HttpStatus.NOT_FOUND, r.getStatusCode());
        assertEquals("Recurso no encontrado", r.getBody().get("error"));
    }

    @Test
    void formatoNoAceptableDa406() {
        ResponseEntity<Map<String, Object>> r =
                manejador.formatoNoAceptable(new HttpMediaTypeNotAcceptableException("no hay conversor"));
        assertEquals(HttpStatus.NOT_ACCEPTABLE, r.getStatusCode());
    }

    @Test
    void restriccionIncumplidaDa400SinReflejarElMensajeOriginal() {
        ResponseEntity<Map<String, Object>> r = manejador.restriccionIncumplida(
                new ConstraintViolationException("valor secreto 4111111111111111", Set.of()));
        assertEquals(HttpStatus.BAD_REQUEST, r.getStatusCode());
        assertFalse(r.getBody().toString().contains("4111"));
    }
}

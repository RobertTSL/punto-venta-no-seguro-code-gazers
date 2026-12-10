package com.curso.pv.cifrado;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Familia: exposicion de datos sensibles (minimizacion en respuestas, logs y auditoria). */
class EnmascaradorTest {

    @Test
    void laTarjetaSoloMuestraLosUltimosCuatroDigitos() {
        assertEquals("1111", Enmascarador.ultimos4("4111-1111 1111 1111"));
        assertEquals("**** **** **** 1111", Enmascarador.tarjeta("1111"));
        assertNull(Enmascarador.tarjeta(null));
        assertNull(Enmascarador.ultimos4("12"));
    }

    @Test
    void unSecretoNuncaSeMuestraCompleto() {
        assertEquals("****5b4c", Enmascarador.parcial("sk_live_9f8a7b6c5d4e3f2a1b0c9d8e7f6a5b4c"));
        assertEquals(Enmascarador.OCULTO, Enmascarador.parcial("corta"));
        assertEquals(Enmascarador.OCULTO, Enmascarador.parcial(null));
    }

    @Test
    void detectaClavesSensiblesSinMarcarLasNormales() {
        assertTrue(Enmascarador.esClaveSensible("pasarela.api.key"));
        assertTrue(Enmascarador.esClaveSensible("jwt.secret"));
        assertTrue(Enmascarador.esClaveSensible("correo.password"));
        assertTrue(Enmascarador.esClaveSensible("numeroTarjeta"));
        assertFalse(Enmascarador.esClaveSensible("tienda.nombre"));
        assertFalse(Enmascarador.esClaveSensible("correo.admin"));
    }

    @Test
    void redactaMapasAnidadosSinTocarLoDemas() {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("username", "ana");
        datos.put("password", "admin123");
        datos.put("numeroTarjeta", "4111111111111111");
        datos.put("cvv", "987");
        datos.put("monto", 5);
        datos.put("pasarela", Map.of("apiKey", "sk_live_x"));

        String texto = String.valueOf(Enmascarador.redactar(datos));

        for (String secreto : new String[]{"admin123", "4111111111111111", "987", "sk_live_x"}) {
            assertFalse(texto.contains(secreto), "no debe aparecer " + secreto);
        }
        assertTrue(texto.contains("username=ana"));
        assertTrue(texto.contains("monto=5"));
    }

    @Test
    void redactaTextoJsonYMapToString() {
        String r = Enmascarador.redactarTexto(
                "{\"username\":\"admin\",\"password\":\"admin\"} {ventaId=1, numeroTarjeta=4111111111111111, cvv=123, titular=ANA}");
        assertTrue(r.contains("\"username\":\"admin\""));
        assertTrue(r.contains("\"password\":\"[REDACTADO]\""));
        assertFalse(r.contains("4111111111111111"));
        assertFalse(r.contains("cvv=123"));
        assertTrue(r.contains("titular=ANA"));
    }
}

package com.curso.pv.log;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Familia: exposicion de datos sensibles. La auditoria registra que paso, no los secretos. */
class ServicioAuditoriaRedactaTest {

    @Test
    void elPayloadSeRedactaAntesDeGuardarse() {
        AuditoriaRepositorio repositorio = mock(AuditoriaRepositorio.class);
        ServicioAuditoria servicio = new ServicioAuditoria(repositorio);

        Map<String, Object> payload = new HashMap<>();
        payload.put("username", "ana");
        payload.put("password", "Secreta-123");
        payload.put("numeroTarjeta", "4111111111111111");
        payload.put("cvv", "987");

        servicio.registrar(1L, "ana", "PAGO", "VENTA", 7L, payload, new MockHttpServletRequest());

        ArgumentCaptor<Auditoria> guardada = ArgumentCaptor.forClass(Auditoria.class);
        verify(repositorio).save(guardada.capture());
        String detalles = guardada.getValue().getDetalles();
        for (String secreto : new String[]{"Secreta-123", "4111111111111111", "987"}) {
            assertFalse(detalles.contains(secreto), "no debe guardarse: " + secreto);
        }
        assertTrue(detalles.contains("username=ana"));
    }
}

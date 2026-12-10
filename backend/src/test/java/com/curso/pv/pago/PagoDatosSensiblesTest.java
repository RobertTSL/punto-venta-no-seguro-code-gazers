package com.curso.pv.pago;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.curso.pv.cifrado.ServicioCifrado;
import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.security.UsuarioActual;
import com.curso.pv.venta.Venta;
import com.curso.pv.venta.VentaRepositorio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Familias: exposicion de datos sensibles y cifrado en reposo, sobre el flujo de pagos con tarjeta. */
class PagoDatosSensiblesTest {

    private static final String PAN = "4111111111111111";
    private static final String CVV = "987";

    private final ServicioCifrado cifrado = new ServicioCifrado(Base64.getEncoder().encodeToString(new byte[32]));
    private final PagoRepositorio pagos = mock(PagoRepositorio.class);
    private final ServicioAuditoria auditoria = mock(ServicioAuditoria.class);
    private final VentaRepositorio ventas = mock(VentaRepositorio.class);
    private final UsuarioActual usuarioActual = mock(UsuarioActual.class);
    private final PagoServicio servicio = new PagoServicio(pagos, ventas, auditoria,
            usuarioActual, cifrado, "sk_live_9f8a7b6c5d4e3f2a1b0c9d8e7f6a5b4c");

    /**
     * BOLA (ADR-007): procesar() solo cobra ventas propias. Estas pruebas hablan de datos sensibles,
     * no de autorizacion, asi que la venta 7 es del usuario de la sesion (la autorizacion se prueba
     * en PagoBolaTest).
     */
    @BeforeEach
    void ventaPropiaDeLaSesion() {
        Venta venta = new Venta();
        venta.setUsuarioId(3L);
        when(ventas.findById(7L)).thenReturn(Optional.of(venta));
        when(usuarioActual.puedeAccederA(3L)).thenReturn(true);
    }

    private Map<String, Object> datosDePago() {
        Map<String, Object> d = new HashMap<>();
        d.put("ventaId", 7);
        d.put("metodo", "TARJETA");
        d.put("titular", "ANA PEREZ");
        d.put("numeroTarjeta", "4111 1111 1111 1111");
        d.put("cvv", CVV);
        d.put("fechaVencimiento", "12/29");
        d.put("monto", "40.70");
        return d;
    }

    @Test
    void laRespuestaDelPagoNoDevuelvePanNiCvvNiLaClaveDeLaPasarela() {
        when(pagos.save(any(Pago.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> respuesta = servicio.procesar(datosDePago());

        assertEquals("**** **** **** 1111", respuesta.get("tarjeta"));
        assertFalse(respuesta.containsKey("numeroTarjeta"));
        assertFalse(respuesta.containsKey("cvv"));
        assertFalse(respuesta.containsKey("apiKeyUtilizada"));
        assertFalse(respuesta.toString().contains(PAN));
    }

    @Test
    void seGuardanLosUltimos4YElIndiceCiegoDelPanNormalizado() {
        when(pagos.save(any(Pago.class))).thenAnswer(inv -> inv.getArgument(0));
        servicio.procesar(datosDePago());

        org.mockito.ArgumentCaptor<Pago> guardado = org.mockito.ArgumentCaptor.forClass(Pago.class);
        verify(pagos).save(guardado.capture());
        assertEquals("1111", guardado.getValue().getUltimos4());
        assertEquals(cifrado.indiceCiego(PAN), guardado.getValue().getNumeroTarjetaHash());
        assertFalse(guardado.getValue().getNumeroTarjetaHash().contains("4111"));
    }

    @Test
    void ProcesarUnPagoNoEscribePanCvvNiTitularEnElLog() {
        when(pagos.save(any(Pago.class))).thenAnswer(inv -> inv.getArgument(0));
        Logger logger = (Logger) LoggerFactory.getLogger(PagoServicio.class);
        ListAppender<ILoggingEvent> capturador = new ListAppender<>();
        capturador.start();
        logger.addAppender(capturador);
        try {
            servicio.procesar(datosDePago());
        } finally {
            logger.detachAppender(capturador);
        }
        String log = capturador.list.stream().map(ILoggingEvent::getFormattedMessage).collect(Collectors.joining("\n"));
        assertFalse(log.isEmpty());
        for (String secreto : new String[]{PAN, "4111 1111", CVV, "ANA PEREZ", "sk_live", "9f8a7b6c"}) {
            assertFalse(log.contains(secreto), "el log no debe contener: " + secreto);
        }
    }

    @Test
    void laBusquedaPorTarjetaUsaElIndiceCiego() {
        Pago pago = new Pago();
        when(pagos.findByNumeroTarjetaHash(cifrado.indiceCiego(PAN))).thenReturn(List.of(pago));
        assertEquals(1, servicio.porTarjeta("4111-1111-1111-1111").size());
        assertTrue(servicio.porTarjeta("").isEmpty());
    }

    @Test
    void laConfiguracionDeLaPasarelaSoloMuestraLaClaveEnmascarada() {
        Map<String, Object> cfg = servicio.configuracionPasarela();
        assertEquals("****5b4c", cfg.get("apiKey"));
        assertFalse(cfg.containsKey("apiSecret"));
        assertFalse(cfg.toString().contains("sk_live"));
    }

    @Test
    void elJsonDeUnPagoNoIncluyePanCvvVencimientoNiIndice() throws Exception {
        Pago p = new Pago();
        p.setId(1L);
        p.setVentaId(7L);
        p.setTitular("ANA PEREZ");
        p.setNumeroTarjeta(PAN);
        p.setUltimos4("1111");
        p.setNumeroTarjetaHash("abc123hash");
        p.setFechaVencimiento("12/29");
        p.setMonto(new BigDecimal("40.70"));

        PagoServicio simulado = mock(PagoServicio.class);
        when(simulado.listar()).thenReturn(List.of(p));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new PagoControlador(simulado)).build();

        String cuerpo = mvc.perform(get("/api/pagos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tarjeta").value("**** **** **** 1111"))
                .andExpect(jsonPath("$[0].numeroTarjeta").doesNotExist())
                .andExpect(jsonPath("$[0].numeroTarjetaHash").doesNotExist())
                .andExpect(jsonPath("$[0].fechaVencimiento").doesNotExist())
                .andExpect(jsonPath("$[0].cvv").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertFalse(cuerpo.contains(PAN));
        assertFalse(cuerpo.contains("abc123hash"));
    }
}

package com.curso.pv.pago;

import com.curso.pv.cifrado.Enmascarador;
import com.curso.pv.common.RecursoNoEncontradoException;
import com.curso.pv.cifrado.ServicioCifrado;
import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.security.UsuarioActual;
import com.curso.pv.venta.Venta;
import com.curso.pv.venta.VentaRepositorio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PagoServicio {

    private static final Logger log = LoggerFactory.getLogger(PagoServicio.class);

    // Las credenciales de la pasarela llegan por variables de entorno (ver application.yml y .env),
    // nunca escritas en el codigo ni en el repositorio.
    private final String apiKey;

    private final PagoRepositorio pagos;
    private final VentaRepositorio ventas;
    private final ServicioAuditoria auditoria;
    private final UsuarioActual usuarioActual;
    private final ServicioCifrado cifrado;

    public PagoServicio(PagoRepositorio pagos,
                        VentaRepositorio ventas,
                        ServicioAuditoria auditoria,
                        UsuarioActual usuarioActual,
                        ServicioCifrado cifrado,
                        @Value("${app.pasarela-api-key:}") String apiKey) {
        this.pagos = pagos;
        this.ventas = ventas;
        this.auditoria = auditoria;
        this.usuarioActual = usuarioActual;
        this.cifrado = cifrado;
        this.apiKey = apiKey;
    }

    /**
     * La pasarela es simulada. Minimizacion de datos: el PAN se guarda CIFRADO (con sus ultimos 4
     * y un indice ciego para buscar), el CVV se usa solo durante la autorizacion y se descarta
     * (no se guarda, no se registra, no se devuelve) y la respuesta solo muestra la tarjeta enmascarada.
     */
    @Transactional
    public Map<String, Object> procesar(Map<String, Object> datos) {
        Map<String, Object> respuesta = new HashMap<>();

        Long ventaId = Long.valueOf(String.valueOf(datos.get("ventaId")));
        // BOLA: solo se puede cobrar una venta propia (o cualquiera si eres ADMIN)
        ventaPropia(ventaId);
        String metodo = (String) datos.getOrDefault("metodo", "TARJETA");
        String titular = (String) datos.get("titular");
        String numeroTarjeta = (String) datos.get("numeroTarjeta");
        String vencimiento = (String) datos.get("fechaVencimiento");
        // datos.get("cvv") se ignora a proposito: nunca se persiste

        String digitos = Enmascarador.soloDigitos(numeroTarjeta);
        String ultimos4 = Enmascarador.ultimos4(digitos);

        // Solo metadatos: nada de PAN, CVV, titular ni credenciales en los logs
        log.info("Procesando pago ventaId={} metodo={} tarjeta=****{}", ventaId, metodo, ultimos4);

        BigDecimal monto = datos.get("monto") != null
                ? new BigDecimal(String.valueOf(datos.get("monto")))
                : BigDecimal.ZERO;

        Pago pago = new Pago();
        pago.setVentaId(ventaId);
        pago.setMetodo(metodo);
        pago.setTitular(titular);
        pago.setFechaVencimiento(vencimiento);
        if (digitos != null && !digitos.isEmpty()) {
            pago.setNumeroTarjeta(digitos);
            pago.setUltimos4(ultimos4);
            pago.setNumeroTarjetaHash(cifrado.indiceCiego(digitos));
        }
        pago.setMonto(monto);
        pago.setEstado("APROBADO");
        pago.setReferencia("TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());

        Pago guardado = pagos.save(pago);

        // ServicioAuditoria redacta numeroTarjeta, cvv y demas campos sensibles del payload
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "PAGO", "VENTA",
                ventaId, datos);

        respuesta.put("estado", guardado.getEstado());
        respuesta.put("referencia", guardado.getReferencia());
        respuesta.put("monto", guardado.getMonto());
        respuesta.put("tarjeta", guardado.getTarjetaEnmascarada());
        return respuesta;
    }

    // BOLA: la venta debe existir y ser del usuario de la sesion; si no, 404 (igual que si no existiera)
    private Venta ventaPropia(Long ventaId) {
        Venta venta = ventaId == null ? null : ventas.findById(ventaId).orElse(null);
        if (venta == null || !usuarioActual.puedeAccederA(venta.getUsuarioId())) {
            throw new RecursoNoEncontradoException();
        }
        return venta;
    }

    // Pago ya no expone PAN, CVV ni vencimiento: solo la tarjeta enmascarada (ver Pago.getTarjetaEnmascarada)
    // BOLA: ADMIN ve todos; los demas solo los pagos de sus propias ventas
    @Transactional(readOnly = true)
    public List<Pago> listar() {
        if (usuarioActual.esAdmin()) {
            return pagos.findAll();
        }
        Long miId = usuarioActual.id();
        if (miId == null) {
            return List.of();
        }
        List<Long> misVentas = ventas.findByUsuarioId(miId).stream().map(Venta::getId).toList();
        return misVentas.isEmpty() ? List.of() : pagos.findByVentaIdIn(misVentas);
    }

    @Transactional(readOnly = true)
    public List<Pago> porVenta(Long ventaId) {
        ventaPropia(ventaId);
        return pagos.findByVentaId(ventaId);
    }

    // Busqueda por numero completo usando el indice ciego: sin SQL concatenado y sin PAN en claro en la BD
    @Transactional(readOnly = true)
    public List<Pago> porTarjeta(String numero) {
        String digitos = Enmascarador.soloDigitos(numero);
        if (digitos == null || digitos.isEmpty()) {
            return List.of();
        }
        return pagos.findByNumeroTarjetaHash(cifrado.indiceCiego(digitos));
    }

    // La clave de la pasarela solo se muestra enmascarada y el secreto no se expone
    public Map<String, Object> configuracionPasarela() {
        Map<String, Object> configuracion = new HashMap<>();
        configuracion.put("apiKey", Enmascarador.parcial(apiKey));
        configuracion.put("endpoint", "https://api.pasarela-simulada.local/v1/cobros");
        configuracion.put("modo", "produccion");
        return configuracion;
    }
}

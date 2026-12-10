package com.curso.pv.venta;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cuerpo de POST /api/ventas/checkout. Solo lo que decide el cajero (ADR-008: sin usuarioId ni estado).
 * Validacion de esquema (ADR-009): descuento no negativo; que no pase del subtotal lo comprueba
 * VentaServicio porque depende del carrito.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CheckoutDto(
        @Positive(message = "debe ser un id valido")
        Long clienteId,

        @DecimalMin(value = "0.00", message = "no puede ser negativo")
        @Digits(integer = 10, fraction = 2, message = "maximo 10 enteros y 2 decimales")
        BigDecimal descuento,

        @Size(max = 500, message = "maximo 500 caracteres")
        String observaciones) {

    /** VentaServicio.checkout sigue recibiendo un Map; aqui ya llega validado y sin campos extra. */
    public Map<String, Object> aMapa() {
        Map<String, Object> datos = new LinkedHashMap<>();
        if (clienteId != null) {
            datos.put("clienteId", clienteId);
        }
        if (descuento != null) {
            datos.put("descuento", descuento);
        }
        if (observaciones != null) {
            datos.put("observaciones", observaciones);
        }
        return datos;
    }
}

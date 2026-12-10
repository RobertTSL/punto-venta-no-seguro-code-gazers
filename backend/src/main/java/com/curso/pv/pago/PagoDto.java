package com.curso.pv.pago;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Cuerpo de POST /api/pagos/procesar (ADR-009). Lista cerrada de metodos, formato de tarjeta, CVV y
 * vencimiento, y monto positivo. El mensaje de error nunca repite el valor rechazado (un PAN mal
 * escrito no debe volver en la respuesta ni quedar en el log).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PagoDto(
        @NotNull(message = "es obligatorio")
        @Positive(message = "debe ser un id valido")
        Long ventaId,

        @Pattern(regexp = "^(TARJETA|EFECTIVO|TRANSFERENCIA)$", message = "debe ser TARJETA, EFECTIVO o TRANSFERENCIA")
        String metodo,

        @Size(max = 100, message = "maximo 100 caracteres")
        String titular,

        @Pattern(regexp = "^([0-9 -]{12,23})?$", message = "formato de tarjeta invalido")
        String numeroTarjeta,

        @Pattern(regexp = "^([0-9]{3,4})?$", message = "debe tener 3 o 4 digitos")
        String cvv,

        @Pattern(regexp = "^((0[1-9]|1[0-2])/([0-9]{2}|[0-9]{4}))?$", message = "usa el formato MM/AA")
        String fechaVencimiento,

        @NotNull(message = "es obligatorio")
        @DecimalMin(value = "0.01", message = "debe ser mayor que cero")
        @Digits(integer = 10, fraction = 2, message = "maximo 10 enteros y 2 decimales")
        BigDecimal monto) {

    /** Sin metodo se asume TARJETA (como hace PagoServicio): entonces el numero es obligatorio. */
    @JsonIgnore
    @AssertTrue(message = "con metodo TARJETA el numero de tarjeta es obligatorio")
    public boolean isTarjetaCompleta() {
        boolean esTarjeta = metodo == null || "TARJETA".equals(metodo);
        return !esTarjeta || (numeroTarjeta != null && !numeroTarjeta.isBlank());
    }

    /** PagoServicio.procesar sigue recibiendo un Map; aqui ya llega validado y sin campos extra. */
    public Map<String, Object> aMapa() {
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("ventaId", ventaId);
        if (metodo != null) {
            datos.put("metodo", metodo);
        }
        if (titular != null) {
            datos.put("titular", titular);
        }
        if (numeroTarjeta != null) {
            datos.put("numeroTarjeta", numeroTarjeta);
        }
        if (cvv != null) {
            datos.put("cvv", cvv);
        }
        if (fechaVencimiento != null) {
            datos.put("fechaVencimiento", fechaVencimiento);
        }
        datos.put("monto", monto);
        return datos;
    }

    // PAN y CVV nunca deben terminar en un log por un toString()
    @Override
    public String toString() {
        return "PagoDto[ventaId=" + ventaId + ", metodo=" + metodo + ", monto=" + monto + "]";
    }
}

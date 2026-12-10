package com.curso.pv.pago;

import com.curso.pv.common.SoloAdmin;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/pagos")
public class PagoControlador {

    private final PagoServicio servicio;

    public PagoControlador(PagoServicio servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/procesar")
    public Map<String, Object> procesar(@Valid @RequestBody PagoDto datos) {
        // El esquema ya esta validado; el servicio recibe solo los campos conocidos
        return servicio.procesar(datos.aMapa());
    }

    // Devuelve pagos con la tarjeta ENMASCARADA: sin PAN, CVV ni vencimiento
    @GetMapping
    public List<Pago> listar() {
        return servicio.listar();
    }

    @GetMapping("/venta/{ventaId}")
    public List<Pago> porVenta(@PathVariable @Positive Long ventaId) {
        return servicio.porVenta(ventaId);
    }

    // Solo ADMIN (SecurityConfig y @SoloAdmin). Busca por indice ciego del PAN.
    @SoloAdmin
    @GetMapping("/tarjeta")
    public List<Pago> porTarjeta(@RequestParam @Pattern(regexp = "^[0-9 -]{12,23}$", message = "formato de tarjeta invalido") String numero) {
        return servicio.porTarjeta(numero);
    }

    // Solo ADMIN (SecurityConfig y @SoloAdmin). Ya no se "cachea" la credencial en una cookie.
    @SoloAdmin
    @GetMapping("/configuracion")
    public Map<String, Object> configuracion() {
        return servicio.configuracionPasarela();
    }
}

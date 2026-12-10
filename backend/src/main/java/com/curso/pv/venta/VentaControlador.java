package com.curso.pv.venta;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ventas")
public class VentaControlador {

    // Filtros de fecha: AAAA-MM-DD o AAAA-MM-DD HH:MM[:SS] (solo digitos y separadores; vacio = sin filtro)
    private static final String FECHA_FILTRO = "^(\\d{4}-\\d{2}-\\d{2}([ T]\\d{2}:\\d{2}(:\\d{2})?)?)?$";
    private static final String CODIGO_FILTRO = "^[A-Z_]{0,20}$";

    private final VentaServicio servicio;

    public VentaControlador(VentaServicio servicio) {
        this.servicio = servicio;
    }

    // ---------------- Carrito ----------------

    @GetMapping("/carrito")
    public List<Map<String, Object>> verCarrito(HttpServletRequest request) {
        return servicio.verCarrito(request);
    }

    // VULNERABILIDAD: el precio unitario lo envia el cliente
    @PostMapping("/carrito")
    public List<Map<String, Object>> agregar(@RequestParam @Positive Long productoId,
                                             @RequestParam @Min(1) @Max(10000) Integer cantidad,
                                             @RequestParam @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal precio,
                                             HttpServletRequest request) {
        return servicio.agregarAlCarrito(productoId, cantidad, precio, request);
    }

    @DeleteMapping("/carrito/{indice}")
    public List<Map<String, Object>> quitar(@PathVariable @Min(0) int indice, HttpServletRequest request) {
        servicio.quitarDelCarrito(indice, request);
        return servicio.verCarrito(request);
    }

    @DeleteMapping("/carrito")
    public void vaciar(HttpServletRequest request) {
        servicio.vaciarCarrito(request);
    }

    @PutMapping("/carrito/{indice}")
    public ResponseEntity<List<Map<String, Object>>> actualizarCantidad(
            @PathVariable @Min(0) int indice,
            @RequestParam @Min(0) @Max(10000) Integer cantidad,
            HttpServletRequest request) {
        List<Map<String, Object>> carrito = servicio.actualizarCantidad(indice, cantidad, request);
        return ResponseEntity.ok(carrito);
    }

    // ---------------- Checkout ----------------

    @PostMapping("/checkout")
    public Map<String, Object> checkout(@Valid @RequestBody CheckoutDto datos, HttpServletRequest request) {
        return servicio.checkout(datos.aMapa(), request);
    }

    // ---------------- Consulta ----------------

    @GetMapping
    public List<Venta> listar() {
        return servicio.listar();
    }

    // VULNERABILIDAD (SQLi): estado y fecha se interpolan en la consulta
    @GetMapping("/buscar")
    public List<?> buscar(@RequestParam(required = false) @Pattern(regexp = CODIGO_FILTRO, message = "estado invalido") String estado,
                          @RequestParam(required = false) @Pattern(regexp = FECHA_FILTRO, message = "fecha invalida") String desde) {
        return servicio.buscar(estado, desde);
    }

    @GetMapping("/cliente/{clienteId}")
    public List<Venta> porCliente(@PathVariable @Positive Long clienteId) {
        return servicio.porCliente(clienteId);
    }

    // BOLA: VentaServicio comprueba que la venta sea del usuario (404 si no)
    @GetMapping("/{id}")
    public Venta obtener(@PathVariable @Positive Long id) {
        return servicio.obtener(id);
    }

    @GetMapping("/{id}/items")
    public List<VentaItem> items(@PathVariable @Positive Long id) {
        return servicio.itemsDe(id);
    }

    // BOLA: solo el dueno de la venta (o ADMIN) puede anularla
    @PostMapping("/{id}/anular")
    public Venta anular(@PathVariable @Positive Long id, @RequestParam(required = false) @Size(max = 500, message = "maximo 500 caracteres") String motivo) {
        return servicio.anular(id, motivo);
    }

    // ---------------- Inventario ----------------

    @GetMapping("/inventario/producto/{productoId}")
    public List<MovimientoInventario> movimientos(@PathVariable @Positive Long productoId) {
        return servicio.movimientosDe(productoId);
    }

    @GetMapping("/inventario/movimientos")
    public List<?> buscarMovimientos(@RequestParam(required = false) @Pattern(regexp = CODIGO_FILTRO, message = "tipo invalido") String tipo,
                                     @RequestParam(required = false) @Pattern(regexp = FECHA_FILTRO, message = "fecha invalida") String desde) {
        return servicio.buscarMovimientos(tipo, desde);
    }
}
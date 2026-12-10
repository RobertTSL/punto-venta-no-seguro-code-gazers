package com.curso.pv.venta;

import com.curso.pv.common.RecursoNoEncontradoException;
import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.producto.Producto;
import com.curso.pv.producto.ProductoRepositorio;
import com.curso.pv.security.UsuarioActual;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class VentaServicio {

    private static final BigDecimal IMPUESTO = new BigDecimal("0.19");

private final VentaRepositorio ventas;
    private final VentaConsultasInseguras consultasVenta;
    private final VentaItemRepositorio items;
    private final ProductoRepositorio productos;
    private final MovimientoInventarioRepositorio movimientos;
    private final MovimientoConsultasInseguras consultasMovimiento;
    private final ServicioAuditoria auditoria;
    private final UsuarioActual usuarioActual;

    public VentaServicio(VentaRepositorio ventas,
                         VentaConsultasInseguras consultasVenta,
                         VentaItemRepositorio items,
                         ProductoRepositorio productos,
                         MovimientoInventarioRepositorio movimientos,
                         MovimientoConsultasInseguras consultasMovimiento,
                         ServicioAuditoria auditoria,
                         UsuarioActual usuarioActual) {
        this.ventas = ventas;
        this.consultasVenta = consultasVenta;
        this.items = items;
        this.productos = productos;
        this.movimientos = movimientos;
        this.consultasMovimiento = consultasMovimiento;
        this.auditoria = auditoria;
        this.usuarioActual = usuarioActual;
    }

    // ------------------------------------------------------------------
    // Carrito almacenado en la sesion HTTP
    // ------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> carritoDe(HttpServletRequest request) {
        HttpSession sesion = request.getSession(true);
        Object existente = sesion.getAttribute("carrito");
        if (existente instanceof List<?> lista && !lista.isEmpty()) {
            return (List<Map<String, Object>>) lista;
        }
        List<Map<String, Object>> carrito = new ArrayList<>();
        sesion.setAttribute("carrito", carrito);
        return carrito;
    }

    public List<Map<String, Object>> verCarrito(HttpServletRequest request) {
        return carritoDe(request);
    }

    public void vaciarCarrito(HttpServletRequest request) {
        request.getSession(true).setAttribute("carrito", new ArrayList<>());
    }

    public List<Map<String, Object>> agregarAlCarrito(Long productoId, Integer cantidad,
                                  BigDecimal precioCliente, HttpServletRequest request) {
        Producto producto = productos.findById(productoId)
                .orElseThrow(com.curso.pv.common.RecursoNoEncontradoException::new);
        if (!Boolean.TRUE.equals(producto.getActivo())) {
            throw new IllegalArgumentException("Producto no disponible");
        }
        if (producto.getStock() < cantidad) {
            throw new IllegalArgumentException("Stock insuficiente");
        }

        // Usar siempre el precio oficial registrado en la BD, ignorando precioCliente
        BigDecimal precioOficial = producto.getPrecio();
        List<Map<String, Object>> carrito = carritoDe(request);

        Map<String, Object> linea = new HashMap<>();
        linea.put("productoId", productoId);
        linea.put("cantidad", cantidad);
        linea.put("precioUnit", precioOficial);
        linea.put("subtotal", precioOficial.multiply(BigDecimal.valueOf(cantidad)));
        carrito.add(linea);

        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "AGREGAR_CARRITO", "PRODUCTO",
                productoId, linea, peticionActual());
        return carrito;
    }

    public void quitarDelCarrito(int indice, HttpServletRequest request) {
        List<Map<String, Object>> carrito = carritoDe(request);
        if (indice >= 0 && indice < carrito.size()) {
            carrito.remove(indice);
        }
    }

    public List<Map<String, Object>> actualizarCantidad(int indice, Integer cantidad, HttpServletRequest request) {
        List<Map<String, Object>> carrito = carritoDe(request);
        if (indice < 0 || indice >= carrito.size()) {
            return carrito;
        }
        if (cantidad == null || cantidad <= 0) {
            carrito.remove(indice);
            return carrito;
        }
        Map<String, Object> linea = carrito.get(indice);
        linea.put("cantidad", cantidad);
        Object precioObj = linea.get("precioUnit");
        BigDecimal precioUnit = BigDecimal.ZERO;
        if (precioObj instanceof BigDecimal) {
            precioUnit = (BigDecimal) precioObj;
        } else if (precioObj != null) {
            try {
                precioUnit = new BigDecimal(String.valueOf(precioObj));
            } catch (Exception ignored) {
                precioUnit = BigDecimal.ZERO;
            }
        }
        linea.put("subtotal", precioUnit.multiply(BigDecimal.valueOf(cantidad.longValue())));
        return carrito;
    }

    // ------------------------------------------------------------------
    // Checkout
    // ------------------------------------------------------------------

    /**
     * VULNERABILIDAD (manipulacion de precios): el total se recalcula usando el
     * precio y el descuento que llegan en el cuerpo de la peticion, por lo que
     * un cliente puede comprar productos a cualquier precio o con total 0.
     * Tampoco se valida el stock disponible.
     */
    @Transactional
    public Map<String, Object> checkout(Map<String, Object> datos, HttpServletRequest request) {
        List<Map<String, Object>> carrito = carritoDe(request);
        Map<String, Object> resultado = new HashMap<>();

        if (carrito.isEmpty()) {
            resultado.put("error", "El carrito esta vacio");
            return resultado;
        }

        Venta venta = new Venta();
        venta.setFolio(generarFolio());

        // Mass Assignment: solo se leen del cuerpo los campos que el cliente puede decidir
        // (clienteId, descuento, observaciones). El vendedor es SIEMPRE el de la sesion.
        Object clienteId = datos.get("clienteId");
        if (clienteId != null) {
            try {
                venta.setClienteId(Long.valueOf(clienteId.toString()));
            } catch (NumberFormatException ignored) {
            }
        }
        venta.setUsuarioId(usuarioActual.id());
        venta.setObservaciones((String) datos.get("observaciones"));

        BigDecimal subtotal = BigDecimal.ZERO;
        List<VentaItem> detalles = new ArrayList<>();

        for (Map<String, Object> linea : carrito) {
            Object cantidad = linea.get("cantidad");
            int cant = cantidad instanceof Integer i ? i : Integer.parseInt(String.valueOf(cantidad));
            Long productoId = Long.valueOf(String.valueOf(linea.get("productoId")));

            Producto producto = productos.findById(productoId)
                    .orElseThrow(com.curso.pv.common.RecursoNoEncontradoException::new);
            if (!Boolean.TRUE.equals(producto.getActivo())) {
                throw new IllegalArgumentException("Producto no disponible: " + producto.getSku());
            }
            if (producto.getStock() < cant) {
                throw new IllegalArgumentException("Stock insuficiente para el producto " + producto.getSku());
            }

            // Precio oficial desde la base de datos al momento del checkout
            BigDecimal precioUnit = producto.getPrecio();

            VentaItem item = new VentaItem();
            item.setProductoId(productoId);
            item.setCantidad(cant);
            item.setPrecioUnit(precioUnit);
            item.setSubtotal(precioUnit.multiply(BigDecimal.valueOf(cant)));
            item.setDescripcion(producto.getNombre());

            subtotal = subtotal.add(item.getSubtotal());
            detalles.add(item);

        }

        // VULNERABILIDAD: el descuento lo aplica el cliente sin limite
        Object descuentoEnviado = datos.get("descuento");
        BigDecimal descuento = descuentoEnviado != null
                ? new BigDecimal(String.valueOf(descuentoEnviado))
                : BigDecimal.ZERO;

        // Validacion (ADR-009): el descuento no puede ser negativo ni superar el subtotal del carrito
        if (descuento.signum() < 0 || descuento.compareTo(subtotal) > 0) {
            throw new IllegalArgumentException("Descuento invalido");
        }

        BigDecimal impuesto = subtotal.subtract(descuento).multiply(IMPUESTO);
        BigDecimal total = subtotal.subtract(descuento).add(impuesto);

        venta.setSubtotal(subtotal);
        venta.setDescuento(descuento);
        venta.setImpuesto(impuesto);
        venta.setTotal(total);
        // Mass Assignment: el estado lo fija el servidor; el cliente no puede crear ventas "ANULADA", etc.
        venta.setEstado("COMPLETADA");
        venta.setCreadaEn(LocalDateTime.now());

        Venta guardada = ventas.save(venta);

        for (VentaItem item : detalles) {
            item.setVentaId(guardada.getId());
            items.save(item);
            descontarStock(item, guardada.getId());
        }

        vaciarCarrito(request);

        resultado.put("venta", guardada);
        resultado.put("items", detalles);
        // VULNERABILIDAD: se registra el payload completo del checkout en la auditoria
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "CHECKOUT", "VENTA",
                guardada.getId(), datos, peticionActual());
        return resultado;
    }

    private void descontarStock(VentaItem item, Long ventaId) {
        Producto producto = productos.findById(item.getProductoId())
                .orElseThrow(com.curso.pv.common.RecursoNoEncontradoException::new);
        int anterior = producto.getStock();
        int nuevo = anterior - item.getCantidad();
        if (nuevo < 0) {
            throw new IllegalArgumentException("Stock insuficiente para el producto " + producto.getSku());
        }
        producto.setStock(nuevo);
        productos.save(producto);

        MovimientoInventario movimiento = new MovimientoInventario();
        movimiento.setProductoId(item.getProductoId());
        movimiento.setTipo("SALIDA");
        movimiento.setCantidad(item.getCantidad());
        movimiento.setStockAnterior(anterior);
        movimiento.setStockNuevo(nuevo);
        movimiento.setUsuarioId(usuarioActual.id());
        movimiento.setVentaId(ventaId);
        movimiento.setMotivo("Venta automatica");
        movimientos.save(movimiento);
    }

    /**
     * BOLA: toda lectura o cambio de una venta por id pasa por aqui. Si la venta no existe o no es
     * del usuario de la sesion (y este no es ADMIN) se responde igual: 404.
     */
    private Venta ventaPropia(Long id) {
        Venta venta = id == null ? null : ventas.findById(id).orElse(null);
        if (venta == null || !usuarioActual.puedeAccederA(venta.getUsuarioId())) {
            throw new RecursoNoEncontradoException();
        }
        return venta;
    }

    // BOLA: ADMIN ve todas; los demas solo las ventas que ellos hicieron
    @Transactional(readOnly = true)
    public List<Venta> listar() {
        if (usuarioActual.esAdmin()) {
            return ventas.findAll();
        }
        Long miId = usuarioActual.id();
        return miId == null ? List.of() : ventas.findByUsuarioId(miId);
    }

    @Transactional(readOnly = true)
    public Venta obtener(Long id) {
        return ventaPropia(id);
    }

    @Transactional(readOnly = true)
    public List<VentaItem> itemsDe(Long ventaId) {
        ventaPropia(ventaId);
        return items.porVenta(ventaId);
    }

    @Transactional(readOnly = true)
    public List<?> buscar(String estado, String desde) {
        // VULNERABILIDAD (SQLi, pendiente): los filtros se concatenan en la consulta nativa
        List<?> encontradas = consultasVenta.buscar(estado,
                desde != null && !desde.isBlank() ? desde : "2000-01-01 00:00:00");
        // BOLA: el resultado se acota al propietario aunque la consulta traiga ventas ajenas
        var puedeVer = usuarioActual.filtroDePropietario();
        return encontradas.stream()
                .filter(v -> v instanceof Venta venta && puedeVer.test(venta.getUsuarioId()))
                .toList();
    }

    // BOLA: ADMIN ve las ventas del cliente; los demas solo las propias de ese cliente
    @Transactional(readOnly = true)
    public List<Venta> porCliente(Long clienteId) {
        if (usuarioActual.esAdmin()) {
            return ventas.findByClienteId(clienteId);
        }
        Long miId = usuarioActual.id();
        return miId == null ? List.of() : ventas.findByClienteIdAndUsuarioId(clienteId, miId);
    }

    // BOLA: solo el dueno de la venta (o un ADMIN) puede anularla
    @Transactional
    public Venta anular(Long id, String motivo) {
        Venta venta = ventaPropia(id);
        venta.setEstado("ANULADA");
        venta.setObservaciones(motivo);
        Venta guardada = ventas.save(venta);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "ANULAR", "VENTA", id, motivo);
        return guardada;
    }

    @Transactional(readOnly = true)
    public List<MovimientoInventario> movimientosDe(Long productoId) {
        var puedeVer = usuarioActual.filtroDePropietario();
        return movimientos.findByProductoId(productoId).stream()
                .filter(m -> puedeVer.test(m.getUsuarioId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<?> buscarMovimientos(String tipo, String desde) {
        var puedeVer = usuarioActual.filtroDePropietario();
        return consultasMovimiento.buscar(tipo,
                        desde != null && !desde.isBlank() ? desde : "2000-01-01 00:00:00")
                .stream()
                .filter(m -> m instanceof MovimientoInventario mov && puedeVer.test(mov.getUsuarioId()))
                .toList();
    }

    private String generarFolio() {
        return "V-" + LocalDateTime.now().getYear() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private HttpServletRequest peticionActual() {
        var atributos = RequestContextHolder.getRequestAttributes();
        if (atributos instanceof ServletRequestAttributes servlet) {
            return servlet.getRequest();
        }
        return null;
    }
}

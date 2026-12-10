package com.curso.pv.api;

import com.curso.pv.auth.RegistroDto;
import com.curso.pv.cliente.ClienteControlador;
import com.curso.pv.cliente.ClienteServicio;
import com.curso.pv.pago.PagoControlador;
import com.curso.pv.pago.PagoServicio;
import com.curso.pv.producto.ProductoControlador;
import com.curso.pv.producto.ProductoServicio;
import com.curso.pv.usuario.PasswordDto;
import com.curso.pv.usuario.UsuarioDto;
import com.curso.pv.venta.VentaControlador;
import com.curso.pv.venta.VentaServicio;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Familia: API · Validacion de esquema de PARAMETROS (query y path) y de contrasenas largas en bytes.
 * Se prueba con el validador de Jakarta directamente (validateParameters), porque el arnes standaloneSetup
 * de MockMvc no ejecuta de forma fiable las restricciones de @RequestParam/@PathVariable. Sin las
 * anotaciones de los controladores estas pruebas FALLAN: el valor invalido pasaria sin violaciones.
 */
class ValidacionParametrosTest {

    private static final Validator VALIDADOR = Validation.buildDefaultValidatorFactory().getValidator();

    private final VentaControlador ventas = new VentaControlador(mock(VentaServicio.class));
    private final ProductoControlador productos = new ProductoControlador(mock(ProductoServicio.class));
    private final ClienteControlador clientes = new ClienteControlador(mock(ClienteServicio.class));
    private final PagoControlador pagos = new PagoControlador(mock(PagoServicio.class));

    /** Violaciones de los parametros de un metodo del controlador (busca el metodo por nombre). */
    private static Set<ConstraintViolation<Object>> validar(Object controlador, String metodo, Object... args)
            throws Exception {
        Method m = null;
        for (Method candidato : controlador.getClass().getMethods()) {
            if (candidato.getName().equals(metodo)) {
                m = candidato;
            }
        }
        if (m == null) {
            throw new IllegalStateException("No existe el metodo " + metodo);
        }
        return VALIDADOR.forExecutables().validateParameters(controlador, m, args);
    }

    // ---------- texto de busqueda ----------

    @Test
    void textoDeBusquedaMuyLargoSeRechaza() throws Exception {
        String largo = "a".repeat(101);
        assertFalse(validar(productos, "buscar", largo).isEmpty());
        assertFalse(validar(clientes, "buscar", largo).isEmpty());
        assertTrue(validar(productos, "buscar", "cafe").isEmpty());
        assertTrue(validar(productos, "buscar", "").isEmpty());   // buscar vacio sigue funcionando
    }

    // ---------- rango de precios ----------

    @Test
    void rangoDePreciosSoloAceptaNumerosNoNegativosConDosDecimales() throws Exception {
        assertTrue(validar(productos, "porRango", new BigDecimal("0"), new BigDecimal("100.50")).isEmpty());
        assertFalse(validar(productos, "porRango", new BigDecimal("-1"), new BigDecimal("10")).isEmpty());
        assertFalse(validar(productos, "porRango", new BigDecimal("1"), new BigDecimal("10.123")).isEmpty());
        assertFalse(validar(productos, "porRango", new BigDecimal("1"), new BigDecimal("123456789")).isEmpty());
    }

    @Test
    void rangoConMinimoMayorQueMaximoSeRechaza() {
        assertThrows(IllegalArgumentException.class,
                () -> productos.porRango(new BigDecimal("50"), new BigDecimal("10")));
    }

    // ---------- filtros de ventas e inventario ----------

    @Test
    void filtroDeEstadoSoloAceptaUnCodigo() throws Exception {
        assertTrue(validar(ventas, "buscar", "COMPLETADA", "2024-01-31").isEmpty());
        assertTrue(validar(ventas, "buscar", null, null).isEmpty());
        assertFalse(validar(ventas, "buscar", "COMPLETADA' OR '1'='1", null).isEmpty());
        assertFalse(validar(ventas, "buscar", "completada", null).isEmpty());
    }

    @Test
    void filtroDeFechaSoloAceptaFechaOFechaYHora() throws Exception {
        assertTrue(validar(ventas, "buscar", null, "2024-01-31 10:30:00").isEmpty());
        assertTrue(validar(ventas, "buscar", null, "2024-01-31T10:30").isEmpty());
        assertFalse(validar(ventas, "buscar", null, "2024-01-31'; DROP TABLE ventas;--").isEmpty());
        assertFalse(validar(ventas, "buscar", null, "ayer").isEmpty());
        assertFalse(validar(ventas, "buscarMovimientos", "SALIDA", "1 OR 1=1").isEmpty());
        assertFalse(validar(ventas, "buscarMovimientos", "SALIDA' --", "2024-01-01").isEmpty());
        assertTrue(validar(ventas, "buscarMovimientos", "SALIDA", "2024-01-01").isEmpty());
    }

    @Test
    void motivoDeAnulacionTieneLimiteDeLaColumna() throws Exception {
        assertTrue(validar(ventas, "anular", 3L, "devolucion").isEmpty());
        assertTrue(validar(ventas, "anular", 3L, null).isEmpty());
        assertFalse(validar(ventas, "anular", 3L, "x".repeat(501)).isEmpty());
    }

    // ---------- ids e indices ----------

    @Test
    void idsEnLaRutaDebenSerPositivos() throws Exception {
        assertFalse(validar(ventas, "obtener", 0L).isEmpty());
        assertFalse(validar(ventas, "obtener", -5L).isEmpty());
        assertTrue(validar(ventas, "obtener", 7L).isEmpty());
        assertFalse(validar(clientes, "obtener", 0L).isEmpty());
        assertFalse(validar(pagos, "porVenta", -1L).isEmpty());
    }

    @Test
    void carritoNoAceptaIndiceNiCantidadNegativos() throws Exception {
        assertFalse(validar(ventas, "quitar", -1, null).isEmpty());
        assertFalse(validar(ventas, "actualizarCantidad", 0, -3, null).isEmpty());
        assertFalse(validar(ventas, "actualizarCantidad", 0, 10001, null).isEmpty());
        assertTrue(validar(ventas, "actualizarCantidad", 0, 0, null).isEmpty());   // 0 = quitar la linea
        assertTrue(validar(ventas, "actualizarCantidad", 0, 5, null).isEmpty());
    }

    // ---------- busqueda por tarjeta ----------

    @Test
    void busquedaPorTarjetaExigeFormatoDeNumero() throws Exception {
        assertTrue(validar(pagos, "porTarjeta", "4111 1111 1111 1111").isEmpty());
        assertFalse(validar(pagos, "porTarjeta", "no-es-una-tarjeta").isEmpty());
        assertFalse(validar(pagos, "porTarjeta", "4111' OR '1'='1").isEmpty());
        // El mensaje es fijo: no incluye el valor (podria ser un PAN)
        for (ConstraintViolation<Object> v : validar(pagos, "porTarjeta", "9999999999999999x")) {
            assertFalse(v.getMessage().contains("9999"));
        }
    }

    // ---------- contrasenas: BCrypt lee 72 BYTES, no 72 caracteres ----------

    private static boolean hayViolacion(Set<? extends ConstraintViolation<?>> violaciones, String texto) {
        return violaciones.stream().anyMatch(v -> v.getPropertyPath().toString().contains(texto));
    }

    @Test
    void contrasenaConAcentosQuePasaDe72BytesSeRechaza() {
        String cabe = "\u00f1".repeat(36);        // 36 caracteres = 72 bytes
        String sePasa = "\u00f1".repeat(37);      // 37 caracteres = 74 bytes (pasaria el limite de 72 caracteres)
        assertTrue(VALIDADOR.validate(new PasswordDto(cabe)).isEmpty());
        assertFalse(VALIDADOR.validate(new PasswordDto(sePasa)).isEmpty());
        assertFalse(VALIDADOR.validate(new RegistroDto("ana.gomez", sePasa, "Ana", null)).isEmpty());
        assertFalse(VALIDADOR.validate(new UsuarioDto("ana.gomez", sePasa, "Ana", null, "VENDEDOR", true)).isEmpty());
    }

    @Test
    void contrasenaDeSoloEspaciosSeRechazaAlCrearUsuario() {
        assertTrue(hayViolacion(VALIDADOR.validate(
                new UsuarioDto("ana.gomez", "        ", "Ana", null, "VENDEDOR", true)), "password"));
        // vacia o ausente sigue significando "no cambiarla" al editar
        assertTrue(VALIDADOR.validate(new UsuarioDto("ana.gomez", null, "Ana", null, "VENDEDOR", true)).isEmpty());
        assertTrue(VALIDADOR.validate(new UsuarioDto("ana.gomez", "", "Ana", null, "VENDEDOR", true)).isEmpty());
        assertTrue(VALIDADOR.validate(new UsuarioDto("ana.gomez", "Secreta-123", "Ana", null, "VENDEDOR", true)).isEmpty());
    }
}

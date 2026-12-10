package com.curso.pv.pago;

import com.curso.pv.cifrado.ServicioCifrado;
import com.curso.pv.common.RecursoNoEncontradoException;
import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.security.UsuarioActual;
import com.curso.pv.usuario.Usuario;
import com.curso.pv.usuario.UsuarioConsultasInseguras;
import com.curso.pv.venta.Venta;
import com.curso.pv.venta.VentaRepositorio;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Familia: API · BOLA en pagos. Un vendedor no puede cobrar ni consultar los pagos de una venta
 * que no es suya. Sin la defensa (ventaPropia) estas pruebas FALLAN.
 */
class PagoBolaTest {

    private static final long VENDEDOR = 3L;
    private static final long CAJERO = 4L;

    private PagoRepositorio pagos;
    private VentaRepositorio ventas;
    private UsuarioConsultasInseguras usuarios;
    private PagoServicio servicio;

    @BeforeEach
    void preparar() {
        pagos = mock(PagoRepositorio.class);
        ventas = mock(VentaRepositorio.class);
        usuarios = mock(UsuarioConsultasInseguras.class);
        servicio = new PagoServicio(pagos, ventas, mock(ServicioAuditoria.class), new UsuarioActual(usuarios),
                mock(ServicioCifrado.class), "clave-de-prueba");

        when(ventas.findById(10L)).thenReturn(Optional.of(venta(10L, VENDEDOR)));
        when(ventas.findById(20L)).thenReturn(Optional.of(venta(20L, CAJERO)));
        when(ventas.findById(999L)).thenReturn(Optional.empty());

        iniciarSesionComo("vendedor", VENDEDOR, "VENDEDOR");
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private void iniciarSesionComo(String username, long id, String rol) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setUsername(username);
        usuario.setRol(rol);
        when(usuarios.porUsername(username)).thenReturn(usuario);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                username, null, List.of(new SimpleGrantedAuthority("ROL_" + rol))));
    }

    private static Venta venta(long id, long usuarioId) {
        Venta venta = new Venta();
        venta.setId(id);
        venta.setUsuarioId(usuarioId);
        return venta;
    }

    // ---------- Ataque: ventaId de otro usuario ----------

    @Test
    void noSePuedenVerLosPagosDeUnaVentaAjena() {
        assertThrows(RecursoNoEncontradoException.class, () -> servicio.porVenta(20L));
        verify(pagos, never()).findByVentaId(any());
    }

    @Test
    void noSePuedeCobrarUnaVentaAjena() {
        assertThrows(RecursoNoEncontradoException.class,
                () -> servicio.procesar(Map.of("ventaId", 20, "metodo", "EFECTIVO", "monto", "50")));
        verify(pagos, never()).save(any());
    }

    @Test
    void noSePuedeCobrarUnaVentaQueNoExiste() {
        assertThrows(RecursoNoEncontradoException.class,
                () -> servicio.procesar(Map.of("ventaId", 999, "metodo", "EFECTIVO", "monto", "50")));
        verify(pagos, never()).save(any());
    }

    @Test
    void elListadoSoloTraeLosPagosDeSusVentas() {
        Pago suyo = new Pago();
        suyo.setVentaId(10L);
        when(ventas.findByUsuarioId(VENDEDOR)).thenReturn(List.of(venta(10L, VENDEDOR)));
        when(pagos.findByVentaIdIn(List.of(10L))).thenReturn(List.of(suyo));

        assertEquals(List.of(suyo), servicio.listar());
        verify(pagos, never()).findAll();
    }

    // ---------- Camino feliz ----------

    @Test
    void siPuedeCobrarYConsultarSuPropiaVenta() {
        when(pagos.save(any(Pago.class))).thenAnswer(i -> i.getArgument(0));
        when(pagos.findByVentaId(10L)).thenReturn(List.of());

        Map<String, Object> respuesta = servicio.procesar(Map.of("ventaId", 10, "metodo", "EFECTIVO", "monto", "50"));
        assertEquals("APROBADO", respuesta.get("estado"));
        assertEquals(List.of(), servicio.porVenta(10L));
    }

    @Test
    void adminSiPuedeConsultarYListarTodo() {
        iniciarSesionComo("admin", 1L, "ADMIN");
        when(pagos.findByVentaId(20L)).thenReturn(List.of());
        when(pagos.findAll()).thenReturn(List.of(new Pago()));

        assertEquals(List.of(), servicio.porVenta(20L));
        assertEquals(1, servicio.listar().size());
    }
}

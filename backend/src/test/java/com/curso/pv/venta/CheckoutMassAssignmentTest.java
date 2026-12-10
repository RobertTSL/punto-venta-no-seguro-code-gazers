package com.curso.pv.venta;

import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.producto.ProductoRepositorio;
import com.curso.pv.security.UsuarioActual;
import com.curso.pv.usuario.Usuario;
import com.curso.pv.usuario.UsuarioConsultasInseguras;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Familia: API · Mass Assignment en el checkout. El cuerpo es un Map: antes se leian de el
 * "usuarioId" (atribuir la venta a otro vendedor) y "estado" (crear ventas con el estado que quiera).
 * Sin la defensa estas pruebas FALLAN: la venta se guardaria con usuarioId 4 y estado ANULADA.
 */
class CheckoutMassAssignmentTest {

    private static final long VENDEDOR = 3L;
    private static final long OTRO_USUARIO = 4L;

    private VentaRepositorio ventas;
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        ventas = mock(VentaRepositorio.class);
        UsuarioConsultasInseguras usuarios = mock(UsuarioConsultasInseguras.class);
        Usuario vendedor = new Usuario();
        vendedor.setId(VENDEDOR);
        vendedor.setUsername("vendedor");
        vendedor.setRol("VENDEDOR");
        when(usuarios.porUsername("vendedor")).thenReturn(vendedor);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "vendedor", null, List.of(new SimpleGrantedAuthority("ROL_VENDEDOR"))));

        VentaServicio servicio = new VentaServicio(ventas, mock(VentaConsultasInseguras.class),
                mock(VentaItemRepositorio.class), mock(ProductoRepositorio.class),
                mock(MovimientoInventarioRepositorio.class), mock(MovimientoConsultasInseguras.class),
                mock(ServicioAuditoria.class), new UsuarioActual(usuarios));
        mvc = MockMvcBuilders.standaloneSetup(new VentaControlador(servicio)).build();
        when(ventas.save(any(Venta.class))).thenAnswer(i -> i.getArgument(0));
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private static List<Map<String, Object>> carritoConUnaLinea() {
        Map<String, Object> linea = new HashMap<>();
        linea.put("productoId", 1L);
        linea.put("cantidad", 1);
        linea.put("precioUnit", new BigDecimal("10.00"));
        List<Map<String, Object>> carrito = new ArrayList<>();
        carrito.add(linea);
        return carrito;
    }

    @Test
    void elCheckoutIgnoraUsuarioIdYEstadoDelCuerpo() throws Exception {
        mvc.perform(post("/api/ventas/checkout").sessionAttr("carrito", carritoConUnaLinea())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"usuarioId\":" + OTRO_USUARIO + ",\"estado\":\"ANULADA\",\"clienteId\":2,\"descuento\":0}"));

        ArgumentCaptor<Venta> captor = ArgumentCaptor.forClass(Venta.class);
        verify(ventas).save(captor.capture());
        assertEquals(VENDEDOR, captor.getValue().getUsuarioId(), "el vendedor es el de la sesion, no el del cuerpo");
        assertEquals("COMPLETADA", captor.getValue().getEstado(), "el estado lo fija el servidor");
        assertEquals(2L, captor.getValue().getClienteId(), "el cliente SI lo elige el cajero");
    }
}

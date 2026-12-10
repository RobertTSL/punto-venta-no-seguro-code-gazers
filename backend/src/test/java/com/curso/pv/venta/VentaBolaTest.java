package com.curso.pv.venta;

import com.curso.pv.common.ManejadorGlobalDeErrores;
import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.producto.ProductoRepositorio;
import com.curso.pv.security.UsuarioActual;
import com.curso.pv.usuario.Usuario;
import com.curso.pv.usuario.UsuarioConsultasInseguras;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Familia: API · BOLA (Broken Object Level Authorization).
 *
 * Usa el VentaServicio y el UsuarioActual REALES; solo la base de datos esta simulada. El usuario
 * de la sesion sale del SecurityContext, como en produccion. Sin la defensa (ventaPropia /
 * puedeAccederA) estas pruebas FALLAN: el vendedor recibiria 200 con la venta del cajero.
 */
class VentaBolaTest {

    // ids sembrados: vendedor = 3, cajero = 4, admin = 1
    private static final long VENDEDOR = 3L;
    private static final long CAJERO = 4L;
    private static final long VENTA_DEL_VENDEDOR = 10L;
    private static final long VENTA_DEL_CAJERO = 20L;

    private VentaRepositorio ventas;
    private VentaItemRepositorio items;
    private UsuarioConsultasInseguras usuarios;
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        ventas = mock(VentaRepositorio.class);
        items = mock(VentaItemRepositorio.class);
        usuarios = mock(UsuarioConsultasInseguras.class);
        UsuarioActual usuarioActual = new UsuarioActual(usuarios);

        VentaServicio servicio = new VentaServicio(ventas, mock(VentaConsultasInseguras.class), items,
                mock(ProductoRepositorio.class), mock(MovimientoInventarioRepositorio.class),
                mock(MovimientoConsultasInseguras.class), mock(ServicioAuditoria.class), usuarioActual);
        mvc = MockMvcBuilders.standaloneSetup(new VentaControlador(servicio))
                .setControllerAdvice(new ManejadorGlobalDeErrores()).build();

        when(ventas.findById(VENTA_DEL_VENDEDOR)).thenReturn(Optional.of(venta(VENTA_DEL_VENDEDOR, VENDEDOR)));
        when(ventas.findById(VENTA_DEL_CAJERO)).thenReturn(Optional.of(venta(VENTA_DEL_CAJERO, CAJERO)));
        when(ventas.findById(999L)).thenReturn(Optional.empty());
        when(items.porVenta(any())).thenReturn(List.of());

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
        venta.setFolio("V-TEST-" + id);
        return venta;
    }

    // ---------- Ataque: cambiar el id en la URL para leer / anular la venta de otro ----------

    @Test
    void vendedorNoPuedeLeerLaVentaDeOtroUsuario() throws Exception {
        mvc.perform(get("/api/ventas/" + VENTA_DEL_CAJERO)).andExpect(status().isNotFound());
    }

    @Test
    void vendedorNoPuedeLeerLosItemsDeLaVentaDeOtroUsuario() throws Exception {
        mvc.perform(get("/api/ventas/" + VENTA_DEL_CAJERO + "/items")).andExpect(status().isNotFound());
        verify(items, never()).porVenta(any());
    }

    @Test
    void vendedorNoPuedeAnularLaVentaDeOtroUsuario() throws Exception {
        mvc.perform(post("/api/ventas/" + VENTA_DEL_CAJERO + "/anular")).andExpect(status().isNotFound());
        verify(ventas, never()).save(any());
    }

    @Test
    void ventaAjenaEInexistenteSonIndistinguibles() throws Exception {
        String ajena = mvc.perform(get("/api/ventas/" + VENTA_DEL_CAJERO))
                .andReturn().getResponse().getContentAsString();
        String inexistente = mvc.perform(get("/api/ventas/999"))
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        assertEquals(inexistente, ajena, "el atacante no debe poder distinguir 'ajena' de 'no existe'");
    }

    @Test
    void elListadoSoloTraeLasVentasDelUsuario() throws Exception {
        when(ventas.findByUsuarioId(VENDEDOR)).thenReturn(List.of(venta(VENTA_DEL_VENDEDOR, VENDEDOR)));
        mvc.perform(get("/api/ventas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].usuarioId").value((int) VENDEDOR));
        verify(ventas, never()).findAll();
    }

    // ---------- Camino feliz: lo legitimo sigue funcionando ----------

    @Test
    void vendedorSiPuedeLeerYAnularSuPropiaVenta() throws Exception {
        when(ventas.save(any(Venta.class))).thenAnswer(i -> i.getArgument(0));
        mvc.perform(get("/api/ventas/" + VENTA_DEL_VENDEDOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.folio").value("V-TEST-" + VENTA_DEL_VENDEDOR));
        mvc.perform(post("/api/ventas/" + VENTA_DEL_VENDEDOR + "/anular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ANULADA"));
    }

    @Test
    void adminSiPuedeLeerCualquierVentaYListarTodas() throws Exception {
        iniciarSesionComo("admin", 1L, "ADMIN");
        when(ventas.findAll()).thenReturn(List.of(venta(10L, VENDEDOR), venta(20L, CAJERO)));
        mvc.perform(get("/api/ventas/" + VENTA_DEL_CAJERO)).andExpect(status().isOk());
        mvc.perform(get("/api/ventas")).andExpect(jsonPath("$.length()").value(2));
    }
}

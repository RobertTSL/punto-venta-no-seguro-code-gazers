package com.curso.pv.api;

import com.curso.pv.cliente.ClienteControlador;
import com.curso.pv.cliente.ClienteServicio;
import com.curso.pv.common.Autorizacion;
import com.curso.pv.common.ConfiguracionSeguridadMetodos;
import com.curso.pv.pago.PagoControlador;
import com.curso.pv.pago.PagoServicio;
import com.curso.pv.producto.CategoriaControlador;
import com.curso.pv.producto.ProductoControlador;
import com.curso.pv.producto.ProductoServicio;
import com.curso.pv.security.UsuarioActual;
import com.curso.pv.usuario.UsuarioControlador;
import com.curso.pv.usuario.UsuarioServicio;
import com.curso.pv.venta.VentaControlador;
import com.curso.pv.venta.VentaServicio;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Familia: API · RBAC en el servidor. Levanta un contexto de Spring minimo (solo seguridad por metodo y
 * los controladores reales con servicios simulados) y llama a los controladores como VENDEDOR y como ADMIN.
 * Sin @SoloAdmin / @PreAuthorize estas pruebas FALLAN: el VENDEDOR no recibiria AccessDeniedException.
 * "Permitido" significa que la seguridad no lo bloquea (el cuerpo del metodo puede fallar con datos nulos).
 */
class RbacMetodosTest {

    private AnnotationConfigApplicationContext ctx;
    private UsuarioActual usuarioActual;
    private UsuarioControlador usuarios;
    private ProductoControlador productos;
    private CategoriaControlador categorias;
    private ClienteControlador clientes;
    private PagoControlador pagos;
    private VentaControlador ventas;

    @BeforeEach
    void preparar() {
        usuarioActual = mock(UsuarioActual.class);
        ctx = new AnnotationConfigApplicationContext();
        ctx.register(ConfiguracionSeguridadMetodos.class, Autorizacion.class);
        ctx.registerBean(UsuarioActual.class, () -> usuarioActual);
        ctx.registerBean(UsuarioServicio.class, () -> mock(UsuarioServicio.class));
        ctx.registerBean(ProductoServicio.class, () -> mock(ProductoServicio.class));
        ctx.registerBean(ClienteServicio.class, () -> mock(ClienteServicio.class));
        ctx.registerBean(PagoServicio.class, () -> mock(PagoServicio.class));
        ctx.registerBean(VentaServicio.class, () -> mock(VentaServicio.class));
        ctx.register(UsuarioControlador.class, ProductoControlador.class, CategoriaControlador.class,
                ClienteControlador.class, PagoControlador.class, VentaControlador.class);
        ctx.refresh();
        usuarios = ctx.getBean(UsuarioControlador.class);
        productos = ctx.getBean(ProductoControlador.class);
        categorias = ctx.getBean(CategoriaControlador.class);
        clientes = ctx.getBean(ClienteControlador.class);
        pagos = ctx.getBean(PagoControlador.class);
        ventas = ctx.getBean(VentaControlador.class);
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
        ctx.close();
    }

    private static void entrarComo(String rol) {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("usuario", "x", rol));
    }

    private static void prohibido(org.junit.jupiter.api.function.Executable accion) {
        assertThrows(AccessDeniedException.class, accion);
    }

    /** La seguridad no debe bloquearlo; cualquier otro error (datos nulos de la prueba) no importa. */
    private static void permitido(org.junit.jupiter.api.function.Executable accion) {
        try {
            accion.execute();
        } catch (AccessDeniedException e) {
            fail("Deberia estar permitido pero se nego el acceso: " + e.getMessage());
        } catch (Throwable ignorado) {
            // paso la seguridad; fallo despues por los argumentos de prueba
        }
    }

    // ---------- VENDEDOR: lo que NO puede ----------

    @Test
    void vendedorNoPuedeAdministrarUsuarios() {
        entrarComo("ROL_VENDEDOR");
        prohibido(() -> usuarios.listar());
        prohibido(() -> usuarios.buscar("ana"));
        prohibido(() -> usuarios.obtener(1L));
        prohibido(() -> usuarios.crear(null));
        prohibido(() -> usuarios.actualizar(1L, null));
        prohibido(() -> usuarios.eliminar(1L));
    }

    @Test
    void vendedorNoPuedeCambiarLaContrasenaDeOtroPeroSiLaSuya() {
        entrarComo("ROL_VENDEDOR");
        when(usuarioActual.puedeAccederA(5L)).thenReturn(true);    // su propio id
        when(usuarioActual.puedeAccederA(9L)).thenReturn(false);   // el de otra persona
        permitido(() -> usuarios.cambiarPassword(5L, null));
        prohibido(() -> usuarios.cambiarPassword(9L, null));
    }

    @Test
    void vendedorNoPuedeCambiarElCatalogo() {
        entrarComo("ROL_VENDEDOR");
        prohibido(() -> productos.crear(null, null));
        prohibido(() -> productos.actualizar(1L, null));
        prohibido(() -> productos.eliminar(1L));
        prohibido(() -> categorias.crear(null));
        prohibido(() -> categorias.eliminar(1L));
    }

    @Test
    void vendedorNoPuedeEliminarClientes() {
        entrarComo("ROL_VENDEDOR");
        prohibido(() -> clientes.eliminar(1L));
    }

    @Test
    void vendedorNoPuedeVerTarjetasNiLaConfiguracionDeLaPasarela() {
        entrarComo("ROL_VENDEDOR");
        prohibido(() -> pagos.porTarjeta("4111 1111 1111 1111"));
        prohibido(() -> pagos.configuracion());
    }

    // ---------- VENDEDOR: lo que SI puede (la caja sigue funcionando) ----------

    @Test
    void vendedorSiPuedeVenderCobrarYConsultar() {
        entrarComo("ROL_VENDEDOR");
        permitido(() -> productos.listar());
        permitido(() -> productos.obtener(1L));
        permitido(() -> productos.buscar("cafe"));
        permitido(() -> productos.stockBajo());
        permitido(() -> categorias.listar());
        permitido(() -> clientes.listar());
        permitido(() -> clientes.crear(null));
        permitido(() -> clientes.actualizar(1L, null));
        permitido(() -> ventas.verCarrito(null));
        permitido(() -> ventas.checkout(null, null));
        permitido(() -> ventas.listar());
        permitido(() -> pagos.procesar(null));
        permitido(() -> pagos.listar());
        permitido(() -> pagos.porVenta(1L));
    }

    // ---------- ADMIN: puede todo lo anterior ----------

    @Test
    void adminPuedeTodo() {
        entrarComo("ROL_ADMIN");
        permitido(() -> usuarios.listar());
        permitido(() -> usuarios.crear(null));
        permitido(() -> usuarios.eliminar(1L));
        permitido(() -> usuarios.cambiarPassword(9L, null));   // puedeAccederA simulado: lo decide el rol
        permitido(() -> productos.crear(null, null));
        permitido(() -> productos.actualizar(1L, null));
        permitido(() -> productos.eliminar(1L));
        permitido(() -> categorias.crear(null));
        permitido(() -> categorias.eliminar(1L));
        permitido(() -> clientes.eliminar(1L));
        permitido(() -> pagos.porTarjeta("4111 1111 1111 1111"));
        permitido(() -> pagos.configuracion());
    }
}

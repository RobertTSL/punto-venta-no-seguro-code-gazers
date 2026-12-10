package com.curso.pv.api;

import com.curso.pv.cliente.Cliente;
import com.curso.pv.cliente.ClienteControlador;
import com.curso.pv.cliente.ClienteServicio;
import com.curso.pv.producto.Categoria;
import com.curso.pv.producto.CategoriaControlador;
import com.curso.pv.producto.Producto;
import com.curso.pv.producto.ProductoControlador;
import com.curso.pv.producto.ProductoServicio;
import com.curso.pv.usuario.Usuario;
import com.curso.pv.usuario.UsuarioControlador;
import com.curso.pv.usuario.UsuarioServicio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Familia: API · Mass Assignment. Los controladores reciben DTOs: los campos que el cliente no debe
 * decidir (id, imagenPath, fechas de auditoria) NO llegan a la entidad aunque vengan en el JSON.
 * Sin los DTO (@RequestBody Usuario / Producto / Cliente / Categoria) estas pruebas FALLAN: el id
 * enviado llegaria al servicio y save() sobrescribiria el registro de otro.
 */
class MassAssignmentDtoTest {

    private UsuarioServicio usuarios;
    private ProductoServicio productos;
    private ClienteServicio clientes;
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        usuarios = mock(UsuarioServicio.class);
        productos = mock(ProductoServicio.class);
        clientes = mock(ClienteServicio.class);
        mvc = MockMvcBuilders.standaloneSetup(new UsuarioControlador(usuarios),
                new ProductoControlador(productos), new ClienteControlador(clientes),
                new CategoriaControlador(productos)).build();
    }

    private static final String EXTRA = "\"id\":1,\"creadoEn\":\"2000-01-01T00:00:00\",\"actualizadoEn\":\"2000-01-01T00:00:00\"";

    // ---------- Usuarios ----------

    @Test
    void crearUsuarioIgnoraIdYFechasPeroConservaLosCamposPermitidos() throws Exception {
        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON)
                .content("{" + EXTRA + ",\"username\":\"ana\",\"password\":\"Secreta-123\",\"nombre\":\"Ana\",\"rol\":\"VENDEDOR\"}"));
        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).crear(captor.capture());
        assertNull(captor.getValue().getId(), "el id no puede venir del cliente (sobrescribiria otro usuario)");
        assertNull(captor.getValue().getCreadoEn());
        assertEquals("ana", captor.getValue().getUsername());
        assertEquals("Secreta-123", captor.getValue().getPassword());
        assertEquals("VENDEDOR", captor.getValue().getRol());
    }

    @Test
    void actualizarUsuarioIgnoraElIdDelCuerpo() throws Exception {
        mvc.perform(put("/api/usuarios/5").contentType(MediaType.APPLICATION_JSON)
                .content("{" + EXTRA + ",\"username\":\"ana\",\"nombre\":\"Ana\"}"));
        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).actualizar(eq(5L), captor.capture());
        assertNull(captor.getValue().getId());
    }

    // ---------- Productos ----------

    @Test
    void crearProductoIgnoraIdFechasEImagenPath() throws Exception {
        String json = "{" + EXTRA + ",\"imagenPath\":\"../../etc/passwd\",\"sku\":\"SKU-1\",\"nombre\":\"Cafe\",\"precio\":19.5,\"costo\":10,\"stock\":3,\"stockMinimo\":5}";
        mvc.perform(multipart("/api/productos")
                .file(new MockMultipartFile("producto", "producto.json", "application/json",
                        json.getBytes(StandardCharsets.UTF_8))));
        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productos).crear(captor.capture(), any());
        assertNull(captor.getValue().getId());
        assertNull(captor.getValue().getCreadoEn());
        assertNull(captor.getValue().getImagenPath(), "la ruta de la imagen solo la fija el servidor");
        assertEquals("SKU-1", captor.getValue().getSku());
        assertEquals(new BigDecimal("19.5"), captor.getValue().getPrecio());
        assertEquals(3, captor.getValue().getStock());
    }

    @Test
    void actualizarProductoIgnoraIdEImagenPath() throws Exception {
        mvc.perform(put("/api/productos/7").contentType(MediaType.APPLICATION_JSON)
                .content("{" + EXTRA + ",\"imagenPath\":\"/etc/shadow\",\"sku\":\"SKU-1\",\"nombre\":\"Cafe\",\"precio\":1,\"costo\":1,\"stock\":1,\"stockMinimo\":1}"));
        ArgumentCaptor<Producto> captor = ArgumentCaptor.forClass(Producto.class);
        verify(productos).actualizar(eq(7L), captor.capture());
        assertNull(captor.getValue().getId());
        assertNull(captor.getValue().getImagenPath());
    }

    // ---------- Clientes ----------

    @Test
    void crearYActualizarClienteIgnoranId() throws Exception {
        String cuerpo = "{" + EXTRA + ",\"documento\":\"D-1\",\"nombre\":\"Luis\"}";
        mvc.perform(post("/api/clientes").contentType(MediaType.APPLICATION_JSON).content(cuerpo));
        mvc.perform(put("/api/clientes/9").contentType(MediaType.APPLICATION_JSON).content(cuerpo));
        ArgumentCaptor<Cliente> creado = ArgumentCaptor.forClass(Cliente.class);
        ArgumentCaptor<Cliente> editado = ArgumentCaptor.forClass(Cliente.class);
        verify(clientes).crear(creado.capture());
        verify(clientes).actualizar(eq(9L), editado.capture());
        assertNull(creado.getValue().getId());
        assertNull(editado.getValue().getId());
        assertEquals("D-1", creado.getValue().getDocumento());
    }

    // ---------- Categorias ----------

    @Test
    void crearCategoriaIgnoraId() throws Exception {
        mvc.perform(post("/api/categorias").contentType(MediaType.APPLICATION_JSON)
                .content("{" + EXTRA + ",\"nombre\":\"Bebidas\"}"));
        ArgumentCaptor<Categoria> captor = ArgumentCaptor.forClass(Categoria.class);
        verify(productos).crearCategoria(captor.capture());
        assertNull(captor.getValue().getId());
        assertEquals("Bebidas", captor.getValue().getNombre());
    }
}

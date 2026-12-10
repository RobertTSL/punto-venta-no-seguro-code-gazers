package com.curso.pv.api;

import com.curso.pv.auth.AuthControlador;
import com.curso.pv.auth.AuthServicio;
import com.curso.pv.cliente.ClienteControlador;
import com.curso.pv.cliente.ClienteServicio;
import com.curso.pv.common.ManejadorGlobalDeErrores;
import com.curso.pv.pago.PagoControlador;
import com.curso.pv.pago.PagoServicio;
import com.curso.pv.producto.CategoriaControlador;
import com.curso.pv.producto.ProductoControlador;
import com.curso.pv.producto.ProductoServicio;
import com.curso.pv.usuario.UsuarioControlador;
import com.curso.pv.usuario.UsuarioServicio;
import com.curso.pv.venta.VentaControlador;
import com.curso.pv.venta.VentaServicio;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Familia: API · Validacion de esquema (@Valid). Una entrada que no cumple el esquema se rechaza con
 * 400 ANTES de llegar a la logica de negocio y sin reflejar el valor rechazado. Sin @Valid / sin las
 * restricciones de los DTO estas pruebas FALLAN: el servicio simulado se llamaria con datos invalidos.
 * Usa los controladores y el ManejadorGlobalDeErrores reales; los servicios estan simulados.
 */
class ValidacionEsquemaTest {

    private UsuarioServicio usuarios;
    private ProductoServicio productos;
    private VentaServicio ventas;
    private PagoServicio pagos;
    private AuthServicio auth;
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        usuarios = mock(UsuarioServicio.class);
        productos = mock(ProductoServicio.class);
        ventas = mock(VentaServicio.class);
        pagos = mock(PagoServicio.class);
        auth = mock(AuthServicio.class);
        mvc = MockMvcBuilders.standaloneSetup(
                        new UsuarioControlador(usuarios), new ProductoControlador(productos),
                        new ClienteControlador(mock(ClienteServicio.class)), new CategoriaControlador(productos),
                        new VentaControlador(ventas), new PagoControlador(pagos),
                        new AuthControlador(mock(AuthenticationManager.class),
                                mock(HttpSessionSecurityContextRepository.class), auth))
                .setControllerAdvice(new ManejadorGlobalDeErrores()).build();
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder peticion, String cuerpo) {
        return peticion.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    // ---------- Usuarios ----------

    @Test
    void usuarioConRolInventadoSeRechaza() throws Exception {
        mvc.perform(json(post("/api/usuarios"),
                        "{\"username\":\"ana\",\"password\":\"Secreta-123\",\"nombre\":\"Ana\",\"rol\":\"SUPERADMIN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Datos invalidos"))
                .andExpect(jsonPath("$.campos.rol").exists());
        verify(usuarios, never()).crear(any());
    }

    @Test
    void usuarioConNombreDeUsuarioConCaracteresRarosSeRechaza() throws Exception {
        mvc.perform(json(post("/api/usuarios"),
                        "{\"username\":\"ana<script>\",\"password\":\"Secreta-123\",\"nombre\":\"Ana\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.username").exists());
        verify(usuarios, never()).crear(any());
    }

    @Test
    void contrasenaCortaAlCrearOCambiarSeRechaza() throws Exception {
        mvc.perform(json(post("/api/usuarios"), "{\"username\":\"ana\",\"password\":\"abc\",\"nombre\":\"Ana\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.password").exists());
        mvc.perform(json(post("/api/usuarios/3/password"), "{\"password\":\"123\"}"))
                .andExpect(status().isBadRequest());
        verify(usuarios, never()).crear(any());
        verify(usuarios, never()).cambiarPassword(any(), any());
    }

    // ---------- Productos / clientes / categorias ----------

    @Test
    void productoConPrecioNegativoYStockAbsurdoSeRechaza() throws Exception {
        mvc.perform(json(put("/api/productos/7"),
                        "{\"sku\":\"SKU-1\",\"nombre\":\"Cafe\",\"precio\":-5,\"costo\":1,\"stock\":99999999,\"stockMinimo\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.precio").exists())
                .andExpect(jsonPath("$.campos.stock").exists());
        verify(productos, never()).actualizar(any(), any());
    }

    @Test
    void productoSinPrecioNoSePuedeEditarParaNoReiniciarloACero() throws Exception {
        mvc.perform(json(put("/api/productos/7"), "{\"sku\":\"SKU-1\",\"nombre\":\"Cafe\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.precio").exists());
        verify(productos, never()).actualizar(any(), any());
    }

    @Test
    void clienteConCorreoOTelefonoInvalidoSeRechaza() throws Exception {
        mvc.perform(json(post("/api/clientes"),
                        "{\"documento\":\"D-1\",\"nombre\":\"Luis\",\"email\":\"no-es-correo\",\"telefono\":\"abc\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.email").exists())
                .andExpect(jsonPath("$.campos.telefono").exists());
    }

    @Test
    void categoriaSinNombreSeRechaza() throws Exception {
        mvc.perform(json(post("/api/categorias"), "{\"nombre\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nombre").exists());
        verify(productos, never()).crearCategoria(any());
    }

    // ---------- Checkout ----------

    @Test
    void checkoutConDescuentoNegativoSeRechaza() throws Exception {
        mvc.perform(json(post("/api/ventas/checkout"), "{\"clienteId\":2,\"descuento\":-50}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.descuento").exists());
        verify(ventas, never()).checkout(any(), any());
    }

    // ---------- Pagos ----------

    @Test
    void pagoConMetodoInventadoOSinMontoSeRechaza() throws Exception {
        mvc.perform(json(post("/api/pagos/procesar"), "{\"ventaId\":10,\"metodo\":\"BITCOIN\",\"monto\":\"50\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.metodo").exists());
        mvc.perform(json(post("/api/pagos/procesar"), "{\"ventaId\":10,\"metodo\":\"EFECTIVO\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.monto").exists());
        mvc.perform(json(post("/api/pagos/procesar"), "{\"ventaId\":10,\"metodo\":\"EFECTIVO\",\"monto\":\"-1\"}"))
                .andExpect(status().isBadRequest());
        verify(pagos, never()).procesar(any());
    }

    @Test
    void pagoConTarjetaSinNumeroOConCvvMalFormadoSeRechaza() throws Exception {
        mvc.perform(json(post("/api/pagos/procesar"), "{\"ventaId\":10,\"metodo\":\"TARJETA\",\"monto\":\"50\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(json(post("/api/pagos/procesar"),
                        "{\"ventaId\":10,\"metodo\":\"TARJETA\",\"numeroTarjeta\":\"4111111111111111\",\"cvv\":\"12\",\"monto\":\"50\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.cvv").exists());
        verify(pagos, never()).procesar(any());
    }

    @Test
    void pagoValidoLlegaAlServicioSoloConCamposConocidos() throws Exception {
        mvc.perform(json(post("/api/pagos/procesar"),
                        "{\"ventaId\":10,\"metodo\":\"EFECTIVO\",\"monto\":\"50\",\"estado\":\"APROBADO\",\"rol\":\"ADMIN\"}"))
                .andExpect(status().isOk());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(pagos).procesar(captor.capture());
        assertTrue(captor.getValue().containsKey("ventaId"));
        assertFalse(captor.getValue().containsKey("estado"));
        assertFalse(captor.getValue().containsKey("rol"));
    }

    @Test
    void elErrorDeValidacionNoReflejaElValorRechazado() throws Exception {
        String respuesta = mvc.perform(json(post("/api/pagos/procesar"),
                        "{\"ventaId\":10,\"metodo\":\"TARJETA\",\"numeroTarjeta\":\"4111abcd11111111\",\"monto\":\"50\"}"))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();
        assertFalse(respuesta.contains("4111abcd"), "la respuesta no debe repetir el numero de tarjeta enviado");
    }

    // ---------- Autenticacion ----------

    @Test
    void loginSinContrasenaSeRechaza() throws Exception {
        mvc.perform(json(post("/api/auth/login"), "{\"username\":\"admin\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.password").exists());
    }

    @Test
    void registroConContrasenaCortaSeRechaza() throws Exception {
        mvc.perform(json(post("/api/auth/registro"), "{\"username\":\"nuevo\",\"password\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.password").exists());
        verify(auth, never()).registrar(any(), any());
    }

    // ---------- Forma de la peticion: ya no es un 500 ----------

    @Test
    void jsonMalFormadoDa400YNoUn500() throws Exception {
        String respuesta = mvc.perform(json(post("/api/clientes"), "{esto no es json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Cuerpo de la peticion invalido"))
                .andReturn().getResponse().getContentAsString();
        assertFalse(respuesta.contains("Exception"), "no se filtran clases ni detalles internos");
    }

    @Test
    void textoDondeVaUnNumeroDa400() throws Exception {
        mvc.perform(json(put("/api/productos/7"),
                        "{\"sku\":\"A\",\"nombre\":\"n\",\"precio\":\"abc\",\"costo\":1,\"stock\":1,\"stockMinimo\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Cuerpo de la peticion invalido"));
    }

    @Test
    void crearProductoConJsonEnLugarDeMultipartDa415() throws Exception {
        mvc.perform(json(post("/api/productos"), "{}")).andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void contenidoQueNoEsJsonDa415() throws Exception {
        mvc.perform(post("/api/usuarios").contentType(MediaType.TEXT_PLAIN).content("hola"))
                .andExpect(status().isUnsupportedMediaType());
    }
}

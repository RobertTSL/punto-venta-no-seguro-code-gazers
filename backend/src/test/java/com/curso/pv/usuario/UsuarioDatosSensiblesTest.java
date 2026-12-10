package com.curso.pv.usuario;

import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.security.UsuarioActual;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Familias: cifrado en reposo (hash de contrasenas) y exposicion de datos sensibles (la contrasena no sale). */
class UsuarioDatosSensiblesTest {

    private final PasswordEncoder codificador = new BCryptPasswordEncoder(4); // costo bajo solo para la prueba
    private final UsuarioRepositorio repositorio = mock(UsuarioRepositorio.class);
    private final ServicioAuditoria auditoria = mock(ServicioAuditoria.class);
    private final UsuarioServicio servicio = new UsuarioServicio(repositorio, mock(UsuarioConsultasInseguras.class),
            auditoria, mock(UsuarioActual.class), codificador);

    private Usuario guardadoPorElRepositorio() {
        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(repositorio).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void crearUsuarioGuardaUnHashBcryptNuncaLaContrasena() {
        when(repositorio.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
        Usuario nuevo = new Usuario();
        nuevo.setUsername("ana");
        nuevo.setPassword("Secreta-123");

        servicio.crear(nuevo);

        Usuario guardado = guardadoPorElRepositorio();
        assertNotEquals("Secreta-123", guardado.getPassword());
        assertTrue(guardado.getPassword().startsWith("$2"));
        assertTrue(codificador.matches("Secreta-123", guardado.getPassword()));
    }

    @Test
    void crearUsuarioSinContrasenaSeRechaza() {
        Usuario nuevo = new Usuario();
        nuevo.setUsername("ana");
        assertThrows(IllegalArgumentException.class, () -> servicio.crear(nuevo));
    }

    @Test
    void actualizarSinContrasenaConservaElHashActual() {
        Usuario existente = new Usuario();
        existente.setPassword("HASH-ACTUAL");
        when(repositorio.findById(1L)).thenReturn(Optional.of(existente));
        when(repositorio.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
        Usuario datos = new Usuario();
        datos.setUsername("ana");
        datos.setPassword("");

        servicio.actualizar(1L, datos);

        assertEquals("HASH-ACTUAL", guardadoPorElRepositorio().getPassword());
    }

    @Test
    void actualizarConContrasenaNuevaLaGuardaConHash() {
        Usuario existente = new Usuario();
        existente.setPassword("HASH-ACTUAL");
        when(repositorio.findById(1L)).thenReturn(Optional.of(existente));
        when(repositorio.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
        Usuario datos = new Usuario();
        datos.setUsername("ana");
        datos.setPassword("Nueva-456");

        servicio.actualizar(1L, datos);

        assertTrue(codificador.matches("Nueva-456", guardadoPorElRepositorio().getPassword()));
    }

    @Test
    void cambiarContrasenaGuardaHashYLaAuditoriaNoLlevaLaContrasena() {
        Usuario existente = new Usuario();
        when(repositorio.findById(2L)).thenReturn(Optional.of(existente));

        servicio.cambiarPassword(2L, "Otra-789");

        assertTrue(codificador.matches("Otra-789", guardadoPorElRepositorio().getPassword()));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Object> detalle = ArgumentCaptor.forClass(Object.class);
        verify(auditoria).registrar(any(), any(), eq("CAMBIAR_PASSWORD"), eq("USUARIO"), eq(2L), detalle.capture());
        assertFalse(detalle.getValue().toString().contains("Otra-789"));
    }

    @Test
    void elJsonDeUsuariosNuncaIncluyeLaContrasena() throws Exception {
        Usuario u = new Usuario();
        u.setUsername("admin");
        u.setPassword("HASH-SECRETO-NO-DEBE-SALIR");
        u.setNombre("Admin");
        UsuarioServicio simulado = mock(UsuarioServicio.class);
        when(simulado.listar()).thenReturn(List.of(u));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new UsuarioControlador(simulado)).build();

        String cuerpo = mvc.perform(get("/api/usuarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("admin"))
                .andExpect(jsonPath("$[0].password").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertFalse(cuerpo.contains("HASH-SECRETO-NO-DEBE-SALIR"));
    }

    @Test
    void laContrasenaSigueSiendoAceptadaAlCrearDesdeElCliente() throws Exception {
        UsuarioServicio simulado = mock(UsuarioServicio.class);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new UsuarioControlador(simulado)).build();

        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"nuevo\",\"password\":\"abc12345\",\"nombre\":\"N\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<Usuario> recibido = ArgumentCaptor.forClass(Usuario.class);
        verify(simulado).crear(recibido.capture());
        assertEquals("abc12345", recibido.getValue().getPassword());
    }

    @Test
    void cambiarContrasenaViajaEnElCuerpoYNoEnLaUrl() throws Exception {
        UsuarioServicio simulado = mock(UsuarioServicio.class);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new UsuarioControlador(simulado)).build();

        mvc.perform(post("/api/usuarios/3/password").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"Clave-nueva-1\"}"))
                .andExpect(status().isOk());
        verify(simulado).cambiarPassword(eq(3L), eq("Clave-nueva-1"));

        // por la URL (como antes) ya no se acepta
        mvc.perform(post("/api/usuarios/3/password").param("password", "x"))
                .andExpect(status().is4xxClientError());
    }
}

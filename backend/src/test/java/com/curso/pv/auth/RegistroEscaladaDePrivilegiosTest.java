package com.curso.pv.auth;

import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.usuario.Usuario;
import com.curso.pv.usuario.UsuarioConsultasInseguras;
import com.curso.pv.usuario.UsuarioRepositorio;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Familia: Broken Access Control (el rol no lo decide el cliente).
 * Sin el fix, registrar() usa el "rol" del cuerpo y esta prueba FALLA (ADMIN != VENDEDOR).
 */
class RegistroEscaladaDePrivilegiosTest {

    @Test
    void elAutoregistroIgnoraElRolEnviadoPorElCliente() {
        UsuarioRepositorio usuarios = mock(UsuarioRepositorio.class);
        when(usuarios.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
        AuthServicio servicio = new AuthServicio(usuarios, mock(UsuarioConsultasInseguras.class), mock(ServicioAuditoria.class),
                new BCryptPasswordEncoder(4));

        Map<String, String> datos = new HashMap<>();
        datos.put("username", "atacante");
        datos.put("password", "x");
        datos.put("rol", "ADMIN"); // intento de escalada de privilegios

        servicio.registrar(datos, new MockHttpServletRequest());

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(guardado.capture());
        assertEquals("VENDEDOR", guardado.getValue().getRol());
    }

    // Familia: cifrado en reposo. El autoregistro guarda hash BCrypt, no la contrasena.
    @Test
    void elAutoregistroGuardaLaContrasenaConHashBcrypt() {
        UsuarioRepositorio usuarios = mock(UsuarioRepositorio.class);
        when(usuarios.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
        BCryptPasswordEncoder codificador = new BCryptPasswordEncoder(4);
        AuthServicio servicio = new AuthServicio(usuarios, mock(UsuarioConsultasInseguras.class),
                mock(ServicioAuditoria.class), codificador);

        Map<String, String> datos = new HashMap<>();
        datos.put("username", "ana");
        datos.put("password", "Secreta-123");
        servicio.registrar(datos, new MockHttpServletRequest());

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(guardado.capture());
        assertNotEquals("Secreta-123", guardado.getValue().getPassword());
        assertTrue(codificador.matches("Secreta-123", guardado.getValue().getPassword()));
    }
}

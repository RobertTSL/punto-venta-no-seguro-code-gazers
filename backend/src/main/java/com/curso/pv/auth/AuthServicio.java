package com.curso.pv.auth;

import com.curso.pv.log.ServicioAuditoria;
import com.curso.pv.usuario.Usuario;
import com.curso.pv.usuario.UsuarioConsultasInseguras;
import com.curso.pv.usuario.UsuarioRepositorio;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

@Service
public class AuthServicio {

    private final UsuarioRepositorio usuarios;
    private final UsuarioConsultasInseguras consultas;
    private final ServicioAuditoria auditoria;
    private final PasswordEncoder passwordEncoder;

    public AuthServicio(UsuarioRepositorio usuarios,
                        UsuarioConsultasInseguras consultas,
                        ServicioAuditoria auditoria,
                        PasswordEncoder passwordEncoder) {
        this.usuarios = usuarios;
        this.consultas = consultas;
        this.auditoria = auditoria;
        this.passwordEncoder = passwordEncoder;
    }

    // VULNERABILIDAD: cualquiera puede registrarse y elegir su propio rol, incluso ADMIN
    @Transactional
    public Map<String, Object> registrar(Map<String, String> datos, HttpServletRequest request) {
        Map<String, Object> respuesta = new HashMap<>();

        String username = datos.get("username");
        String password = datos.get("password");
        String email = datos.get("email");

        // Corrección: validar que el username y la contraseña esten vacias
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            respuesta.put("error", "Faltan datos de registro");
            return respuesta;
        }
        // Corrección: Validar que sea mas larga la contraseña
        if (password.length() < 8) {
            respuesta.put("error", "La Contraseña debe Tener al menos 8 Caracteres");
            return respuesta;
        }

        // Corrección: Para Validar el Correo
        if (email != null &&
                !email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$")) {
            respuesta.put("error", "Correo inválido");
            return respuesta;
        }

        // VULNERABILIDAD (SQLi): comprobacion de duplicados concatenando el valor
        // Corrección: Esta correccion se hara cuando se tenga el UsuarioRepositorio
        Usuario existente = consultas.porUsername(username);
        if (existente != null) {
            respuesta.put("error", "El usuario ya existe");
            return respuesta;
        }

        Usuario usuario = new Usuario();
        usuario.setUsername(username);
        // VULNERABILIDAD: password en texto plano
        usuario.setPassword(passwordEncoder.encode(password));
        usuario.setNombre(datos.getOrDefault("nombre", username));
        usuario.setEmail(datos.get("email"));
        // VULNERABILIDAD (escalada de privilegios): el rol lo decide el cliente
        usuario.setRol("VENDEDOR");
        usuario.setActivo(true);

        Usuario guardado = usuarios.save(usuario);
        Map<String, Object> dAuditarios = new HashMap<>(datos);
        dAuditarios.put("password", "[PROTEGIDO]");
        auditoria.registrar(guardado.getId(), guardado.getUsername(), "REGISTRO", "USUARIO",
                guardado.getId(), dAuditarios, request);
        Map<String, Object> usuarioR = new HashMap<>();
        usuarioR.put("id", guardado.getId());
        usuarioR.put("username", guardado.getUsername());
        usuarioR.put("nombre", guardado.getNombre());

        respuesta.put("mensaje", "Usuario registrado");
        respuesta.put("usuario", usuarioR);
        return respuesta;
    }
}
package com.curso.pv.usuario;

import com.curso.pv.security.UsuarioActual;
import com.curso.pv.log.ServicioAuditoria;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class UsuarioServicio {

    private final UsuarioRepositorio repositorio;
    private final UsuarioConsultasInseguras consultas;
    private final ServicioAuditoria auditoria;
    private final UsuarioActual usuarioActual;
    private final PasswordEncoder codificador;

    public UsuarioServicio(UsuarioRepositorio repositorio,
                           UsuarioConsultasInseguras consultas,
                           ServicioAuditoria auditoria,
                           UsuarioActual usuarioActual,
                           PasswordEncoder codificador) {
        this.repositorio = repositorio;
        this.consultas = consultas;
        this.auditoria = auditoria;
        this.usuarioActual = usuarioActual;
        this.codificador = codificador;
    }

    /** Datos del usuario aptos para auditoria: sin contrasena. */
    private static Map<String, Object> resumen(Usuario u) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", u.getId());
        m.put("username", u.getUsername());
        m.put("rol", u.getRol());
        m.put("activo", u.getActivo());
        return m;
    }

    @Transactional(readOnly = true)
    public List<Usuario> listar() {
        return repositorio.findAll();
    }

    @Transactional(readOnly = true)
    public List<?> buscar(String texto) {
        // VULNERABILIDAD (SQLi)
        return consultas.buscar(texto);
    }

    @Transactional(readOnly = true)
    public List<?> porRol(String rol) {
        return consultas.porRol(rol);
    }

    // La entidad se devuelve sin la contrasena (Usuario.password es solo de escritura)
    @Transactional(readOnly = true)
    public Usuario obtener(Long id) {
        return repositorio.findById(id).orElse(null);
    }

    @Transactional
    public Usuario crear(Usuario usuario) {
        if (usuario.getPassword() == null || usuario.getPassword().isBlank()) {
            throw new IllegalArgumentException("La contrasena es obligatoria");
        }
        usuario.setPassword(codificador.encode(usuario.getPassword()));
        Usuario guardado = repositorio.save(usuario);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "CREAR", "USUARIO",
                guardado.getId(), resumen(guardado));
        return guardado;
    }

    @Transactional
    public Usuario actualizar(Long id, Usuario datos) {
        Usuario existente = repositorio.findById(id).orElse(null);
        if (existente == null) {
            return null;
        }
        existente.setUsername(datos.getUsername());
        if (datos.getPassword() != null && !datos.getPassword().isBlank()) {
            existente.setPassword(codificador.encode(datos.getPassword()));
        }
        existente.setNombre(datos.getNombre());
        existente.setEmail(datos.getEmail());

        // Solo actualizar rol/activo si vienen explícitos y con valores válidos
        if (datos.getRol() != null && List.of("ADMIN", "VENDEDOR").contains(datos.getRol())) {
            // Evitar que un administrador se quite su propio rol ADMIN accidentalmente
            if (id.equals(usuarioActual.id()) && "ADMIN".equalsIgnoreCase(existente.getRol())
                    && !"ADMIN".equalsIgnoreCase(datos.getRol())) {
                throw new IllegalArgumentException("No puedes retirar tu propio rol ADMIN");
            }
            existente.setRol(datos.getRol());
        }
        if (datos.getActivo() != null) {
            if (id.equals(usuarioActual.id()) && Boolean.FALSE.equals(datos.getActivo())) {
                throw new IllegalArgumentException("No puedes desactivar tu propia cuenta");
            }
            existente.setActivo(datos.getActivo());
        }

        Usuario guardado = repositorio.save(existente);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "ACTUALIZAR", "USUARIO", id, resumen(guardado));
        return guardado;
    }

    @Transactional
    public void eliminar(Long id) {
        if (id.equals(usuarioActual.id())) {
            throw new IllegalArgumentException("No puedes eliminar tu propio usuario");
        }
        Usuario existente = repositorio.findById(id)
                .orElseThrow(com.curso.pv.common.RecursoNoEncontradoException::new);
        repositorio.delete(existente);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "ELIMINAR", "USUARIO", id, Map.of("id", id));
    }

    @Transactional
    public void cambiarPassword(Long id, String nuevaPassword) {
        Usuario usuario = repositorio.findById(id).orElse(null);
        if (usuario == null) {
            return;
        }
        usuario.setPassword(codificador.encode(nuevaPassword));
        repositorio.save(usuario);
        // La auditoria registra QUE se cambio la contrasena, nunca su valor
        Map<String, Object> detalle = new HashMap<>();
        detalle.put("id", id);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "CAMBIAR_PASSWORD", "USUARIO", id, detalle);
    }
}

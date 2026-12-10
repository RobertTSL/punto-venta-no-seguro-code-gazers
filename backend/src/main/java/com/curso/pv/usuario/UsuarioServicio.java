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
        // Contrasena vacia = no cambiarla (el cliente ya no recibe la actual); si viene, se guarda con hash
        if (datos.getPassword() != null && !datos.getPassword().isBlank()) {
            existente.setPassword(codificador.encode(datos.getPassword()));
        }
        existente.setNombre(datos.getNombre());
        existente.setEmail(datos.getEmail());
        // VULNERABILIDAD (BAC): cualquiera puede cambiar el rol de otro usuario
        // sin comprobar que sea administrador ni que el id le pertenezca
        existente.setRol(datos.getRol());
        existente.setActivo(datos.getActivo());
        Usuario guardado = repositorio.save(existente);
        auditoria.registrar(usuarioActual.id(), usuarioActual.username(), "ACTUALIZAR", "USUARIO", id, resumen(guardado));
        return guardado;
    }

    @Transactional
    public void eliminar(Long id) {
        // VULNERABILIDAD: no se valida que exista ni que el usuario tenga permisos
        repositorio.deleteById(id);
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
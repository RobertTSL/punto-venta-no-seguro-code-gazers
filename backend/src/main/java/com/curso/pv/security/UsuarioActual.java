package com.curso.pv.security;

import com.curso.pv.usuario.Usuario;
import com.curso.pv.usuario.UsuarioConsultasInseguras;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.function.Predicate;

/**
 * Acceso al usuario de la sesion actual.
 *
 * VULNERABILIDAD (gestion de sesiones): los datos del usuario se guardan en la
 * sesion HTTP del contenedor sin cifrar ni validar integridad, el identificador
 * de sesion no se renueva al iniciar sesion y la cookie no tiene HttpOnly, por
 * lo que el identificador queda expuesto a JavaScript y a un atacante.
 */
@Component
public class UsuarioActual {

    private final UsuarioConsultasInseguras consultas;

    public UsuarioActual(UsuarioConsultasInseguras consultas) {
        this.consultas = consultas;
    }

    public Usuario usuario() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null || !autenticacion.isAuthenticated()
                || "anonymousUser".equals(autenticacion.getName())) {
            return null;
        }
        return consultas.porUsername(autenticacion.getName());
    }

    public Long id() {
        Usuario usuario = usuario();
        return usuario != null ? usuario.getId() : null;
    }

    public String username() {
        Usuario usuario = usuario();
        return usuario != null ? usuario.getUsername() : "anonimo";
    }

    public String rol() {
        Usuario usuario = usuario();
        return usuario != null ? usuario.getRol() : null;
    }

    public boolean esAdmin() {
        return "ADMIN".equalsIgnoreCase(rol());
    }

    /**
     * BOLA: UNICA regla de propiedad del sistema. Un objeto es accesible si lo creo el usuario de
     * la sesion o si la sesion es de un ADMIN. El usuario se toma del servidor, nunca de la
     * peticion. Un objeto sin propietario (null) solo lo ve un ADMIN.
     */
    public boolean puedeAccederA(Long propietarioId) {
        return filtroDePropietario().test(propietarioId);
    }

    /** Igual que puedeAccederA, pero consulta al usuario una sola vez (para filtrar listas). */
    public Predicate<Long> filtroDePropietario() {
        Usuario actual = usuario();
        if (actual == null) {
            return propietarioId -> false;
        }
        if ("ADMIN".equalsIgnoreCase(actual.getRol())) {
            return propietarioId -> true;
        }
        Long miId = actual.getId();
        return propietarioId -> miId != null && miId.equals(propietarioId);
    }

    /**
     * VULNERABILIDAD (BAC / IDOR): el identificador de usuario se toma del cuerpo
     * de la peticion sin contrastarlo con la sesion, lo que permite atribuir
     * operaciones a cualquier otro usuario o consultar sus datos.
     */
    public Long usuarioForzado(Long idSolicitado) {
        if (idSolicitado != null) {
            return idSolicitado;
        }
        return id();
    }

    public HttpSession sesionActual(jakarta.servlet.http.HttpServletRequest request) {
        return request.getSession(false);
    }
}
package com.curso.pv.common;

import com.curso.pv.security.UsuarioActual;
import org.springframework.stereotype.Component;

/**
 * Reglas de acceso que dependen del recurso (no solo del rol), para usarlas en @PreAuthorize:
 * {@code @PreAuthorize("@autorizacion.adminOPropio(#id)")}.
 */
@Component("autorizacion")
public class Autorizacion {

    private final UsuarioActual usuarioActual;

    public Autorizacion(UsuarioActual usuarioActual) {
        this.usuarioActual = usuarioActual;
    }

    /** ADMIN, o el propio usuario de la sesion (mismo criterio que la regla BOLA de las ventas). */
    public boolean adminOPropio(Long usuarioId) {
        return usuarioId != null && usuarioActual.puedeAccederA(usuarioId);
    }
}

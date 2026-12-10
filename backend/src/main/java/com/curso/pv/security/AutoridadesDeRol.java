package com.curso.pv.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collection;
import java.util.List;

/**
 * Convierte el rol guardado en la BD ("ADMIN") en la autoridad de Spring Security ("ROL_ADMIN").
 * (Reemplaza a CodificadorEnClaro: las contrasenas ahora se codifican con BCrypt, ver SecurityConfig.)
 */
public final class AutoridadesDeRol {

    private AutoridadesDeRol() {
    }

    public static Collection<GrantedAuthority> autoridadesDe(String rol) {
        return List.of(new SimpleGrantedAuthority("ROL_" + rol));
    }
}

package com.curso.pv.security;

import com.curso.pv.usuario.Usuario;
import com.curso.pv.usuario.UsuarioConsultasInseguras;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class UsuariosDetailsService implements UserDetailsService {

    private final UsuarioConsultasInseguras consultas;

    public UsuariosDetailsService(UsuarioConsultasInseguras consultas) {
        this.consultas = consultas;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Usuario usuario = consultas.porUsername(username);

        if (usuario == null) {
            throw new UsernameNotFoundException("Usuario no encontrado: " + username);
        }

        boolean deshabilitado = !Boolean.TRUE.equals(usuario.getActivo());

        return User.withUsername(usuario.getUsername())
                .password(usuario.getPassword())
                .disabled(deshabilitado)
                .authorities(AutoridadesDeRol.autoridadesDe(usuario.getRol()))
                .build();
    }
}

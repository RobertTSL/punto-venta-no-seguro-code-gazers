package com.curso.pv.usuario;

import com.curso.pv.common.ConsultasInseguras;
import org.springframework.stereotype.Repository;

import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 *
 */
@Repository
public class UsuarioConsultasInseguras {

    @PersistenceContext
    private EntityManager em;

    public Usuario porUsername(String username) {
        if (username == null) {
            return null;
        }
        List<Usuario> resultado = em.createQuery(
                        "SELECT u FROM Usuario u WHERE u.username = :username", Usuario.class)
                .setParameter("username", username)
                .getResultList();
        return resultado.isEmpty() ? null : resultado.get(0);
    }

    public List<Usuario> buscar(String texto) {
        String filtro = texto == null ? "" : texto.toLowerCase();
        return em.createQuery(
                        "SELECT u FROM Usuario u "
                                + "WHERE LOWER(u.nombre) LIKE :patron "
                                + "OR LOWER(u.username) LIKE :patron "
                                + "ORDER BY u.nombre", Usuario.class)
                .setParameter("patron", "%" + filtro + "%")
                .getResultList();
    }

    public List<Usuario> porRol(String rol) {
        if (rol == null || rol.isBlank()) {
            return List.of();
        }
        return em.createQuery(
                        "SELECT u FROM Usuario u WHERE u.rol = :rol AND u.activo = true ORDER BY u.nombre",
                        Usuario.class)
                .setParameter("rol", rol)
                .getResultList();
    }
}

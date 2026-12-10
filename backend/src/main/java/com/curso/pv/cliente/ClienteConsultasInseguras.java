package com.curso.pv.cliente;

import com.curso.pv.common.ConsultasInseguras;
import org.springframework.stereotype.Repository;

import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 */
@Repository
public class ClienteConsultasInseguras {

    @PersistenceContext
    private EntityManager em;

    public List<Cliente> buscar(String texto) {
        String filtro = texto == null ? "" : texto.toLowerCase();
        return em.createQuery(
                        "SELECT c FROM Cliente c "
                                + "WHERE (LOWER(c.nombre) LIKE :patron OR LOWER(c.documento) LIKE :patron) "
                                + "AND c.activo = true ORDER BY c.nombre", Cliente.class)
                .setParameter("patron", "%" + filtro + "%")
                .getResultList();
    }
}

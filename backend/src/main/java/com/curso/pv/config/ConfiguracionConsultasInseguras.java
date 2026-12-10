package com.curso.pv.config;

import com.curso.pv.common.ConsultasInseguras;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ConfiguracionConsultasInseguras {

    @PersistenceContext
    private EntityManager em;

    public List<Configuracion> porCategoria(String categoria) {
        if (categoria == null || categoria.isBlank()) {
            return List.of();
        }
        return em.createQuery(
                        "SELECT c FROM Configuracion c WHERE c.categoria = :categoria ORDER BY c.clave",
                        Configuracion.class)
                .setParameter("categoria", categoria)
                .getResultList();
    }
}

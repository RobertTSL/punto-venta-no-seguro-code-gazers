package com.curso.pv.venta;

import com.curso.pv.common.ConsultasInseguras;
import org.springframework.stereotype.Repository;

import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Repository
public class MovimientoConsultasInseguras {

    @PersistenceContext
    private EntityManager em;

    public List<MovimientoInventario> buscar(String tipo, String desde) {
        String filtroTipo = tipo == null ? "" : tipo;
        String filtroDesde = (desde == null || desde.isBlank()) ? "2000-01-01 00:00:00" : desde;

        return em.createQuery(
                        "SELECT m FROM MovimientoInventario m "
                                + "WHERE (:tipo = '' OR m.tipo = :tipo) "
                                + "AND m.registradoEn >= :desde "
                                + "ORDER BY m.registradoEn DESC", MovimientoInventario.class)
                .setParameter("tipo", filtroTipo)
                .setParameter("desde", filtroDesde)
                .getResultList();
    }
}
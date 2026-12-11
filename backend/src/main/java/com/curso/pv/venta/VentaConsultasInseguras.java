package com.curso.pv.venta;

import com.curso.pv.common.ConsultasInseguras;
import org.springframework.stereotype.Repository;

import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Repository
public class VentaConsultasInseguras {

    @PersistenceContext
    private EntityManager em;

    public List<Venta> buscar(String estado, String desde) {
        String filtroEstado = estado == null ? "" : estado;
        String filtroDesde = (desde == null || desde.isBlank()) ? "2000-01-01 00:00:00" : desde;

        return em.createQuery(
                        "SELECT v FROM Venta v "
                                + "WHERE (:estado = '' OR v.estado = :estado) "
                                + "AND v.creadaEn >= :desde "
                                + "ORDER BY v.creadaEn DESC", Venta.class)
                .setParameter("estado", filtroEstado)
                .setParameter("desde", filtroDesde)
                .getResultList();
    }

    public List<Venta> porFolio(String folio) {
        String patron = folio == null ? "" : folio.toLowerCase();
        return em.createQuery(
                        "SELECT v FROM Venta v WHERE LOWER(v.folio) LIKE :patron", Venta.class)
                .setParameter("patron", "%" + patron + "%")
                .getResultList();
    }
}

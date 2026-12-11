package com.curso.pv.producto;

import com.curso.pv.common.ConsultasInseguras;
import org.springframework.stereotype.Repository;

import java.util.List;

import java.math.BigDecimal;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * VULNERABILIDAD (SQLi): implementacion custom de ProductoRepositorio que arma
 * el SQL con concatenacion en tiempo de ejecucion.
 */
@Repository
public class ProductoConsultasInseguras {

    @PersistenceContext
    private EntityManager em;

    private final ConsultasInseguras consultas;

    public ProductoConsultasInseguras(ConsultasInseguras consultas) {
        this.consultas = consultas;
    }

    public List<?> buscar(String texto) {
        String valor = ConsultasInseguras.crudo(texto);
        String sql = "SELECT * FROM productos "
                + "WHERE (LOWER(nombre) LIKE '%" + valor + "%' OR LOWER(sku) LIKE '%" + valor + "%') "
                + "AND activo = true ORDER BY nombre";
        return consultas.ejecutar(sql, Producto.class);
    }

    public List<Producto> buscarPorRango(BigDecimal minimo, BigDecimal maximo) {
        return em.createQuery(
                        "SELECT p FROM Producto p "
                                + "WHERE p.precio >= :minimo AND p.precio <= :maximo "
                                + "AND p.activo = true ORDER BY p.precio DESC", Producto.class)
                .setParameter("minimo", minimo)
                .setParameter("maximo", maximo)
                .getResultList();
    }

    public Producto porSku(String sku) {
        String sql = "SELECT * FROM productos WHERE LOWER(sku) = '" + ConsultasInseguras.crudo(sku) + "'";
        List<?> resultado = consultas.ejecutar(sql, Producto.class);
        return resultado.isEmpty() ? null : (Producto) resultado.get(0);
    }
}

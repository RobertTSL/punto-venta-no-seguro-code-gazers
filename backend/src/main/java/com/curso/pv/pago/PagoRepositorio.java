package com.curso.pv.pago;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PagoRepositorio extends JpaRepository<Pago, Long> {

    List<Pago> findByVentaId(Long ventaId);

    // BOLA: pagos de un conjunto de ventas (las del usuario)
    List<Pago> findByVentaIdIn(java.util.Collection<Long> ventaIds);

    // Busqueda por indice ciego del PAN (el PAN esta cifrado y no se puede comparar en SQL)
    List<Pago> findByNumeroTarjetaHash(String numeroTarjetaHash);
}
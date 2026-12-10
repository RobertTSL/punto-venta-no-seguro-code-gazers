package com.curso.pv.pago;

import com.curso.pv.cifrado.ConvertidorDatoPersonal;
import com.curso.pv.cifrado.ConvertidorPan;
import com.curso.pv.cifrado.Enmascarador;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "pagos", indexes = @Index(name = "idx_pagos_tarjeta_hash", columnList = "numero_tarjeta_hash"))
public class Pago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "venta_id", nullable = false)
    private Long ventaId;

    @Column(name = "metodo", nullable = false)
    private String metodo = "TARJETA";

    // Cifrado en reposo (AES-256-GCM)
    @Convert(converter = ConvertidorDatoPersonal.class)
    @Column(name = "titular", length = 512)
    private String titular;

    // El PAN se guarda CIFRADO (AES-256-GCM) y nunca sale en una respuesta: solo se muestran
    // los ultimos 4 digitos. El CVV no tiene columna mapeada porque jamas debe almacenarse.
    @JsonIgnore
    @Convert(converter = ConvertidorPan.class)
    @Column(name = "numero_tarjeta", length = 512)
    private String numeroTarjeta;

    // Para mostrar "**** **** **** 1111" sin descifrar el PAN
    @JsonIgnore
    @Column(name = "ultimos4", length = 4)
    private String ultimos4;

    // Indice ciego (HMAC-SHA-256 del PAN): permite buscar un pago por tarjeta sin guardar el PAN en claro
    @JsonIgnore
    @Column(name = "numero_tarjeta_hash", length = 64)
    private String numeroTarjetaHash;

    @JsonIgnore
    @Convert(converter = ConvertidorDatoPersonal.class)
    @Column(name = "fecha_vencimiento", length = 255)
    private String fechaVencimiento;

    @Column(name = "monto", nullable = false)
    private BigDecimal monto = BigDecimal.ZERO;

    @Column(name = "estado", nullable = false)
    private String estado = "APROBADO";

    @Column(name = "referencia")
    private String referencia;

    @Column(name = "procesado_en")
    private LocalDateTime procesadoEn = LocalDateTime.now();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getVentaId() {
        return ventaId;
    }

    public void setVentaId(Long ventaId) {
        this.ventaId = ventaId;
    }

    public String getMetodo() {
        return metodo;
    }

    public void setMetodo(String metodo) {
        this.metodo = metodo;
    }

    public String getTitular() {
        return titular;
    }

    public void setTitular(String titular) {
        this.titular = titular;
    }

    public String getNumeroTarjeta() {
        return numeroTarjeta;
    }

    public void setNumeroTarjeta(String numeroTarjeta) {
        this.numeroTarjeta = numeroTarjeta;
    }

    public String getUltimos4() {
        return ultimos4;
    }

    public void setUltimos4(String ultimos4) {
        this.ultimos4 = ultimos4;
    }

    public String getNumeroTarjetaHash() {
        return numeroTarjetaHash;
    }

    public void setNumeroTarjetaHash(String numeroTarjetaHash) {
        this.numeroTarjetaHash = numeroTarjetaHash;
    }

    /** Lo unico de la tarjeta que sale en el JSON: "**** **** **** 1111". */
    @JsonProperty("tarjeta")
    public String getTarjetaEnmascarada() {
        return Enmascarador.tarjeta(ultimos4);
    }

    public String getFechaVencimiento() {
        return fechaVencimiento;
    }

    public void setFechaVencimiento(String fechaVencimiento) {
        this.fechaVencimiento = fechaVencimiento;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public void setMonto(BigDecimal monto) {
        this.monto = monto;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public String getReferencia() {
        return referencia;
    }

    public void setReferencia(String referencia) {
        this.referencia = referencia;
    }

    public LocalDateTime getProcesadoEn() {
        return procesadoEn;
    }

    public void setProcesadoEn(LocalDateTime procesadoEn) {
        this.procesadoEn = procesadoEn;
    }
}
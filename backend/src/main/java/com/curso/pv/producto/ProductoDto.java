package com.curso.pv.producto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Mass Assignment: campos que el cliente puede decidir (ADR-008). Validacion de esquema (ADR-009):
 * precio, costo, stock y stock minimo son obligatorios para que un campo omitido no reinicie el
 * valor a 0 en silencio al editar. Los limites coinciden con las columnas de init.sql.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProductoDto(
        @NotBlank(message = "es obligatorio")
        @Size(max = 40, message = "maximo 40 caracteres")
        @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "solo letras, numeros, punto, guion y guion bajo")
        String sku,

        @NotBlank(message = "es obligatorio")
        @Size(max = 150, message = "maximo 150 caracteres")
        String nombre,

        @Size(max = 2000, message = "maximo 2000 caracteres")
        String descripcion,

        @NotNull(message = "es obligatorio")
        @DecimalMin(value = "0.00", message = "no puede ser negativo")
        @Digits(integer = 8, fraction = 2, message = "maximo 8 enteros y 2 decimales")
        BigDecimal precio,

        @NotNull(message = "es obligatorio")
        @DecimalMin(value = "0.00", message = "no puede ser negativo")
        @Digits(integer = 8, fraction = 2, message = "maximo 8 enteros y 2 decimales")
        BigDecimal costo,

        @NotNull(message = "es obligatorio")
        @Min(value = 0, message = "no puede ser negativo")
        @Max(value = 1_000_000, message = "maximo 1000000")
        Integer stock,

        @NotNull(message = "es obligatorio")
        @Min(value = 0, message = "no puede ser negativo")
        @Max(value = 1_000_000, message = "maximo 1000000")
        Integer stockMinimo,

        @Positive(message = "debe ser un id valido")
        Long categoriaId,

        Boolean activo) {

    public Producto aEntidad() {
        Producto producto = new Producto();
        producto.setSku(sku);
        producto.setNombre(nombre);
        producto.setDescripcion(descripcion);
        if (precio != null) {
            producto.setPrecio(precio);
        }
        if (costo != null) {
            producto.setCosto(costo);
        }
        if (stock != null) {
            producto.setStock(stock);
        }
        if (stockMinimo != null) {
            producto.setStockMinimo(stockMinimo);
        }
        producto.setCategoriaId(categoriaId);
        if (activo != null) {
            producto.setActivo(activo);
        }
        return producto;
    }
}

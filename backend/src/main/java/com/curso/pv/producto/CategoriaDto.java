package com.curso.pv.producto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Mass Assignment (ADR-008) + validacion de esquema (ADR-009): limites de las columnas de la tabla. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CategoriaDto(
        @NotBlank(message = "es obligatorio")
        @Size(max = 80, message = "maximo 80 caracteres")
        String nombre,

        @Size(max = 255, message = "maximo 255 caracteres")
        String descripcion) {

    public Categoria aEntidad() {
        Categoria categoria = new Categoria();
        categoria.setNombre(nombre);
        categoria.setDescripcion(descripcion);
        return categoria;
    }
}

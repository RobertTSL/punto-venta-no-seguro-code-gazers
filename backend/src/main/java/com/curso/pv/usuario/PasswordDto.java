package com.curso.pv.usuario;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.curso.pv.common.LimitesBcrypt;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cuerpo de POST /api/usuarios/{id}/password. Ya no es un Map libre (ADR-009). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PasswordDto(
        @NotBlank(message = "es obligatoria")
        @Size(min = 8, max = 72, message = "debe tener entre 8 y 72 caracteres")
        String password) {


    /** BCrypt lee solo 72 bytes: mas largo que eso se truncaria en silencio (dos contrasenas distintas valdrian igual). */
    @JsonIgnore
    @AssertTrue(message = "la contrasena no puede pasar de 72 bytes")
    public boolean isPasswordDentroDe72Bytes() {
        return LimitesBcrypt.cabe(password);
    }

    @Override
    public String toString() {
        return "PasswordDto[***]";
    }
}

package com.curso.pv.auth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de POST /api/auth/login. Solo se exige que vengan y que no sean enormes: NO se impone una
 * longitud minima porque las cuentas existentes (p. ej. las sembradas) pueden tener contrasenas cortas;
 * la politica de contrasenas se aplica al crearlas, no al iniciar sesion.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LoginDto(
        @NotBlank(message = "es obligatorio")
        @Size(max = 50, message = "maximo 50 caracteres")
        String username,

        @NotBlank(message = "es obligatoria")
        @Size(max = 128, message = "maximo 128 caracteres")
        String password) {

    @Override
    public String toString() {
        return "LoginDto[username=" + username + "]";
    }
}

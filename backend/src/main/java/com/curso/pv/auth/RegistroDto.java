package com.curso.pv.auth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Email;
import com.curso.pv.common.LimitesBcrypt;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.HashMap;
import java.util.Map;

/**
 * Cuerpo de POST /api/auth/registro. No tiene campo "rol": el autoregistro siempre crea VENDEDOR
 * (ADR-001) y cualquier "rol" enviado se ignora (ADR-008).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RegistroDto(
        @NotBlank(message = "es obligatorio")
        @Size(min = 3, max = 50, message = "debe tener entre 3 y 50 caracteres")
        @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "solo letras, numeros, punto, guion y guion bajo")
        String username,

        @NotBlank(message = "es obligatoria")
        @Size(min = 8, max = 72, message = "debe tener entre 8 y 72 caracteres")
        String password,

        @Size(max = 100, message = "maximo 100 caracteres")
        String nombre,

        @Email(message = "no es un correo valido")
        @Size(max = 120, message = "maximo 120 caracteres")
        String email) {

    /** BCrypt lee solo 72 bytes: mas largo que eso se truncaria en silencio (dos contrasenas distintas valdrian igual). */
    @JsonIgnore
    @AssertTrue(message = "la contrasena no puede pasar de 72 bytes")
    public boolean isPasswordDentroDe72Bytes() {
        return LimitesBcrypt.cabe(password);
    }

    /** AuthServicio.registrar sigue recibiendo un Map; aqui ya llega validado y sin campos extra. */
    public Map<String, String> aMapa() {
        Map<String, String> datos = new HashMap<>();
        datos.put("username", username);
        datos.put("password", password);
        if (nombre != null) {
            datos.put("nombre", nombre);
        }
        if (email != null) {
            datos.put("email", email);
        }
        return datos;
    }

    @Override
    public String toString() {
        return "RegistroDto[username=" + username + "]";
    }
}

package com.curso.pv.usuario;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.curso.pv.common.LimitesBcrypt;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Mass Assignment: lo unico que el cliente puede mandar al crear/editar un usuario (ADR-008).
 * Validacion de esquema: formato, longitud y lista cerrada de roles (ADR-009).
 *
 * La contrasena es opcional aqui porque al EDITAR vacia significa "no cambiarla"; al crear el
 * servicio exige que venga. Si viene, 8 a 72 caracteres (72 es el limite de BCrypt).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UsuarioDto(
        @NotBlank(message = "es obligatorio")
        @Size(min = 3, max = 50, message = "debe tener entre 3 y 50 caracteres")
        @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "solo letras, numeros, punto, guion y guion bajo")
        String username,

        @Pattern(regexp = "^((?!\\s+$).{8,72})?$", message = "debe tener entre 8 y 72 caracteres y no ser solo espacios")
        String password,

        @NotBlank(message = "es obligatorio")
        @Size(max = 100, message = "maximo 100 caracteres")
        String nombre,

        @Email(message = "no es un correo valido")
        @Size(max = 120, message = "maximo 120 caracteres")
        String email,

        @Pattern(regexp = "^(ADMIN|VENDEDOR)$", message = "debe ser ADMIN o VENDEDOR")
        String rol,

        Boolean activo) {

    /** BCrypt lee solo 72 bytes: mas largo que eso se truncaria en silencio (dos contrasenas distintas valdrian igual). */
    @JsonIgnore
    @AssertTrue(message = "la contrasena no puede pasar de 72 bytes")
    public boolean isPasswordDentroDe72Bytes() {
        return LimitesBcrypt.cabe(password);
    }

    /** Entidad NUEVA (id nulo): un "id" enviado por el cliente nunca puede pisar a otro usuario. */
    public Usuario aEntidad() {
        Usuario usuario = new Usuario();
        usuario.setUsername(username);
        usuario.setPassword(password);
        usuario.setNombre(nombre);
        usuario.setEmail(email);
        if (rol != null) {
            usuario.setRol(rol);
        }
        if (activo != null) {
            usuario.setActivo(activo);
        }
        return usuario;
    }

    // La contrasena nunca debe terminar en un log por un toString()
    @Override
    public String toString() {
        return "UsuarioDto[username=" + username + ", rol=" + rol + ", activo=" + activo + "]";
    }
}

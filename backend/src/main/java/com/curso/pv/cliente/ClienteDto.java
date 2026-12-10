package com.curso.pv.cliente;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Mass Assignment (ADR-008): solo los datos del cliente. Validacion de esquema (ADR-009): los
 * limites de documento y nombre son los de la tabla; email, telefono y direccion se cifran en
 * reposo, asi que se acota el texto plano para que el cifrado quepa en su columna.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ClienteDto(
        @NotBlank(message = "es obligatorio")
        @Size(max = 20, message = "maximo 20 caracteres")
        @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "solo letras, numeros, punto, guion y guion bajo")
        String documento,

        @NotBlank(message = "es obligatorio")
        @Size(max = 120, message = "maximo 120 caracteres")
        String nombre,

        @Email(message = "no es un correo valido")
        @Size(max = 120, message = "maximo 120 caracteres")
        String email,

        @Pattern(regexp = "^[0-9+() -]{0,20}$", message = "solo digitos, espacios, +, ( ), -  (maximo 20)")
        String telefono,

        @Size(max = 200, message = "maximo 200 caracteres")
        String direccion,

        Boolean activo) {

    public Cliente aEntidad() {
        Cliente cliente = new Cliente();
        cliente.setDocumento(documento);
        cliente.setNombre(nombre);
        cliente.setEmail(email);
        cliente.setTelefono(telefono);
        cliente.setDireccion(direccion);
        if (activo != null) {
            cliente.setActivo(activo);
        }
        return cliente;
    }
}

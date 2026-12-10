package com.curso.pv.usuario;

import com.curso.pv.common.SoloAdmin;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.parameters.P;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/usuarios")
// RBAC (ADR-010): administrar usuarios es solo de ADMIN; la unica excepcion es cambiar la propia contrasena
@SoloAdmin
public class UsuarioControlador {

    private final UsuarioServicio servicio;

    public UsuarioControlador(UsuarioServicio servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<Usuario> listar() {
        return servicio.listar();
    }

    @GetMapping("/buscar")
    public List<?> buscar(@RequestParam @Size(max = 100, message = "maximo 100 caracteres") String texto) {
        // VULNERABILIDAD (SQLi): el texto se concatena en la consulta
        return servicio.buscar(texto);
    }

    @GetMapping("/{id}")
    public Usuario obtener(@PathVariable @Positive Long id) {
        // VULNERABILIDAD: cualquier id es valido, no se comprueba pertenencia
        return servicio.obtener(id);
    }

    @PostMapping
    public Usuario crear(@Valid @RequestBody UsuarioDto cuerpo) {
        // Mass Assignment: el cuerpo es un DTO; la entidad se arma en el servidor
        return servicio.crear(cuerpo.aEntidad());
    }

    @PutMapping("/{id}")
    public Usuario actualizar(@PathVariable @Positive Long id, @Valid @RequestBody UsuarioDto cuerpo) {
        return servicio.actualizar(id, cuerpo.aEntidad());
    }

    @DeleteMapping("/{id}")
    public void eliminar(@PathVariable @Positive Long id) {
        servicio.eliminar(id);
    }

    @PostMapping("/{id}/password")
    @PreAuthorize("hasAuthority('ROL_ADMIN') or @autorizacion.adminOPropio(#id)")   // reemplaza a @SoloAdmin de la clase
    public void cambiarPassword(@P("id") @PathVariable @Positive Long id, @Valid @RequestBody PasswordDto cuerpo) {
        // La contrasena viaja en el CUERPO (no en la URL, que queda en access logs e historial)
        // y se valida (8 a 72 caracteres) antes de llegar al servicio
        servicio.cambiarPassword(id, cuerpo.password());
    }
}
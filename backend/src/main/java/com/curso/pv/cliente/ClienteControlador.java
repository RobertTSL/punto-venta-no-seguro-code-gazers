package com.curso.pv.cliente;

import com.curso.pv.common.SoloAdmin;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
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

@RestController
@RequestMapping("/api/clientes")
public class ClienteControlador {

    private final ClienteServicio servicio;

    public ClienteControlador(ClienteServicio servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<Cliente> listar() {
        return servicio.listar();
    }

    @GetMapping("/buscar")
    public List<?> buscar(@RequestParam @Size(max = 100, message = "maximo 100 caracteres") String texto) {
        // VULNERABILIDAD (SQLi): no se sanea el parametro
        return servicio.buscar(texto);
    }

    @GetMapping("/{id}")
    public Cliente obtener(@PathVariable @Positive Long id) {
        return servicio.obtener(id);
    }

    @PostMapping
    public Cliente crear(@Valid @RequestBody ClienteDto cliente) {
        return servicio.crear(cliente.aEntidad());
    }

    @PutMapping("/{id}")
    public Cliente actualizar(@PathVariable @Positive Long id, @Valid @RequestBody ClienteDto cliente) {
        return servicio.actualizar(id, cliente.aEntidad());
    }

    @SoloAdmin
    @DeleteMapping("/{id}")
    public void eliminar(@PathVariable @Positive Long id) {
        servicio.eliminar(id);
    }
}
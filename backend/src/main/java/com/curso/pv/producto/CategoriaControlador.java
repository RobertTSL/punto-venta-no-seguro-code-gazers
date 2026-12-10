package com.curso.pv.producto;

import com.curso.pv.common.SoloAdmin;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/categorias")
public class CategoriaControlador {

    private final ProductoServicio servicio;

    public CategoriaControlador(ProductoServicio servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<Categoria> listar() {
        return servicio.listarCategorias();
    }

    @GetMapping("/buscar")
    public List<?> buscar(@RequestParam @Size(max = 100, message = "maximo 100 caracteres") String texto) {
        // VULNERABILIDAD (SQLi)
        return servicio.buscarCategorias(texto);
    }

    @GetMapping("/{id}")
    public Categoria obtener(@PathVariable @Positive Long id) {
        return servicio.listarCategorias().stream()
                .filter(c -> c.getId().equals(id))
                .findFirst()
                .orElse(null);
    }

    @SoloAdmin
    @PostMapping
    public Categoria crear(@Valid @RequestBody CategoriaDto categoria) {
        return servicio.crearCategoria(categoria.aEntidad());
    }

    // RBAC: solo ADMIN. Pendiente (no es de acceso): este metodo aun no elimina nada
    @SoloAdmin
    @DeleteMapping("/{id}")
    public void eliminar(@PathVariable @Positive Long id) {
    }
}
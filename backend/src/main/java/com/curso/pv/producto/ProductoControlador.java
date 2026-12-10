package com.curso.pv.producto;

import com.curso.pv.common.SoloAdmin;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/productos")
public class ProductoControlador {

    private final ProductoServicio servicio;

    public ProductoControlador(ProductoServicio servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<Producto> listar() {
        return servicio.listar();
    }

    // VULNERABILIDAD (SQLi + XSS reflejado): el texto de busqueda se usa tal cual
    @GetMapping("/buscar")
    public List<?> buscar(@RequestParam @Size(max = 100, message = "maximo 100 caracteres") String texto) {
        return servicio.buscar(texto);
    }

    @GetMapping("/rango")
    public List<?> porRango(@RequestParam @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal minimo,
                            @RequestParam @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal maximo) {
        if (minimo.compareTo(maximo) > 0) {
            throw new IllegalArgumentException("Rango invalido");
        }
        // Ya son numeros validados: al servicio solo llegan digitos y un punto
        return servicio.buscarPorRango(minimo.toPlainString(), maximo.toPlainString());
    }

    @GetMapping("/stock-bajo")
    public List<Producto> stockBajo() {
        return servicio.stockBajo();
    }

    @GetMapping("/{id}")
    public Producto obtener(@PathVariable @Positive Long id) {
        return servicio.obtener(id);
    }

    @SoloAdmin
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Producto crear(@Valid @RequestPart("producto") ProductoDto producto,
                          @RequestPart(value = "imagen", required = false) MultipartFile imagen) {
        // Mass Assignment: id e imagenPath nunca vienen del cliente
        return servicio.crear(producto.aEntidad(), imagen);
    }

    @SoloAdmin
    @PutMapping("/{id}")
    public Producto actualizar(@PathVariable @Positive Long id, @Valid @RequestBody ProductoDto producto) {
        return servicio.actualizar(id, producto.aEntidad());
    }

    @SoloAdmin
    @DeleteMapping("/{id}")
    public void eliminar(@PathVariable @Positive Long id) {
        servicio.eliminar(id);
    }
}
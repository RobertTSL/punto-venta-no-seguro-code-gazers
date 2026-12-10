package com.curso.pv.config;

import com.curso.pv.cifrado.Enmascarador;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ConfiguracionControlador {

    private final ConfiguracionRepositorio repositorio;
    private final ConfiguracionConsultasInseguras consultas;

    public ConfiguracionControlador(ConfiguracionRepositorio repositorio,
                                    ConfiguracionConsultasInseguras consultas) {
        this.repositorio = repositorio;
        this.consultas = consultas;
    }

    /** Vista segura de una fila: el valor de claves/secretos/contrasenas sale enmascarado. */
    private static Map<String, Object> vista(Configuracion c) {
        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("id", c.getId());
        fila.put("clave", c.getClave());
        fila.put("valor", Enmascarador.esClaveSensible(c.getClave()) ? Enmascarador.OCULTO : c.getValor());
        fila.put("categoria", c.getCategoria());
        fila.put("actualizadoEn", c.getActualizadoEn());
        return fila;
    }

    // Solo ADMIN (ver SecurityConfig). Aun asi, los secretos NUNCA salen del servidor.
    @GetMapping("/configuracion")
    public List<Map<String, Object>> listar() {
        List<Map<String, Object>> filas = new ArrayList<>();
        for (Configuracion c : repositorio.findAll()) {
            filas.add(vista(c));
        }
        return filas;
    }

    // VULNERABILIDAD (SQLi, otra familia): el filtro se concatena en la consulta nativa.
    // Lo que SI se corrige aqui: el resultado sale enmascarado.
    @GetMapping("/configuracion/categoria/{categoria}")
    public List<Map<String, Object>> porCategoria(@PathVariable String categoria) {
        List<Map<String, Object>> filas = new ArrayList<>();
        for (Object fila : consultas.porCategoria(categoria)) {
            if (fila instanceof Configuracion c) {
                filas.add(vista(c));
            }
        }
        return filas;
    }

    // Diagnostico minimo: ya no devuelve variables de entorno, la cadena de conexion con su
    // usuario y contrasena, rutas del servidor ni la configuracion secreta.
    @GetMapping("/diagnostico")
    public Map<String, Object> diagnostico() {
        Map<String, Object> info = new HashMap<>();
        Map<String, Object> sistema = new HashMap<>();
        sistema.put("java.version", System.getProperty("java.version"));
        sistema.put("os.name", System.getProperty("os.name"));
        info.put("sistema", sistema);
        info.put("estado", "ok");
        return info;
    }
}

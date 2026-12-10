package com.curso.pv.cifrado;

import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityManagerFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Lleva a un estado seguro los datos que ya existian en la base ANTES de este endurecimiento
 * (el seed.sql y cualquier volumen de MySQL anterior). Corre una vez al arrancar, es
 * idempotente (volver a correrlo no cambia lo que ya esta protegido) y NO registra valores,
 * solo cantidades.
 *
 *  1. Contrasenas en texto plano  -> hash BCrypt.
 *  2. PAN, titular y vencimiento, datos personales de clientes y secretos de configuracion
 *     -> AES-256-GCM, mas ultimos 4 digitos e indice ciego del PAN para poder buscar.
 *  3. CVV -> se borra (nunca debe almacenarse, ni cifrado).
 *  4. Auditoria historica -> se redactan contrasenas, tarjetas y secretos.
 *
 * Depende de EntityManagerFactory para ejecutarse DESPUES de que Hibernate cree las columnas nuevas.
 */
@Component
public class MigradorDatosSensibles {

    private static final Logger log = LoggerFactory.getLogger(MigradorDatosSensibles.class);

    private static final Pattern BCRYPT = Pattern.compile("^\\$2[aby]\\$\\d{2}\\$.{53}$");

    private final JdbcTemplate jdbc;
    private final ServicioCifrado cifrado;
    private final PasswordEncoder codificador;

    public MigradorDatosSensibles(JdbcTemplate jdbc,
                                  ServicioCifrado cifrado,
                                  PasswordEncoder codificador,
                                  EntityManagerFactory esquemaListo) {
        this.jdbc = jdbc;
        this.cifrado = cifrado;
        this.codificador = codificador;
    }

    @PostConstruct
    public void migrar() {
        // El texto cifrado es mas largo que el dato original: se ensanchan las columnas.
        asegurarLongitud("pagos", "numero_tarjeta", 512);
        asegurarLongitud("pagos", "titular", 512);
        asegurarLongitud("pagos", "fecha_vencimiento", 255);
        asegurarLongitud("clientes", "email", 512);
        asegurarLongitud("clientes", "telefono", 512);
        asegurarLongitud("clientes", "direccion", 1024);

        int contrasenas = hashearContrasenas();
        int pagos = protegerPagos();
        int clientes = cifrarColumnas("clientes", "id", ContextosCifrado.DATO_PERSONAL, "email", "telefono", "direccion");
        int config = cifrarColumnas("configuracion", "id", ContextosCifrado.SECRETO, "valor");
        int cvv = jdbc.update("UPDATE pagos SET cvv = NULL WHERE cvv IS NOT NULL");
        int auditoria = redactarAuditoria();

        if (contrasenas + pagos + clientes + config + cvv + auditoria > 0) {
            log.info("Migracion de datos sensibles: contrasenas hasheadas={}, pagos protegidos={}, "
                            + "clientes cifrados={}, configuracion cifrada={}, CVV eliminados={}, auditoria redactada={}",
                    contrasenas, pagos, clientes, config, cvv, auditoria);
        }
    }

    private void asegurarLongitud(String tabla, String columna, int longitud) {
        Long actual = jdbc.queryForObject(
                "SELECT CHARACTER_MAXIMUM_LENGTH FROM information_schema.COLUMNS "
                        + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?",
                Long.class, tabla, columna);
        if (actual != null && actual < longitud) {
            // Nombres fijos del codigo (no vienen del usuario).
            jdbc.execute("ALTER TABLE " + tabla + " MODIFY " + columna + " VARCHAR(" + longitud + ") NULL");
        }
    }

    private int hashearContrasenas() {
        int cambiados = 0;
        List<Map<String, Object>> filas = jdbc.queryForList("SELECT id, password FROM usuarios");
        for (Map<String, Object> fila : filas) {
            String actual = (String) fila.get("password");
            if (actual == null || !BCRYPT.matcher(actual).matches()) {
                jdbc.update("UPDATE usuarios SET password = ? WHERE id = ?",
                        codificador.encode(actual == null ? "" : actual), fila.get("id"));
                cambiados++;
            }
        }
        return cambiados;
    }

    private int protegerPagos() {
        int cambiados = 0;
        List<Map<String, Object>> filas = jdbc.queryForList(
                "SELECT id, numero_tarjeta, titular, fecha_vencimiento, ultimos4, numero_tarjeta_hash FROM pagos");
        for (Map<String, Object> fila : filas) {
            Object id = fila.get("id");
            String pan = (String) fila.get("numero_tarjeta");
            String titular = (String) fila.get("titular");
            String vencimiento = (String) fila.get("fecha_vencimiento");
            boolean cambio = false;

            if (pan != null && !pan.isBlank()) {
                String plano = cifrado.descifrar(ContextosCifrado.PAN, pan);
                String digitos = Enmascarador.soloDigitos(plano);
                String ultimos4 = Enmascarador.ultimos4(digitos);
                String indice = cifrado.indiceCiego(digitos);
                String nuevoPan = ServicioCifrado.esCifrado(pan) ? pan : cifrado.cifrar(ContextosCifrado.PAN, plano);
                if (!nuevoPan.equals(pan) || !java.util.Objects.equals(ultimos4, fila.get("ultimos4"))
                        || !java.util.Objects.equals(indice, fila.get("numero_tarjeta_hash"))) {
                    jdbc.update("UPDATE pagos SET numero_tarjeta = ?, ultimos4 = ?, numero_tarjeta_hash = ? WHERE id = ?",
                            nuevoPan, ultimos4, indice, id);
                    cambio = true;
                }
            }
            if (titular != null && !ServicioCifrado.esCifrado(titular)) {
                jdbc.update("UPDATE pagos SET titular = ? WHERE id = ?",
                        cifrado.cifrar(ContextosCifrado.DATO_PERSONAL, titular), id);
                cambio = true;
            }
            if (vencimiento != null && !ServicioCifrado.esCifrado(vencimiento)) {
                jdbc.update("UPDATE pagos SET fecha_vencimiento = ? WHERE id = ?",
                        cifrado.cifrar(ContextosCifrado.DATO_PERSONAL, vencimiento), id);
                cambio = true;
            }
            if (cambio) {
                cambiados++;
            }
        }
        return cambiados;
    }

    /** Cifra las columnas indicadas de una tabla (nombres fijos del codigo). Devuelve filas modificadas. */
    private int cifrarColumnas(String tabla, String columnaId, String contexto, String... columnas) {
        int cambiadas = 0;
        List<Map<String, Object>> filas = jdbc.queryForList(
                "SELECT " + columnaId + ", " + String.join(", ", columnas) + " FROM " + tabla);
        for (Map<String, Object> fila : filas) {
            boolean cambio = false;
            for (String columna : columnas) {
                String valor = (String) fila.get(columna);
                if (valor != null && !ServicioCifrado.esCifrado(valor)) {
                    jdbc.update("UPDATE " + tabla + " SET " + columna + " = ? WHERE " + columnaId + " = ?",
                            cifrado.cifrar(contexto, valor), fila.get(columnaId));
                    cambio = true;
                }
            }
            if (cambio) {
                cambiadas++;
            }
        }
        return cambiadas;
    }

    private int redactarAuditoria() {
        int cambiadas = 0;
        List<Map<String, Object>> filas = jdbc.queryForList(
                "SELECT id, detalles FROM auditoria WHERE detalles IS NOT NULL AND LOWER(detalles) REGEXP "
                        + "'password|passwd|contrasena|secret|token|api[_.-]?key|cvv|cvc|numero[_-]?tarjeta|credencial'");
        for (Map<String, Object> fila : filas) {
            String original = (String) fila.get("detalles");
            String limpio = Enmascarador.redactarTexto(original);
            if (!limpio.equals(original)) {
                jdbc.update("UPDATE auditoria SET detalles = ? WHERE id = ?", limpio, fila.get("id"));
                cambiadas++;
            }
        }
        return cambiadas;
    }
}

package com.curso.pv.cifrado;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimizacion de datos al SALIR del sistema (respuestas, logs, auditoria):
 * enmascara el numero de tarjeta y redacta cualquier campo con nombre de secreto.
 */
public final class Enmascarador {

    public static final String OCULTO = "********";
    public static final String REDACTADO = "[REDACTADO]";

    private static final String[] CLAVES_SENSIBLES = {
            "password", "passwd", "contrasena", "secret", "token", "apikey", "api-key", "api_key", "api.key",
            "cvv", "cvc", "numerotarjeta", "numero_tarjeta", "credencial", "authorization", "private"
    };

    private static final Pattern PAR_SENSIBLE = Pattern.compile(
            "(?i)(\"?)(password|passwd|contrasena|secret|token|api[_.-]?key|cvv|cvc|numero[_-]?tarjeta|credenciales?)(\"?)"
                    + "(\\s*[:=]\\s*)(\"[^\"]*\"|[^,}\\s]+)");

    private Enmascarador() {
    }

    public static String soloDigitos(String valor) {
        return valor == null ? null : valor.replaceAll("\\D", "");
    }

    /** Ultimos 4 digitos de un numero de tarjeta, o null si no hay suficientes. */
    public static String ultimos4(String pan) {
        String digitos = soloDigitos(pan);
        return digitos != null && digitos.length() >= 4 ? digitos.substring(digitos.length() - 4) : null;
    }

    /** "**** **** **** 1111" a partir de los ultimos 4 digitos. */
    public static String tarjeta(String ultimos4) {
        return ultimos4 == null || ultimos4.isBlank() ? null : "**** **** **** " + ultimos4;
    }

    /** Muestra solo el final de un secreto: "****b4c". Nunca revela mas de 4 caracteres. */
    public static String parcial(String secreto) {
        if (secreto == null || secreto.length() <= 8) {
            return OCULTO;
        }
        return "****" + secreto.substring(secreto.length() - 4);
    }

    public static boolean esClaveSensible(String clave) {
        if (clave == null) {
            return false;
        }
        String minuscula = clave.toLowerCase();
        for (String sensible : CLAVES_SENSIBLES) {
            if (minuscula.contains(sensible)) {
                return true;
            }
        }
        // "...key" al final del nombre: pasarela.api.key, clave.key
        return minuscula.endsWith("key");
    }

    /** Copia profunda de mapas/listas con los valores de claves sensibles reemplazados. */
    public static Object redactar(Object dato) {
        if (dato instanceof Map<?, ?> mapa) {
            Map<Object, Object> copia = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : mapa.entrySet()) {
                boolean sensible = e.getKey() != null && esClaveSensible(String.valueOf(e.getKey()));
                copia.put(e.getKey(), sensible ? REDACTADO : redactar(e.getValue()));
            }
            return copia;
        }
        if (dato instanceof Iterable<?> coleccion) {
            List<Object> copia = new ArrayList<>();
            for (Object elemento : coleccion) {
                copia.add(redactar(elemento));
            }
            return copia;
        }
        return dato;
    }

    /** Para texto ya armado (JSON o Map.toString()): "password":"x" / password=x -> [REDACTADO]. */
    public static String redactarTexto(String texto) {
        if (texto == null) {
            return null;
        }
        Matcher m = PAR_SENSIBLE.matcher(texto);
        StringBuilder salida = new StringBuilder();
        while (m.find()) {
            boolean entreComillas = m.group(5).startsWith("\"");
            String valor = entreComillas ? "\"" + REDACTADO + "\"" : REDACTADO;
            m.appendReplacement(salida, Matcher.quoteReplacement(m.group(1) + m.group(2) + m.group(3) + m.group(4) + valor));
        }
        m.appendTail(salida);
        return salida.toString();
    }
}

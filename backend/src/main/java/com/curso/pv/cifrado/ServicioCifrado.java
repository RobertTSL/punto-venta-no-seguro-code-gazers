package com.curso.pv.cifrado;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Cifrado de datos en reposo (AES-256-GCM) e indice ciego (HMAC-SHA-256).
 *
 * Diseno:
 *  - La clave maestra (32 bytes en Base64) NUNCA vive en el codigo ni en la base de datos:
 *    llega por la variable de entorno APP_CRYPTO_KEY. Si falta, la aplicacion no arranca.
 *  - De la clave maestra se derivan dos subclaves independientes (una para cifrar y otra
 *    para el indice ciego), asi que una nunca se usa en el trabajo de la otra.
 *  - Cada valor se cifra con un IV aleatorio de 12 bytes (nunca se repite) y GCM agrega una
 *    etiqueta de autenticacion: si alguien altera el dato en la BD, descifrar FALLA.
 *  - El "contexto" (por ejemplo "pagos.numero_tarjeta") va como dato autenticado adicional (AAD):
 *    un texto cifrado copiado de una columna a otra deja de descifrar.
 *  - Formato almacenado: "enc:v1:" + Base64(IV || texto cifrado || etiqueta).
 *    El prefijo con version permite rotar el algoritmo/clave mas adelante.
 */
@Component
public class ServicioCifrado {

    public static final String PREFIJO = "enc:v1:";

    private static final int IV_BYTES = 12;
    private static final int ETIQUETA_BITS = 128;
    private static final int ETIQUETA_BYTES = ETIQUETA_BITS / 8;

    private final SecretKey claveAes;
    private final SecretKey claveIndice;
    private final SecureRandom azar = new SecureRandom();

    public ServicioCifrado(@Value("${app.crypto.key:}") String claveMaestraBase64) {
        byte[] maestra = decodificar(claveMaestraBase64);
        this.claveAes = new SecretKeySpec(derivar(maestra, "pv/aes-gcm/v1"), "AES");
        this.claveIndice = new SecretKeySpec(derivar(maestra, "pv/blind-index/v1"), "HmacSHA256");
    }

    private static byte[] decodificar(String base64) {
        if (base64 == null || base64.isBlank()) {
            throw new IllegalStateException(
                    "Falta la clave de cifrado (APP_CRYPTO_KEY). Genera una con: openssl rand -base64 32");
        }
        byte[] clave;
        try {
            clave = Base64.getDecoder().decode(base64.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("APP_CRYPTO_KEY no es Base64 valido");
        }
        if (clave.length != 32) {
            throw new IllegalStateException("APP_CRYPTO_KEY debe ser de 32 bytes (256 bits) en Base64");
        }
        return clave;
    }

    private static byte[] derivar(byte[] maestra, String etiqueta) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(maestra, "HmacSHA256"));
            return mac.doFinal(etiqueta.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo derivar la subclave", e);
        }
    }

    public static boolean esCifrado(String valor) {
        return valor != null && valor.startsWith(PREFIJO);
    }

    /** Cifra siempre (incluso si el texto "parece" cifrado): null se queda null. */
    public String cifrar(String contexto, String plano) {
        if (plano == null) {
            return null;
        }
        try {
            byte[] iv = new byte[IV_BYTES];
            azar.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, claveAes, new GCMParameterSpec(ETIQUETA_BITS, iv));
            cipher.updateAAD(contexto.getBytes(StandardCharsets.UTF_8));
            byte[] cifrado = cipher.doFinal(plano.getBytes(StandardCharsets.UTF_8));

            byte[] salida = new byte[IV_BYTES + cifrado.length];
            System.arraycopy(iv, 0, salida, 0, IV_BYTES);
            System.arraycopy(cifrado, 0, salida, IV_BYTES, cifrado.length);
            return PREFIJO + Base64.getEncoder().encodeToString(salida);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo cifrar el dato", e);
        }
    }

    /**
     * Descifra. Un valor SIN prefijo se devuelve tal cual: es un dato anterior al cifrado
     * que MigradorDatosSensibles cifra al arrancar. Un valor CON prefijo que no verifica
     * (clave incorrecta, contexto distinto o dato alterado) lanza excepcion, sin revelar nada.
     */
    public String descifrar(String contexto, String valor) {
        if (valor == null || !valor.startsWith(PREFIJO)) {
            return valor;
        }
        try {
            byte[] todo = Base64.getDecoder().decode(valor.substring(PREFIJO.length()));
            if (todo.length < IV_BYTES + ETIQUETA_BYTES) {
                throw new IllegalStateException("Dato cifrado incompleto");
            }
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, claveAes, new GCMParameterSpec(ETIQUETA_BITS, todo, 0, IV_BYTES));
            cipher.updateAAD(contexto.getBytes(StandardCharsets.UTF_8));
            byte[] plano = cipher.doFinal(todo, IV_BYTES, todo.length - IV_BYTES);
            return new String(plano, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("No se pudo descifrar el dato (clave incorrecta o dato alterado)");
        }
    }

    /**
     * Indice ciego: HMAC-SHA-256 determinista para poder BUSCAR por un dato cifrado
     * (por ejemplo el numero de tarjeta) sin guardarlo en claro. Sin la clave no se puede
     * recalcular ni probar candidatos, a diferencia de un SHA-256 simple.
     */
    public String indiceCiego(String valor) {
        if (valor == null) {
            return null;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(claveIndice);
            return HexFormat.of().formatHex(mac.doFinal(valor.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo calcular el indice", e);
        }
    }
}

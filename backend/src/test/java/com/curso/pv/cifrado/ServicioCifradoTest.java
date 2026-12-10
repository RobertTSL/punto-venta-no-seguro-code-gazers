package com.curso.pv.cifrado;

import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Familia: Cryptographic Failures / cifrado en reposo (AES-256-GCM + indice ciego). */
class ServicioCifradoTest {

    private static String claveNueva() {
        byte[] k = new byte[32];
        new SecureRandom().nextBytes(k);
        return Base64.getEncoder().encodeToString(k);
    }

    private final ServicioCifrado cifrado = new ServicioCifrado(claveNueva());

    @Test
    void elTextoCifradoNoContieneElDatoOriginal() {
        String c = cifrado.cifrar(ContextosCifrado.PAN, "4111111111111111");
        assertTrue(c.startsWith(ServicioCifrado.PREFIJO));
        assertFalse(c.contains("4111"));
    }

    @Test
    void cifrarDosVecesDaResultadosDistintos_IvAleatorio() {
        assertNotEquals(cifrado.cifrar(ContextosCifrado.PAN, "x"), cifrado.cifrar(ContextosCifrado.PAN, "x"));
    }

    @Test
    void idaYVuelta() {
        String c = cifrado.cifrar(ContextosCifrado.DATO_PERSONAL, "maria@correo.com");
        assertEquals("maria@correo.com", cifrado.descifrar(ContextosCifrado.DATO_PERSONAL, c));
    }

    @Test
    void unTextoCifradoCopiadoAOtraColumnaNoDescifra_Aad() {
        String c = cifrado.cifrar(ContextosCifrado.PAN, "4111111111111111");
        assertThrows(IllegalStateException.class, () -> cifrado.descifrar(ContextosCifrado.SECRETO, c));
    }

    @Test
    void unDatoAlteradoEnLaBdNoDescifra_Integridad() {
        String c = cifrado.cifrar(ContextosCifrado.PAN, "4111111111111111");
        char[] letras = c.toCharArray();
        int i = letras.length - 6;
        letras[i] = letras[i] == 'A' ? 'B' : 'A';
        assertThrows(IllegalStateException.class,
                () -> cifrado.descifrar(ContextosCifrado.PAN, new String(letras)));
    }

    @Test
    void otraClaveNoPuedeDescifrar() {
        String c = cifrado.cifrar(ContextosCifrado.PAN, "4111111111111111");
        ServicioCifrado otro = new ServicioCifrado(claveNueva());
        assertThrows(IllegalStateException.class, () -> otro.descifrar(ContextosCifrado.PAN, c));
    }

    @Test
    void unValorSinPrefijoEsUnDatoAnteriorAlCifradoYSeDevuelveTalCual() {
        assertEquals("legado", cifrado.descifrar(ContextosCifrado.PAN, "legado"));
        assertNull(cifrado.cifrar(ContextosCifrado.PAN, null));
        assertNull(cifrado.descifrar(ContextosCifrado.PAN, null));
    }

    @Test
    void indiceCiegoEsEstablePeroDependeDeLaClave() {
        assertEquals(cifrado.indiceCiego("4111"), cifrado.indiceCiego("4111"));
        assertNotEquals(cifrado.indiceCiego("4111"), cifrado.indiceCiego("4112"));
        assertNotEquals(cifrado.indiceCiego("4111"), new ServicioCifrado(claveNueva()).indiceCiego("4111"));
    }

    @Test
    void sinClaveValidaLaAplicacionNoArranca() {
        assertThrows(IllegalStateException.class, () -> new ServicioCifrado(""));
        assertThrows(IllegalStateException.class, () -> new ServicioCifrado(null));
        assertThrows(IllegalStateException.class, () -> new ServicioCifrado("no-es-base64!!"));
        assertThrows(IllegalStateException.class,
                () -> new ServicioCifrado(Base64.getEncoder().encodeToString(new byte[16])));
    }

    @Test
    void elConvertidorJpaCifraAlEscribirYDescifraAlLeer() {
        ConvertidorPan convertidor = new ConvertidorPan(cifrado);
        String columna = convertidor.convertToDatabaseColumn("4111111111111111");
        assertTrue(ServicioCifrado.esCifrado(columna));
        assertEquals("4111111111111111", convertidor.convertToEntityAttribute(columna));
        assertNull(convertidor.convertToDatabaseColumn(null));
    }
}

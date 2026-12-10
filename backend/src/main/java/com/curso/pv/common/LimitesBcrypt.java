package com.curso.pv.common;

import java.nio.charset.StandardCharsets;

/** BCrypt solo usa los primeros 72 BYTES de la contrasena (no caracteres): un texto con acentos o emojis ocupa mas. */
public final class LimitesBcrypt {

    public static final int MAX_BYTES = 72;

    private LimitesBcrypt() { }

    /** true si no hay contrasena (campo opcional) o si cabe completa en los 72 bytes que BCrypt lee. */
    public static boolean cabe(String contrasena) {
        return contrasena == null || contrasena.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }
}

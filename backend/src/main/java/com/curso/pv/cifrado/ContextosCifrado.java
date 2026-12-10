package com.curso.pv.cifrado;

/** Contextos (AAD) de cada familia de datos cifrados. Cambiarlos hace ilegibles los datos ya guardados. */
public final class ContextosCifrado {
    public static final String PAN = "pagos.numero_tarjeta";
    public static final String DATO_PERSONAL = "dato_personal";
    public static final String SECRETO = "configuracion.valor";

    private ContextosCifrado() {
    }
}

package com.curso.pv.cifrado;

import jakarta.persistence.AttributeConverter;

/**
 * Base de los convertidores JPA: cifran al escribir en la BD y descifran al leer, de forma
 * transparente para el resto del codigo. Cada subclase fija su propio contexto (AAD).
 */
public abstract class ConvertidorCifrado implements AttributeConverter<String, String> {

    private final ServicioCifrado cifrado;
    private final String contexto;

    protected ConvertidorCifrado(ServicioCifrado cifrado, String contexto) {
        this.cifrado = cifrado;
        this.contexto = contexto;
    }

    @Override
    public String convertToDatabaseColumn(String atributo) {
        return cifrado.cifrar(contexto, atributo);
    }

    @Override
    public String convertToEntityAttribute(String columna) {
        return cifrado.descifrar(contexto, columna);
    }
}

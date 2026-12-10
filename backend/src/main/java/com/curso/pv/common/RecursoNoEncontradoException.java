package com.curso.pv.common;

/**
 * El objeto no existe O no pertenece al usuario de la sesion. Se usa la misma excepcion para
 * ambos casos a proposito: responder 403 al objeto ajeno y 404 al inexistente le diria al
 * atacante que ids existen (enumeracion). Ver ADR-007 (BOLA).
 */
public class RecursoNoEncontradoException extends RuntimeException {

    public RecursoNoEncontradoException() {
        super("Recurso no encontrado");
    }
}

package com.curso.pv.common;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * RBAC en el servidor (ADR-010): solo el rol ADMIN puede ejecutar el metodo (o todos los de la clase).
 * Un VENDEDOR recibe 403 aunque conozca la URL o la llame sin pasar por el frontend.
 * La autoridad es "ROL_ADMIN", la misma que usa SecurityConfig.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@PreAuthorize("hasAuthority('ROL_ADMIN')")
public @interface SoloAdmin {
}

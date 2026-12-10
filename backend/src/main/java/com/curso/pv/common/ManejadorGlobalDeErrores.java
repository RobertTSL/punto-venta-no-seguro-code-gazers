package com.curso.pv.common;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * El cliente recibe un mensaje generico y un codigo de referencia; el detalle (clase de la
 * excepcion, mensaje, stack trace) se queda en el log del servidor, donde lo puede buscar
 * el equipo con ese codigo. Antes se devolvia el stack trace completo (rutas, SQL, usuarios de BD).
 */
@RestControllerAdvice
public class ManejadorGlobalDeErrores {

    private static final Logger log = LoggerFactory.getLogger(ManejadorGlobalDeErrores.class);

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Map<String, Object>> noAutenticado(AuthenticationException excepcion) {
        return cuerpo(HttpStatus.UNAUTHORIZED, "Credenciales invalidas", null);
    }

    // BOLA: objeto inexistente u objeto de otro usuario -> mismo 404 generico (no revela que ids existen)
    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<Map<String, Object>> noEncontrado(RecursoNoEncontradoException excepcion) {
        return cuerpo(HttpStatus.NOT_FOUND, "Recurso no encontrado", null);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> sinPermiso(AccessDeniedException excepcion) {
        return cuerpo(HttpStatus.FORBIDDEN, "No tienes permiso para esta operacion", null);
    }

    // Mensajes escritos por nosotros para validar entradas (p. ej. "La contrasena es obligatoria")
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> solicitudInvalida(IllegalArgumentException excepcion) {
        return cuerpo(HttpStatus.BAD_REQUEST, "Solicitud invalida", null);
    }

    // ---- Validacion de esquema (ADR-009): entrada invalida = 400 con el CAMPO y un mensaje fijo ----
    // Nunca se devuelve ni se registra el valor rechazado (podria ser un PAN, una contrasena...).

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> cuerpoInvalido(MethodArgumentNotValidException excepcion) {
        Map<String, String> campos = new LinkedHashMap<>();
        for (FieldError error : excepcion.getBindingResult().getFieldErrors()) {
            campos.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        excepcion.getBindingResult().getGlobalErrors()
                .forEach(error -> campos.putIfAbsent(error.getObjectName(), error.getDefaultMessage()));
        log.warn("Validacion fallida, campos={}", campos.keySet());
        ResponseEntity<Map<String, Object>> base = cuerpo(HttpStatus.BAD_REQUEST, "Datos invalidos", null);
        base.getBody().put("campos", campos);
        return base;
    }

    // Restricciones en @RequestParam / @PathVariable (p. ej. cantidad del carrito)
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<Map<String, Object>> parametroInvalido(HandlerMethodValidationException excepcion) {
        // Si el metodo tiene restricciones en @PathVariable/@RequestParam, Spring valida tambien el
        // @Valid @RequestBody por esta via: se devuelven los campos (solo nombre + mensaje fijo, nunca el valor)
        Map<String, String> campos = new LinkedHashMap<>();
        excepcion.getParameterValidationResults().forEach(resultado -> {
            if (resultado instanceof ParameterErrors errores) {
                errores.getFieldErrors().forEach(e -> campos.putIfAbsent(e.getField(), e.getDefaultMessage()));
                errores.getGlobalErrors().forEach(e -> campos.putIfAbsent(e.getObjectName(), e.getDefaultMessage()));
            } else {
                String nombre = resultado.getMethodParameter().getParameterName();
                String clave = nombre != null ? nombre : "parametro";
                resultado.getResolvableErrors().forEach(e -> campos.putIfAbsent(clave, e.getDefaultMessage()));
            }
        });
        log.warn("Validacion de parametros fallida, campos={}", campos.keySet());
        ResponseEntity<Map<String, Object>> base = cuerpo(HttpStatus.BAD_REQUEST, "Datos invalidos", null);
        if (!campos.isEmpty()) {
            base.getBody().put("campos", campos);
        }
        return base;
    }

    // JSON mal formado, o un tipo que no corresponde (texto donde va un numero)
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> cuerpoIlegible(HttpMessageNotReadableException excepcion) {
        return cuerpo(HttpStatus.BAD_REQUEST, "Cuerpo de la peticion invalido", null);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> tipoIncorrecto(MethodArgumentTypeMismatchException excepcion) {
        return cuerpo(HttpStatus.BAD_REQUEST, "Parametro invalido: " + excepcion.getName(), null);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Map<String, Object>> faltaParametro(MissingServletRequestParameterException excepcion) {
        return cuerpo(HttpStatus.BAD_REQUEST, "Falta el parametro: " + excepcion.getParameterName(), null);
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<Map<String, Object>> faltaParte(MissingServletRequestPartException excepcion) {
        return cuerpo(HttpStatus.BAD_REQUEST, "Falta la parte: " + excepcion.getRequestPartName(), null);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> tipoDeContenido(HttpMediaTypeNotSupportedException excepcion) {
        return cuerpo(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Tipo de contenido no soportado", null);
    }

    // ---- Errores del cliente que Spring detecta ANTES del controlador. Sin estos handlers caian en el
    // catch-all y se respondian como 500 (y se registraban como "error del servidor" con su stack trace).

    // Restricciones puestas directamente en un servicio/clase con @Validated (no en el controlador)
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Map<String, Object>> restriccionIncumplida(ConstraintViolationException excepcion) {
        Set<String> rutas = new java.util.LinkedHashSet<>();
        for (ConstraintViolation<?> v : excepcion.getConstraintViolations()) {
            rutas.add(v.getPropertyPath().toString());   // solo la ruta del campo, nunca el valor
        }
        log.warn("Restricciones incumplidas, campos={}", rutas);
        return cuerpo(HttpStatus.BAD_REQUEST, "Datos invalidos", null);
    }

    @ExceptionHandler(ServletRequestBindingException.class)
    public ResponseEntity<Map<String, Object>> peticionIncompleta(ServletRequestBindingException excepcion) {
        return cuerpo(HttpStatus.BAD_REQUEST, "Peticion invalida", null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Map<String, Object>> metodoNoPermitido(HttpRequestMethodNotSupportedException excepcion) {
        ResponseEntity<Map<String, Object>> base = cuerpo(HttpStatus.METHOD_NOT_ALLOWED, "Metodo no permitido", null);
        Set<HttpMethod> permitidos = excepcion.getSupportedHttpMethods();
        if (permitidos == null || permitidos.isEmpty()) {
            return base;
        }
        HttpHeaders cabeceras = new HttpHeaders();
        cabeceras.setAllow(permitidos);
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).headers(cabeceras).body(base.getBody());
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<Map<String, Object>> formatoNoAceptable(HttpMediaTypeNotAcceptableException excepcion) {
        return cuerpo(HttpStatus.NOT_ACCEPTABLE, "Formato de respuesta no disponible", null);
    }

    // Ruta que no existe dentro de /api (ya autenticado): 404, no 500
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Map<String, Object>> rutaInexistente(NoResourceFoundException excepcion) {
        return cuerpo(HttpStatus.NOT_FOUND, "Recurso no encontrado", null);
    }

    // Archivo mas grande que spring.servlet.multipart.max-file-size / max-request-size
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> archivoDemasiadoGrande(MaxUploadSizeExceededException excepcion) {
        return cuerpo(HttpStatus.PAYLOAD_TOO_LARGE, "El archivo es demasiado grande", null);
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<Map<String, Object>> multipartInvalido(MultipartException excepcion) {
        return cuerpo(HttpStatus.BAD_REQUEST, "Peticion multipart invalida", null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> manejar(Exception excepcion) {
        String referencia = UUID.randomUUID().toString().substring(0, 8);
        log.error("Error no controlado ref={}", referencia, excepcion);
        return cuerpo(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno del servidor", referencia);
    }

    private static ResponseEntity<Map<String, Object>> cuerpo(HttpStatus estado, String mensaje, String referencia) {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("error", mensaje);
        if (referencia != null) {
            respuesta.put("referencia", referencia);
        }
        return ResponseEntity.status(estado).body(respuesta);
    }
}

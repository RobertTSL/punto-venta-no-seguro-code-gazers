package com.curso.pv.auth;

import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthControlador {

    private static final Logger log = LoggerFactory.getLogger(AuthControlador.class);

    // Debe coincidir con server.servlet.session.cookie.name de application.yml
    private static final String COOKIE_SESION = "PVSESSION";

    private final AuthenticationManager authenticationManager;
    private final HttpSessionSecurityContextRepository contextoRepositorio;
    private final AuthServicio servicio;

    public AuthControlador(AuthenticationManager authenticationManager,
                           HttpSessionSecurityContextRepository contextoRepositorio,
                           AuthServicio servicio) {
        this.authenticationManager = authenticationManager;
        this.contextoRepositorio = contextoRepositorio;
        this.servicio = servicio;
    }

    // Autenticacion por cookie de sesion
    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginDto credenciales, HttpServletRequest request) {
        String username = credenciales.username();
        String password = credenciales.password();

        // Nunca se registra la contrasena
        log.info("Intento de login username={}", username);

        Authentication autenticacion = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(username, password));

        // Anti-fijacion de sesion: si ya existia una sesion (por ejemplo una plantada por un atacante
        // antes del login), se le CAMBIA el identificador. El id que el atacante conoce deja de servir.
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }

        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(autenticacion);
        SecurityContextHolder.setContext(contexto);
        contextoRepositorio.saveContext(contexto, request, null);

        // Solo lo que el cliente necesita: ni el principal (lleva el hash), ni las credenciales,
        // ni el identificador de sesion (viaja unicamente en la cookie)
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("mensaje", "Sesion iniciada");
        cuerpo.put("username", autenticacion.getName());
        cuerpo.put("autoridades", autenticacion.getAuthorities());
        return ResponseEntity.ok(cuerpo);
    }

    @PostMapping("/registro")
    public ResponseEntity<?> registro(@Valid @RequestBody RegistroDto datos, HttpServletRequest request) {
        return ResponseEntity.ok(servicio.registrar(datos.aMapa(), request));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request) {
        // Se INVALIDA la sesion en el servidor: la cookie robada o copiada deja de funcionar
        HttpSession sesion = request.getSession(false);
        if (sesion != null) {
            sesion.invalidate();
        }
        SecurityContextHolder.clearContext();

        // ... y se le pide al navegador que borre la cookie (mismos atributos con los que se emitio)
        ResponseCookie borrada = ResponseCookie.from(COOKIE_SESION, "")
                .path("/").maxAge(0).httpOnly(true).secure(true).sameSite("Strict").build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, borrada.toString())
                .body(Map.of("mensaje", "Sesion cerrada"));
    }

    @GetMapping("/yo")
    public ResponseEntity<?> yo() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null || !autenticacion.isAuthenticated()) {
            return ResponseEntity.status(401).body(Map.of("error", "No hay sesion activa"));
        }
        return ResponseEntity.ok(Map.of(
                "username", autenticacion.getName(),
                "autoridades", autenticacion.getAuthorities()
        ));
    }

    // No expone el identificador de sesion, los atributos ni la version del servidor
    @GetMapping("/sesion")
    public ResponseEntity<?> infoSesion(HttpServletRequest request) {
        HttpSession sesion = request.getSession(false);
        Map<String, Object> info = new HashMap<>();
        info.put("activa", sesion != null);
        info.put("creationTime", sesion != null ? sesion.getCreationTime() : null);
        info.put("maxInactiveInterval", sesion != null ? sesion.getMaxInactiveInterval() : null);
        return ResponseEntity.ok(info);
    }
}

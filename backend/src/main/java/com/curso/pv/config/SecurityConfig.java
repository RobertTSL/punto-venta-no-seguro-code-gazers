package com.curso.pv.config;

import com.curso.pv.security.UsuariosDetailsService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // AutoridadesDeRol.autoridadesDe() construye las autoridades como "ROL_" + rol
    static final String ROL_ADMIN = "ROL_ADMIN";

    static final String CSP_API =
            "default-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'";

    @Bean
    public SecurityFilterChain cadenaDeSeguridad(HttpSecurity http,
                                                 HttpSessionSecurityContextRepository contextoRepositorio) throws Exception {
        http
                // VULNERABILIDAD: sin proteccion CSRF
                .csrf(csrf -> csrf.disable())
                .cors(cors -> { })
                // Cabeceras de seguridad: CSP estricta para la API (solo devuelve JSON,
                // no necesita cargar nada) + anti-clickjacking. nosniff ya viene por defecto.
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(CSP_API))
                        .frameOptions(frame -> frame.deny()))

                // Sin sesion -> 401 limpio (sin el popup de HTTP Basic del navegador)
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))

                // Sesion: se crea solo si hace falta y, al autenticarse, se CAMBIA su identificador
                // (anti-fijacion). El login manual de AuthControlador hace lo mismo con changeSessionId().
                .sessionManagement(sesion -> sesion
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionFixation(fixacion -> fixacion.changeSessionId()))

                .securityContext(contexto -> contexto.securityContextRepository(contextoRepositorio))

                // Control de acceso en el SERVIDOR (deny by default). Las reglas se evalúan
                // en orden: la primera que coincide gana, por eso van de lo específico a lo general.
                // El rol sale de la sesion del servidor, nunca de lo que mande el cliente.
                .authorizeHttpRequests(auth -> auth
                        // Publico: login, registro, health check y la pagina de error (dispatch interno)
                        .requestMatchers("/api/auth/login", "/api/auth/registro", "/api/salud", "/error").permitAll()
                        // Excepcion (ADR-010): cualquier usuario autenticado puede llamar a cambiar contrasena;
                        // @PreAuthorize en UsuarioControlador decide si es la suya (o si es ADMIN). Va ANTES de la regla de ADMIN.
                        .requestMatchers(HttpMethod.POST, "/api/usuarios/*/password").authenticated()
                        // Solo ADMIN: informacion interna / secretos / administracion
                        .requestMatchers("/api/diagnostico", "/api/configuracion", "/api/configuracion/**",
                                "/api/reportes/base-datos", "/api/usuarios", "/api/usuarios/**",
                                "/api/pagos/configuracion", "/api/pagos/tarjeta",
                                "/actuator", "/actuator/**").hasAuthority(ROL_ADMIN)
                        // Todo lo demas de la API exige sesion iniciada
                        .requestMatchers("/api/**").authenticated()
                        // Cualquier otra ruta: denegada
                        .anyRequest().denyAll())

                // La autenticacion es SOLO por cookie de sesion: HTTP Basic (credenciales en cada
                // peticion, ademas con ventana emergente del navegador) queda deshabilitado
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .logout(logout -> logout.disable());

        return http.build();
    }

    @Bean
    public HttpSessionSecurityContextRepository contextoRepositorio() {
        // La sesion vive en el servidor; al navegador solo viaja un identificador opaco en la cookie
        // (HttpOnly + Secure + SameSite=Strict, ver application.yml)
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public SecurityContextRepository securityContextRepository(HttpSessionSecurityContextRepository repositorio) {
        return repositorio;
    }

    // BCrypt: hash lento y con sal aleatoria propia por contrasena (factor de costo 12).
    // static para que el bean exista sin instanciar toda la configuracion de seguridad.
    @Bean
    public static PasswordEncoder codificadorDeContrasenas() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public DaoAuthenticationProvider proveedorDeAutenticacion(UsuariosDetailsService detailsService,
                                                              PasswordEncoder codificador) {
        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(detailsService);
        proveedor.setPasswordEncoder(codificador);
        return proveedor;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }
}
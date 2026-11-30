package com.example.demo.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.util.List;
import java.util.Map;

/**
 * SeguridadConfig (Clase 09 + 10): define DOS cadenas de filtros independientes.
 *
 * ============================================================
 * CADENA 1 -> /api/**  (API REST: sin estado, autenticacion JWT)
 * ============================================================
 * - SessionCreationPolicy.STATELESS: no usa JSESSIONID.
 * - Csrf DESACTIVADO: un token por request no comparte cookies con el navegador.
 * - Rutas publicas: /api/auth/** (login) y GET de recursos (lectura abierta).
 * - Escritura protegida por ROL:
 *     POST   -> requiere OPERADOR
 *     PUT    -> requiere SUPERVISOR
 *     DELETE -> requiere ADMIN
 *   (@EnableMethodSecurity habilita ademas @PreAuthorize en metodos.)
 * - El JwtAuthFilter corre ANTES del UsernamePasswordAuthenticationFilter.
 * - 401/403 se responden en JSON (ProblemDetail-like), no como redirect de login.
 *
 * ============================================================
 * CADENA 2 -> resto (panel de plantillas: con estado, form-login clasico)
 * ============================================================
 * - Usa sesion IF_REQUIRED y proteccion CSRF (los POST del formulario la envian).
 * - Login custom en /login (nuestra plantilla).
 */
@Configuration
@EnableMethodSecurity      // habilita @PreAuthorize/@PostAuthorize (Clase 09)
public class SeguridadConfig {

    private final ObjectMapper json = new ObjectMapper();

    /** Bean global del codificador de claves compatible con la tabla 'admin'. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new CompatiblePasswordEncoder();
    }

    /** Expone el AuthenticationManager para que AuthController autentifique el login. */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    /**
     * CADENA DE LA API (orden alta: se evalua primero para /api/**).
     */
    @Bean
    @org.springframework.core.annotation.Order(1)
    public SecurityFilterChain apiFilterChain(HttpSecurity http,
                                              JwtService jwtService) throws Exception {
        http
            .securityMatcher("/api/**")
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Login y documentacion: siempre accesibles
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/error").permitAll()
                // Leer (GET) es publico para la API publica del sitio
                .requestMatchers(HttpMethod.GET, "/api/noticias/**").permitAll()
                // Escribir exige rol segun la accion (autorizacion, Clase 09)
                .requestMatchers(HttpMethod.POST, "/api/noticias/**").hasRole("OPERADOR")
                .requestMatchers(HttpMethod.PUT, "/api/noticias/**").hasRole("SUPERVISOR")
                .requestMatchers(HttpMethod.DELETE, "/api/noticias/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            // Filtro JWT antes del filtro estandar de autenticacion
            .addFilterBefore(new JwtAuthFilter(jwtService), UsernamePasswordAuthenticationFilter.class)
            // Errores en JSON, sin redirect
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, e) -> escribirError(res, 401, "No autenticado",
                        "Falta un token Bearer valido o expiro. HACE POST /api/auth/login."))
                .accessDeniedHandler((req, res, e) -> escribirError(res, 403, "Acceso denegado",
                        "El usuario autenticado no tiene el rol requerido para esta operacion."))
            );

        return http.build();
    }

    /**
     * CADENA DEL PANEL DE PLANTILLAS (resto de URLs): sesion + login por formulario.
     */
    @Bean
    @org.springframework.core.annotation.Order(2)
    public SecurityFilterChain panelFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/css/**", "/js/**", "/login", "/error",
                                 "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                // Solo administradores pueden eliminar desde el panel
                .requestMatchers(HttpMethod.POST, "/noticias/*/eliminar").hasRole("ADMIN")
                // El resto del panel requiere estar autenticado
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/login")                 // nuestra plantilla templates/login.html
                .defaultSuccessUrl("/")
                .failureUrl("/login?error")
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .permitAll()
            );

        return http.build();
    }

    /** Escribe un cuerpo JSON de error al estilo ProblemDetail del curso. */
    private void escribirError(HttpServletResponse res, int codigo, String titulo, String detalle) {
        res.setStatus(codigo);
        res.setContentType("application/json;charset=UTF-8");
        try {
            json.writeValue(res.getWriter(), Map.of(
                    "status", codigo,
                    "error", titulo,
                    "detail", detalle
            ));
        } catch (Exception ignored) {
        }
    }

    /** Permite el consumo de la API desde el frontend web del curso (origen local). */
    private org.springframework.web.cors.CorsConfigurationSource corsConfigurationSource() {
        org.springframework.web.cors.CorsConfiguration cfg = new org.springframework.web.cors.CorsConfiguration();
        cfg.setAllowedOriginPatterns(List.of("http://localhost:*", "http://127.0.0.1:*"));
        cfg.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        cfg.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        org.springframework.web.cors.UrlBasedCorsConfigurationSource source =
                new org.springframework.web.cors.UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cfg);
        return source;
    }
}

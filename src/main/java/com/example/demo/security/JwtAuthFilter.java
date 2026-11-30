package com.example.demo.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * JwtAuthFilter (Clase 10): lee la cabecera 'Authorization: Bearer <jwt>'
 * y, si la firma/validacion pasan, establece la identidad en el
 * SecurityContextHolder para toda la peticion.
 *
 * NO es un @Component: se instancia dentro de SeguridadConfig solo para la
 * cadena de filtros de /api/** (asi el panel de plantillas, que usa sesion +
 * form-login, no pasa por aca).
 *
 * Si el token falta/mal/expiro simplemente continua sin identidad: quien
 * responde 401 es el AuthenticationEntryPoint de la cadena (no el filtro).
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    public JwtAuthFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filtro) throws ServletException, IOException {

        String cabecera = request.getHeader("Authorization");

        if (cabecera != null && cabecera.startsWith("Bearer ")) {
            String token = cabecera.substring(7);
            try {
                // validarAccessToken lanza JwtException si firma/fecha no cierran
                Claims claims = jwtService.validarAccessToken(token);

                @SuppressWarnings("unchecked")
                List<String> roles = claims.get("roles", List.class);

                List<SimpleGrantedAuthority> autoridades = (roles == null
                        ? List.<String>of()
                        : roles.stream().map(r -> "ROLE_" + r).toList())
                        .stream().map(SimpleGrantedAuthority::new).toList();

                UsernamePasswordAuthenticationToken autenticacion =
                        new UsernamePasswordAuthenticationToken(claims.getSubject(), null, autoridades);

                SecurityContextHolder.getContext().setAuthentication(autenticacion);

            } catch (JwtException | IllegalArgumentException ex) {
                // Token inválido/exp/manipulado: se limpia el contexto y seguira sin identidad
                SecurityContextHolder.clearContext();
            }
        }

        filtro.doFilter(request, response);
    }
}

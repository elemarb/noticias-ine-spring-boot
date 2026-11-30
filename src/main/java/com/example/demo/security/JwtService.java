package com.example.demo.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;

/**
 * JwtService (Clase 10): firma y verifica los access tokens JWT.
 *
 * Formato JWT = header.payload.signature, todo Base64URL (NO cifra: solo
 * garantiza integridad/autoría). El payload incluye:
 * - sub       -> login del usuario (subject)
 * - roles     -> lista de roles [ADMIN, SUPERVISOR, OPERADOR]
 * - iat/exp   -> emitido / expira (duracion configurable, 900s por defecto)
 *
 * El secreto HMAC se resuelve desde la propiedad app.jwt.secreto
 * (variable de entorno JWT_SECRETO en produccion).
 */
@Service
public class JwtService {

    private final SecretKey claveFirma;
    private final long duracionAccesoSegundos;

    public JwtService(@Value("${app.jwt.secreto}") String secreto,
                      @Value("${app.jwt.duracion-acceso-segundos}") long duracionAccesoSegundos) {
        // HS256 exige >=32 bytes de clave; jjwt valida el tamano al construir la llave
        this.claveFirma = Keys.hmacShaKeyFor(secreto.getBytes(StandardCharsets.UTF_8));
        this.duracionAccesoSegundos = duracionAccesoSegundos;
    }

    /**
     * Genera un access token firmado para el usuario y sus roles.
     */
    public String generarAccessToken(String usuario, List<String> roles) {
        Instant ahora = Instant.now();
        return Jwts.builder()
                .subject(usuario)
                .claim("roles", roles)
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plusSeconds(duracionAccesoSegundos)))
                .signWith(claveFirma, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * Valida firma + expiracion y devuelve las claims. Si el token es
     * invalido o venci6, lanza JwtException (el filtro lo traduce a 401).
     */
    public Claims validarAccessToken(String token) {
        return Jwts.parser()
                .verifyWith(claveFirma)
                .build()
                .parseSignedClaims(token)   // verifica firma y 'exp'
                .getPayload();
    }

    public long getDuracionAccesoSegundos() {
        return duracionAccesoSegundos;
    }
}

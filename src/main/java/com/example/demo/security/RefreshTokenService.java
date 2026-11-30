package com.example.demo.security;

import com.example.demo.model.RefreshToken;
import com.example.demo.repository.RefreshTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;

/**
 * RefreshTokenService (Clase 10): emite, canjea y revoca refresh tokens.
 *
 * Reglas de seguridad replicadas del curso:
 * - El token crudo (aleatorio criptografico) SOLO se ve una vez, en el login.
 *   En la BD se persiste su SHA-256 (columna token_hash).
 * - Uso unico: al canjearse se marca usado=1 y se emite uno nuevo (rotacion).
 * - En logout se revoca (usado=1) para que no pueda renovarse la sesion.
 */
@Service
public class RefreshTokenService {

    private final RefreshTokenRepository repository;
    private final long duracionDias;
    private final SecureRandom aleatorio = new SecureRandom();

    public RefreshTokenService(RefreshTokenRepository repository,
                               @Value("${app.jwt.duracion-refresh-dias}") long duracionDias) {
        this.repository = repository;
        this.duracionDias = duracionDias;
    }

    /** Emite un refresh token nuevo para el usuario y persiste su hash. */
    @Transactional
    public String emitir(String username) {
        byte[] crudo = new byte[48];
        aleatorio.nextBytes(crudo);
        String token = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(crudo);

        repository.save(RefreshToken.builder()
                .username(username)
                .tokenHash(sha256Hex(token))
                .vence(LocalDateTime.now().plusDays(duracionDias))
                .usado(0)
                .creadoEn(LocalDateTime.now())
                .build());

        return token;
    }

    /**
     * Canjea un refresh token por el username del dueno, consumiendo el token.
     * @return username si existe, no fue usado y no vencio; empty en caso contrario
     */
    @Transactional
    public Optional<String> canjear(String tokenCrudo) {
        return repository.findByTokenHash(sha256Hex(tokenCrudo))
                .filter(rt -> rt.getUsado() == 0)
                .filter(rt -> rt.getVence().isAfter(LocalDateTime.now()))
                .map(rt -> {
                    rt.setUsado(1);            // un solo uso (rotacion)
                    repository.save(rt);
                    return rt.getUsername();
                });
    }

    /** Revoca un refresh token (logout). */
    @Transactional
    public void revocar(String tokenCrudo) {
        repository.findByTokenHash(sha256Hex(tokenCrudo)).ifPresent(rt -> {
            rt.setUsado(1);
            repository.save(rt);
        });
    }

    private static String sha256Hex(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}

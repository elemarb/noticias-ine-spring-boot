package com.example.demo.repository;

import com.example.demo.model.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Acceso a datos de la tabla jwt_refresh_token.
 */
@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Integer> {

    // Busqueda por el hash SHA-256 del token presentado por el cliente
    Optional<RefreshToken> findByTokenHash(String tokenHash);
}

package com.example.demo.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Entidad que mapea la tabla 'jwt_refresh_token' (nueva, creada por el modulo JWT).
 *
 * Sigue el modelo de la Clase 10 del curso:
 * - 'tokenHash': el refresh token NUNCA se guarda en claro; se persiste su SHA-256
 *   (columna 'token_hash'), igual que 'usado'/'vence' del ejercicio.
 * - 'usado' = 1 tras el primer intercambio (revolucion de un solo uso).
 */
@Entity
@Table(name = "jwt_refresh_token")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    // Login del dueno del token (tabla admin)
    @Column(name = "username", nullable = false, length = 15)
    private String username;

    // SHA-256 en hexadecimal (64 chars) del token entregado al cliente
    @Column(name = "token_hash", nullable = false, length = 64, unique = true)
    private String tokenHash;

    // Fecha de caducidad (app.jwt.duracion-refresh-dias)
    @Column(name = "vence", nullable = false)
    private LocalDateTime vence;

    // 0 = disponible, 1 = ya fue canjeado o revocado
    @Column(name = "usado", nullable = false)
    private Integer usado;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;
}

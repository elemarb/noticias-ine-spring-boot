package com.example.demo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * Respuesta del login existoso (Clase 10): par de tokens + metadatos.
 */
@Getter
@Setter
@Builder
@AllArgsConstructor
@Schema(description = "Tokens emitidos tras autenticarse")
public class TokenDTO {

    @Schema(description = "JWT de acceso; enviar como header Authorization: Bearer <accessToken>")
    private String accessToken;

    @Schema(description = "Tipo de token (siempre Bearer)")
    private String tokenType;

    @Schema(description = "Vigencia del access token en segundos")
    private long expiresIn;

    @Schema(description = "Roles otorgados al usuario")
    private List<String> roles;

    @Schema(description = "Refresh token de un solo uso para renovar la sesion")
    private String refreshToken;
}

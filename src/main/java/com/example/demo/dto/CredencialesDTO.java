package com.example.demo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Cuerpo de las peticiones del modulo de autenticacion (Clase 10).
 * Reutilizado por login (usuario+password) y refresh/logout (refreshToken);
 * los campos que no aplican simply quedan nulos.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Credenciales de acceso o token de renovacion")
public class CredencialesDTO {

    @Schema(description = "Login registrado en la tabla admin", example = "admin")
    private String usuario;

    @Schema(description = "Contrasena en claro (solo en /login)", example = "ClaveAdmin9!")
    private String password;

    @Schema(description = "Refresh token devuelto en /login (para /refresh y /logout)")
    private String refreshToken;
}

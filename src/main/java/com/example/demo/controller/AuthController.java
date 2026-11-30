package com.example.demo.controller;

import com.example.demo.dto.CredencialesDTO;
import com.example.demo.dto.TokenDTO;
import com.example.demo.model.Usuario;
import com.example.demo.repository.UsuarioRepository;
import com.example.demo.security.JwtService;
import com.example.demo.security.RefreshTokenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * AuthController (Clase 10): recibe credenciales y delega la verificacion
 * al AuthenticationManager; luego emite el par de tokens.
 *
 * Rutas (todas PUBLICAS dentro de la cadena /api/** por '/api/auth/**'):
 *   POST /api/auth/login   {usuario,password}      -> access + refresh
 *   POST /api/auth/refresh {refreshToken}          -> access + refresh NUEVO
 *   POST /api/auth/logout  {refreshToken}          -> revoca el refresh (204)
 */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticacion", description = "Login, renovacion y cierre de sesion JWT")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokens;
    private final UsuarioRepository usuarios;

    public AuthController(AuthenticationManager authenticationManager,
                          JwtService jwtService,
                          RefreshTokenService refreshTokens,
                          UsuarioRepository usuarios) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokens = refreshTokens;
        this.usuarios = usuarios;
    }

    @PostMapping("/login")
    @Operation(summary = "Autenticar un usuario de la tabla admin",
               description = "Valida credenciales y devuelve un JWT de acceso + refresh token")
    public ResponseEntity<?> login(@Valid @RequestBody CredencialesDTO req) {
        try {
            // Delega en DaoAuthenticationProvider -> UsuarioDetailsService + PasswordEncoder
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(req.getUsuario(), req.getPassword()));
        } catch (AuthenticationException ex) {
            // Credenciales malas o cuenta deshabilitada -> 401 generico (no revela el porqué)
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "status", 401,
                    "error", "Credenciales invalidas",
                    "detail", "Usuario/clave incorrectos o cuenta no vigente."
            ));
        }

        Usuario u = usuarios.findByUsuarioIgnoreCase(req.getUsuario()).orElseThrow();
        List<String> roles = u.getRoles();

        String access = jwtService.generarAccessToken(u.getUsuario(), roles);
        String refresh = refreshTokens.emitir(u.getUsuario());

        return ResponseEntity.ok(TokenDTO.builder()
                .accessToken(access)
                .tokenType("Bearer")
                .expiresIn(jwtService.getDuracionAccesoSegundos())
                .roles(roles)
                .refreshToken(refresh)
                .build());
    }

    @PostMapping("/refresh")
    @Operation(summary = "Renovar el access token usando un refresh token de un solo uso")
    public ResponseEntity<?> refresh(@Valid @RequestBody CredencialesDTO req) {
        if (req.getRefreshToken() == null || req.getRefreshToken().isBlank()) {
            return badRequest("Debe enviarse 'refreshToken'.");
        }
        String login = refreshTokens.canjear(req.getRefreshToken())
                .orElse(null);
        if (login == null) {
            // Token inexistente, vencido o ya consumido (ataque de reuso)
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "status", 401, "error", "Refresh token invalido",
                    "detail", "El token vencio o ya fue utilizado."));
        }
        Usuario u = usuarios.findByUsuarioIgnoreCase(login).orElseThrow();
        List<String> roles = u.getRoles();

        return ResponseEntity.ok(TokenDTO.builder()
                .accessToken(jwtService.generarAccessToken(u.getUsuario(), roles))
                .tokenType("Bearer")
                .expiresIn(jwtService.getDuracionAccesoSegundos())
                .roles(roles)
                // Rotacion: cada refresh entrega uno nuevo
                .refreshToken(refreshTokens.emitir(u.getUsuario()))
                .build());
    }

    @PostMapping("/logout")
    @Operation(summary = "Revocar el refresh token (cierre de sesion)")
    public ResponseEntity<Void> logout(@RequestBody(required = false) CredencialesDTO req) {
        if (req != null && req.getRefreshToken() != null) {
            refreshTokens.revocar(req.getRefreshToken());
        }
        // El access token NO se revoca (dura pocos segundos y se descarta en el cliente)
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<?> badRequest(String msg) {
        return ResponseEntity.badRequest().body(Map.of("status", 400, "error", "Solicitud invalida", "detail", msg));
    }
}

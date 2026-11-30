package com.example.demo.security;

import com.example.demo.model.Usuario;
import com.example.demo.repository.UsuarioRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.stream.Collectors;

/**
 * UserDetailsService (Clase 09): recupera identidad y roles desde la BD.
 * En este proyecto la fuente es la tabla 'admin' de MySQL (ine) en lugar
 * de la tabla usuario_acceso del ejercicio del curso.
 */
@Service
public class UsuarioDetailsService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    public UsuarioDetailsService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String login) throws UsernameNotFoundException {
        Usuario usuario = usuarioRepository.findByUsuarioIgnoreCase(login)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "No existe el usuario '" + login + "' en la tabla admin"));

        // Regla de la tabla admin: sw=1 Y active=1 para cuenta vigente
        boolean vigente = Integer.valueOf(1).equals(usuario.getSw())
                && Integer.valueOf(1).equals(usuario.getActive());

        return User.builder()
                .username(usuario.getUsuario())
                // El PasswordEncoder compatible interpreta legado/bcrypt segun el formato
                .password(usuario.getPass())
                // Roles nivel/admin -> ROLE_OPERADOR, ROLE_SUPERVISOR, ROLE_ADMIN
                .authorities(usuario.getRoles().stream()
                        .map(r -> new SimpleGrantedAuthority("ROLE_" + r))
                        .collect(Collectors.toList()))
                .disabled(!vigente)
                .build();
    }
}

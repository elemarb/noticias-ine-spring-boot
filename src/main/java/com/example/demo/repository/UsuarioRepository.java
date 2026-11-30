package com.example.demo.repository;

import com.example.demo.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repositorio de la tabla 'admin' (usuarios del panel).
 * Solo lectura: las cuentas las administra el sistema heredado del INE;
 * Spring Security aqui se limita a autentificar.
 */
@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {

    // SELECT * FROM admin WHERE usuario = ?  (case-insensitive como el login viejo)
    Optional<Usuario> findByUsuarioIgnoreCase(String usuario);
}

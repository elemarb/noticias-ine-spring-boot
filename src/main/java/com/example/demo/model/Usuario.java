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

import java.util.ArrayList;
import java.util.List;

/**
 * Entidad JPA que mapea la tabla fisica 'admin' del esquema 'ine' (XAMPP/MySQL).
 *
 * INVESTIGACION DE LA BASE DE DATOS:
 * - Es la tabla de login heredada del sitio PHP del INE (no existe 'usuarios' ni 'users').
 * - Columnas clave: 'usuario' (login), 'pass' (hash base64 de 44 chars en el legado;
 *   se aceptan tambien hashes bcrypt generados por este proyecto), 'nivel' y 'admin'.
 * - Niveles detectados en los datos reales: 1 = operador (mayoria), 2 = supervisor,
 *   3 = administrador, y la marca admin=1 fuerza rol ADMIN.
 * - sw=1 y active=1 = cuenta vigente; cualquier otra combinacion = cuenta bloqueada.
 * - Permisos de menu del sistema viejo (usuperfil/usuroles/usuopcion) quedan fuera:
 *   el curso (Clase 09/10) autoriza con ROLES, no con el arbol de opciones.
 */
@Entity
@Table(name = "admin")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    // Login del usuario (varchar 15 en la tabla)
    @Column(name = "usuario", nullable = false, length = 15)
    private String usuario;

    // Hash de la clave (varchar 250): legado base64(sha256) o bcrypt
    @Column(name = "pass", nullable = false, length = 250)
    private String pass;

    @Column(name = "nombre")
    private String nombre;

    @Column(name = "apellido")
    private String apellido;

    @Column(name = "correo")
    private String correo;

    // Nivel de acceso historico: 1 operador, 2 supervisor, 3 administrador
    @Column(name = "nivel")
    private Integer nivel;

    // Estado de la cuenta (1 = vigente)
    @Column(name = "sw")
    private Integer sw;

    // Habilitacion adicional del sitio viejo (1 = activa)
    @Column(name = "active")
    private Integer active;

    // Marca explicita de administrador (admin=1 fuerza rol ADMIN)
    @Column(name = "admin")
    private Integer admin;

    /**
     * Traduce el modelo de datos legado al modelo de ROLES del curso (C09/C10).
     * Jerarquia CUMULATIVA (un nivel mayor incluye los permisos de los menores):
     *   nivel 1        -> ROLE_OPERADOR               (puede POST)
     *   nivel 2        -> + ROLE_SUPERVISOR           (puede PUT)
     *   nivel 3 o admin=1 -> + ROLE_ADMIN             (puede DELETE)
     * Se devuelven SIN el prefijo ROLE_; Spring Security lo agrega y hasRole lo interpreta.
     */
    public List<String> getRoles() {
        List<String> roles = new ArrayList<>();
        boolean esAdmin = Integer.valueOf(1).equals(admin);
        int n = nivel == null ? 1 : nivel;

        // Todo usuario vigente puede operar (crear)
        roles.add("OPERADOR");
        // Nivel 2 o superior (o marca admin) puede editar
        if (n >= 2 || esAdmin) {
            roles.add("SUPERVISOR");
        }
        // Nivel 3 o marca admin=1 puede eliminar
        if (n >= 3 || esAdmin) {
            roles.add("ADMIN");
        }
        return roles;
    }
}

package com.example.demo.repository;

import com.example.demo.model.Noticia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Capa de Acceso a Datos (Repository) para Noticias.
 * Sigue lo visto en la Clase 6 del curso (Spring Data JPA).
 * Al heredar de JpaRepository<Noticia, Integer>, Spring genera automáticamente en tiempo
 * de ejecución métodos como findAll(), findById(), save(), deleteById(), etc.
 */
@Repository // Marca la interfaz como componente de persistencia de Spring
public interface NoticiaRepository extends JpaRepository<Noticia, Integer> {

    // Listado con orden descendente por ID (mas nuevas primero)
    // Spring ejecuta: SELECT ... FROM noticias ORDER BY id DESC
    List<Noticia> findAllByOrderByIdDesc();

    // Busqueda por texto del titulo, tambien descendente por ID (la usa el buscador del panel)
    List<Noticia> findByTituloContainingIgnoreCaseOrderByIdDesc(String texto);
}

package com.example.demo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Data Transfer Object (DTO) para la visualización de Noticias.
 * Siguiendo lo enseñado en la Clase 8 del curso:
 * Un DTO sirve para estructurar los datos que viajan por HTTP entre el cliente y el servidor.
 * Incluye el identificador único (id) para permitir consultar o manipular noticias específicas,
 * además del título, contenido e imagen para el sitio web.
 */
@Getter // Lombok: genera automáticamente los métodos Getters (getId, getTitulo, etc.)
@Setter // Lombok: genera automáticamente los métodos Setters (setId, setTitulo, etc.)
@NoArgsConstructor // Lombok: genera el constructor por defecto sin parámetros
@AllArgsConstructor // Lombok: genera constructor con todos los argumentos (id, titulo, contenido, img)
@Builder // Lombok: patrón Builder para instanciar el DTO de manera limpia y legible
@Schema(description = "DTO que representa la información pública de una noticia")
public class NoticiaDTO {

    // Identificador único de la noticia en la base de datos
    @Schema(description = "Identificador único de la noticia", example = "2")
    private Integer id;

    // Título principal de la noticia
    @Schema(description = "Título de la noticia", example = "Censo Nacional de Población y Viviendas")
    private String titulo;

    // Resumen o descripción del contenido
    @Schema(description = "Contenido o resumen breve de la noticia", example = "El INE presenta los resultados preliminares...")
    private String contenido;

    // Nombre de archivo o URL de la imagen
    @Schema(description = "Ruta o nombre del archivo de imagen de la noticia", example = "noticia_censo.jpg")
    private String img;
}

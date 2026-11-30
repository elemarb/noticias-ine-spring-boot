package com.example.demo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * DTO para la creación y actualización de Noticias (Request Body).
 * Siguiendo lo enseñado en la Clase 8 del curso:
 * - Se separa el DTO de entrada del DTO de salida.
 * - Se aplican anotaciones de validación (Bean Validation):
 *   @NotBlank: Rechaza valores nulos, vacíos o que solo contengan espacios en blanco.
 *   @Size: Limita la longitud máxima de caracteres permitidos.
 */
@Getter // Lombok: genera métodos Getters
@Setter // Lombok: genera métodos Setters
@NoArgsConstructor // Lombok: genera constructor vacío
@AllArgsConstructor // Lombok: genera constructor con todos los argumentos
@Builder // Lombok: facilita la construcción de objetos para pruebas y código limpio
@Schema(description = "Datos requeridos para crear o actualizar una noticia")
public class NoticiaRequestDTO {

    // Título de la noticia (obligatorio)
    @NotBlank(message = "El título de la noticia es obligatorio")
    @Schema(description = "Título principal de la noticia", example = "Nuevo Censo Agropecuario Nacional 2026")
    private String titulo;

    // Resumen o contenido breve de la noticia (obligatorio)
    @NotBlank(message = "El contenido de la noticia es obligatorio")
    @Schema(description = "Resumen o introducción de la noticia", example = "El INE inicia la recolección de datos en todo el país...")
    private String contenido;

    // Texto completo opcional (si no se envía, se completará automáticamente con el contenido)
    @Schema(description = "Texto completo y detallado de la noticia (opcional)", example = "Detalles completos del operativo censal...")
    private String texto;

    // Nombre de archivo o URL de la imagen representativa (obligatorio)
    @NotBlank(message = "El nombre o ruta de la imagen es obligatorio")
    @Size(max = 200, message = "El nombre de la imagen no puede superar los 200 caracteres")
    @Schema(description = "Nombre del archivo de imagen asignado a la noticia", example = "noticia_censo_2026.jpg")
    private String img;

    // Fecha en formato YYYY-MM-DD (opcional; si no se envía, el sistema asignará la fecha actual)
    @Schema(description = "Fecha de publicación en formato YYYY-MM-DD (opcional)", example = "2026-11-23")
    private String fecha;
}

package com.example.demo.web.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Form-Backed Object (objeto de formulario) para el frontend de plantillas de Noticias.
 *
 * Diferencia con NoticiaRequestDTO:
 * - El DTO REST solo exponía 4 campos públicos; el panel administrativo web
 *   necesita cargar y editar TODAS las columnas de la tabla 'noticias'.
 * - Aquí van las anotaciones de Bean Validation (@NotBlank, @Size) que el motor de plantillas
 *   mostrará campo por campo con th:errors en el formulario HTML.
 */
@Getter // Lombok: genera los getters que el motor de plantillas usa con th:field="${noticiaForm.titulo}"
@Setter // Lombok: genera los setters para que Spring vincule (bind) los datos del POST
@NoArgsConstructor // Lombok: constructor vacío obligatorio para el Model Binding
public class NoticiaForm {

    // ID oculto en el formulario: vacío = creación / con valor = edición
    private Integer id;

    @NotBlank(message = "El título de la noticia es obligatorio")
    private String titulo;

    @NotBlank(message = "El contenido de la noticia es obligatorio")
    private String contenido;

    // Texto completo (opcional; si se deja vacío se rellena con el contenido)
    private String texto;

    // Enlace externo (opcional)
    @Size(max = 65535, message = "El enlace es demasiado largo")
    private String enlace;

    // Nombre del archivo adjunto (opcional)
    @Size(max = 200, message = "El nombre del archivo no puede superar los 200 caracteres")
    private String archivo;

    // Carpeta de almacenamiento (opcional)
    @Size(max = 200, message = "La carpeta no puede superar los 200 caracteres")
    private String carpeta;

    // Imagen representativa (obligatoria en la BD: NOT NULL)
    @NotBlank(message = "El nombre o ruta de la imagen es obligatorio")
    @Size(max = 200, message = "La imagen no puede superar los 200 caracteres")
    private String img;

    // Fecha en formato YYYY-MM-DD (opcional; si se deja vacío, se asigna la de hoy)
    private String fecha;

    // Estado de visibilidad: 1 = visible, 0 = oculto
    private Integer sw;
}

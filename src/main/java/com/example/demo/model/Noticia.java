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

/**
 * Entidad JPA que representa la tabla 'noticias' de la base de datos 'ine' en XAMPP.
 * Sigue los conceptos de la Clase 6 y 8 del curso (Mapeo Objeto-Relacional con JPA / Hibernate).
 */
@Entity // Indica a Spring/Hibernate que esta clase es una entidad persistente en la BD
@Table(name = "noticias") // Mapea exactamente con el nombre de la tabla en MySQL
@Getter // Lombok: genera automáticamente todos los métodos get (getTitulo, getContenido, etc.)
@Setter // Lombok: genera automáticamente todos los métodos set (setTitulo, setContenido, etc.)
@NoArgsConstructor // Lombok: genera el constructor vacío requerido por JPA
@AllArgsConstructor // Lombok: genera un constructor con todos los atributos
@Builder // Lombok: permite crear objetos usando el patrón Builder
public class Noticia {

    // Clave primaria (PK) autoincremental
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    // Título de la noticia (en la BD es de tipo text)
    @Column(name = "titulo", nullable = false, columnDefinition = "TEXT")
    private String titulo;

    // Resumen o contenido de la noticia
    @Column(name = "contenido", nullable = false, columnDefinition = "TEXT")
    private String contenido;

    // Cuerpo completo del texto
    @Column(name = "texto", columnDefinition = "TEXT")
    private String texto;

    // Enlace o link externo
    @Column(name = "enlace", columnDefinition = "TEXT")
    private String enlace;

    // Nombre del archivo adjunto
    @Column(name = "archivo", length = 200)
    private String archivo;

    // Carpeta donde se guarda el archivo o imagen
    @Column(name = "carpeta", length = 200)
    private String carpeta;

    // Nombre o ruta de la imagen asociada a la noticia
    @Column(name = "img", nullable = false, length = 200)
    private String img;

    // Fecha de publicación registrada
    @Column(name = "fecha", length = 10)
    private String fecha;

    // Campos adicionales existentes en la tabla ine.noticias
    @Column(name = "sw")
    private Integer sw;

    @Column(name = "band")
    private Integer band;

    @Column(name = "etiq")
    private Integer etiq;

    @Column(name = "ende")
    private Integer ende;

    @Column(name = "ods")
    private Integer ods;

    @Column(name = "odsnew")
    private Integer odsnew;

    /**
     * Helper de presentación para el motor de plantillas: devuelve el contenido SIN etiquetas HTML
     * (el editor WYSIWYG guarda <div>, <b>, <a>, etc.). No es una columna de la BD:
     * Hibernate usa acceso por campos (@Id en la propiedad), así que este getter
     * adicional no se mapea como columna.
     */
    public String getContenidoSinHtml() {
        if (contenido == null) {
            return "";
        }
        // Elimina etiquetas, colapsa espacios y deja un texto limpio para el snippet de la tabla
        return contenido.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
    }
}

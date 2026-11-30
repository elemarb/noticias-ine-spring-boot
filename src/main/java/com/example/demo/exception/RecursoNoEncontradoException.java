package com.example.demo.exception;

/**
 * Excepción personalizada para representar cuando un recurso solicitado no existe en la base de datos.
 * Siguiendo lo enseñado en la Clase 8 del curso:
 * - Separar las excepciones de negocio permite que el servicio no dependa directamente de tipos HTTP
 *   y facilita que el controlador o un @RestControllerAdvice capture el error y devuelva un código 404.
 */
public class RecursoNoEncontradoException extends RuntimeException {

    /**
     * Constructor que recibe el mensaje descriptivo del recurso que no fue encontrado.
     *
     * @param mensaje Detalle del error (por ejemplo: "No se encontró la noticia con ID: 2")
     */
    public RecursoNoEncontradoException(String mensaje) {
        super(mensaje); // Pasa el mensaje a la clase base RuntimeException
    }
}

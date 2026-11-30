package com.example.demo.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Manejador Global de Excepciones para la aplicación REST.
 * Siguiendo estrictamente lo visto en la Clase 8 del curso ("Error con ProblemDetail"):
 * - @RestControllerAdvice: Intercepta las excepciones lanzadas por cualquier controlador.
 * - @ExceptionHandler: Asocia un tipo específico de excepción a un método de respuesta.
 * - ProblemDetail: Estándar RFC 7807 para estructurar respuestas de error con códigos:
 *   * 404 (Recurso inexistente)
 *   * 400 (Entrada incorrecta / errores de validación)
 */
@RestControllerAdvice // Centraliza el manejo de excepciones para todos los @RestController
public class GlobalExceptionHandler {

    /**
     * Captura la excepción RecursoNoEncontradoException y genera una respuesta HTTP 404 (Not Found).
     *
     * @param ex La excepción lanzada cuando no se encuentra un registro en la base de datos
     * @return Objeto ProblemDetail con código 404, título y mensaje de detalle
     */
    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ProblemDetail manejarRecursoNoEncontrado(RecursoNoEncontradoException ex) {
        // Creamos un ProblemDetail con estado HTTP 404 (NOT_FOUND) y el mensaje de detalle de la excepción
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());

        // Establecemos un título legible para el error
        problemDetail.setTitle("Recurso No Encontrado");

        // Añadimos una marca de tiempo (timestamp) personalizada al JSON de error
        problemDetail.setProperty("timestamp", Instant.now());

        return problemDetail;
    }

    /**
     * Captura los errores de validación de Bean Validation (@Valid, @NotBlank, etc.)
     * y genera una respuesta HTTP 400 (Bad Request) estructurada en ProblemDetail (Clase 8).
     *
     * @param ex Excepción lanzada automáticamente cuando un @RequestBody falla la validación
     * @return ProblemDetail con código 400 y el detalle de cada campo inválido
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail manejarValidaciones(MethodArgumentNotValidException ex) {
        // Creamos un ProblemDetail con estado HTTP 400 (BAD_REQUEST)
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, 
                "Uno o más campos enviados no cumplen con los requisitos de validación"
        );

        problemDetail.setTitle("Error de Validación de Entrada");
        problemDetail.setProperty("timestamp", Instant.now());

        // Mapeamos los errores de cada campo (ej: campo 'titulo' -> mensaje de error)
        Map<String, String> erroresPorCampo = new HashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            erroresPorCampo.put(error.getField(), error.getDefaultMessage());
        }

        // Adjuntamos el mapa de errores detallados a la respuesta JSON
        problemDetail.setProperty("errores", erroresPorCampo);

        return problemDetail;
    }
}

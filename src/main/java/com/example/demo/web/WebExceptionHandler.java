package com.example.demo.web;

import com.example.demo.exception.RecursoNoEncontradoException;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Manejador de excepciones SOLO para los controladores web (plantillas HTML).
 *
 * ¿Por qué otro advice si ya existe GlobalExceptionHandler?
 * - GlobalExceptionHandler es un @RestControllerAdvice: responde JSON (RFC 7807)
 *   para la API REST. Al navegador no convienele un JSON de error.
 * - Este advice, filtrado por paquete (basePackages), captura el 404 del mundo
 *   web y REDIRIGE al usuario a la página de inicio con un mensaje amigable.
 * - @Order(1): se evalúa ANTES que el advice REST global para estos controladores.
 */
@ControllerAdvice(basePackages = "com.example.demo.web")
@Order(1)
public class WebExceptionHandler {

    /**
     * Si el usuario pide /noticias/999999 (inexistente), no se muestra una
     * página de error fea: se vuelve al inicio con un aviso rojo.
     */
    @ExceptionHandler(RecursoNoEncontradoException.class)
    public String manejarNoEncontrado(RecursoNoEncontradoException ex, RedirectAttributes flash) {
        flash.addFlashAttribute("mensajeError", ex.getMessage());
        return "redirect:/";
    }

    /**
     * Si el usuario escribe a mano una ruta con un ID inválido (ej: /noticias/abc
     * o /noticias/567891011...), Spring lanza MethodArgumentTypeMismatchException
     * al no poder convertir el String a Integer. En vez de un feo 500, se redirige
     * al inicio con el aviso amigable.
     */
    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    public String manejoTipoInvalido(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException ex,
                                     RedirectAttributes flash) {
        flash.addFlashAttribute("mensajeError",
                "El identificador '" + ex.getValue() + "' no es un ID válido para esta página.");
        return "redirect:/";
    }

    /**
     * Si el archivo subido excede spring.servlet.multipart.max-file-size, Spring
     * lanza esta excepción ANTES de entrar al controller: se responde con el
     * listado y el aviso rojo del límite.
     */
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public String manejoUploadGrande(org.springframework.web.multipart.MaxUploadSizeExceededException ex,
                                     RedirectAttributes flash) {
        flash.addFlashAttribute("mensajeError",
                "El archivo supera el tamaño máximo permitido de subidas. Elegí uno más liviano.");
        return "redirect:/";
    }

    /**
     * Captura cualquier otro error imprevisto dentro de los controladores web
     * (por ejemplo, MySQL caído) y devuelve la página templates/error.html
     * con el detalle del problema en lugar de la página blanca de exception.
     */
    @ExceptionHandler(Exception.class)
    @org.springframework.web.bind.annotation.ResponseStatus(
            org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR)
    public String manejarErrorGenerico(Exception ex, org.springframework.ui.Model model) {
        model.addAttribute("errorTitulo", "Ha ocurrido un error interno");
        model.addAttribute("errorDetalle", ex.getMessage());
        return "error";
    }
}

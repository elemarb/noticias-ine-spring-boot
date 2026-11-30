package com.example.demo.web;

import com.example.demo.service.NoticiaService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Controlador MVC de la página de inicio (dashboard) del frontend de plantillas.
 *
 * Diferencia clave con los controladores REST:
 * - @RestController devuelve JSON (para React/Bruno/postman).
 * - @Controller devuelve el NOMBRE de una plantilla HTML (string lógico
 *   que el ViewResolver resuelve en /templates/xxx.html).
 */
@Controller // Indica a Spring que este controlador renderiza VISTAS (HTML), no JSON
public class HomeController {

    // Inyeccion del servicio de noticias para mostrar el contador del dashboard
    private final NoticiaService noticiaService;

    /** URL de la consola web de RabbitMQ (boton del dashboard). */
    @Value("${app.consola-rabbit:http://localhost:15672}")
    private String consolaRabbit;

    /** URL publica de esta instancia (para mostrar en la nota del dashboard). */
    @Value("${app.base-url}")
    private String baseUrl;

    public HomeController(NoticiaService noticiaService) {
        this.noticiaService = noticiaService;
    }

    /**
     * Ruta: GET http://localhost:8080/
     * Muestra el panel principal con accesos al modulo de Noticias.
     *
     * @param Model: contenedor de atributos que la plantilla podra leer
     * @return Nombre de la plantilla: src/main/resources/templates/index.html
     */
    @GetMapping("/")
    public String inicio(Model model) {
        // Consultamos los registros via JpaRepository para mostrar el contador del panel
        model.addAttribute("totalNoticias", noticiaService.listarEntidades().size());
        // La plantilla muestra el boton a la consola de colas con esta URL
        model.addAttribute("consolaRabbit", consolaRabbit);
        model.addAttribute("baseUrl", baseUrl);

        // 'viewName' debe coincidir con templates/index.html
        return "index";
    }

    /**
     * Ruta: GET http://localhost:8080/login
     * Solo muestra la plantilla de acceso; el POST lo intercepta Spring Security.
     */
    @GetMapping("/login")
    public String login() {
        return "login";
    }
}

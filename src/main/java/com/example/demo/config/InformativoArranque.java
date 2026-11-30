package com.example.demo.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Al terminar de arrancar la aplicación, imprime en consola un resumen con la
 * URL BASE resuelta (variable 'app.base-url' de application.properties) y los
 * accesos directos del panel, Swagger y la API.
 *
 * Su utilidad: la variable maestra deja de ser "texto en un archivo" y se ve
 * reflejada en cada arranque. Si cambias server.port o pasas
 * --app.base-url=... por argumentos, el banner lo confirma al instante.
 */
@Component
public class InformativoArranque {

    private static final Logger log = LoggerFactory.getLogger(InformativoArranque.class);

    // Inyección de la variable maestra; Spring ya resolvió ${APPLICATION_BASE_URL:...}
    // y la composición anidada con ${server.port}
    private final String baseUrl;

    public InformativoArranque(@Value("${app.base-url}") String baseUrl) {
        this.baseUrl = baseUrl;
    }

    /**
     * Se ejecuta cuando el contexto y el servidor HTTP ya están listos
     * (ApplicationReadyEvent, el evento más tardío del ciclo de arranque).
     */
    @EventListener(ApplicationReadyEvent.class)
    public void mostrarResumen() {
        // '%s' se repite usando String.formatted (SLF4J no soporta {0}, solo {})
        String banner = """

                ==========================================================
                 PANEL ADMINISTRATIVO (plantillas HTML) : %s/
                 API REST + Swagger UI            : %s/swagger-ui.html
                 Endpoints JSON                   : %s/api/noticias
                 (configurable via app.base-url / APPLICATION_BASE_URL)
                =========================================================="""
                .formatted(baseUrl, baseUrl, baseUrl);
        log.info(banner);
    }
}

package com.example.demo.config;

import org.springframework.context.annotation.Configuration;

/**
 * Placeholder de configuracion Swagger.
 *
 * La declaracion del esquema de seguridad JWT (bearerAuth) vive como anotacion
 * @SecurityScheme a nivel de clase en NoticiaController: springdoc solo escanea
 * los componentes que participa en el grafo de OpenAPI (controladores / app),
 * NO un @Configuration pelado (lo verificamos: sin la anotacion en el controlador
 * el spec quedaba sin securitySchemes).
 */
@Configuration
public class SwaggerConfig {
}

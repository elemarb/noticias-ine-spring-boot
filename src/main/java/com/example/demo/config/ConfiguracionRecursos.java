package com.example.demo.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

/**
 * Configuración MVC que expone el directorio físico de subidas como URLs de descarga.
 *
 * Mapping:  GET http://localhost:8080/archivos/**  ->  file:./uploads/**
 *
 * Sin esto, los archivos guardados en el directorio de archivos estarían en disco
 * pero inalcanzables desde el navegador. La ruta se sirve como recurso estático, así
 * el link 'enlace' que guardamos en MySQL (/archivos/.../xyz.xlsx) descarga
 * directo, con el Content-Type que resuelve Tomcat según la extensión.
 */
@Configuration
public class ConfiguracionRecursos implements WebMvcConfigurer {

    // Mismo valor que usa el almacenador (app.upload.directorio en application.properties)
    @Value("${app.upload.directorio:./uploads}")
    private String directorioBase;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // toAbsolutePath + termina en '/' (exigido por los locations 'file:')
        String rutaFisica = Paths.get(directorioBase).toAbsolutePath().normalize() + "/";
        registry.addResourceHandler("/archivos/**")
                .addResourceLocations("file:" + rutaFisica);
    }
}

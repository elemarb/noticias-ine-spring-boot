package com.example.demo.web;

import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.springframework.beans.factory.annotation.Value;

/**
 * Boton "Descargar manual del proyecto" del panel.
 *
 * Empaqueta en un ZIP, al vuelo:
 *  - manual/MANUAL-DE-DESARROLLO.html  (documento completo e imprimible)
 *  - PARA-COMPANEROS.md                (guia corta de ejecucion)
 *  - bruno/README.md                   (como usar la coleccion de requests)
 *  - src/main/resources/sql/jwt_schema.sql (DDL + usuarios de prueba)
 *
 * Accesible solo con sesion iniciada (la cadena del panel exige autenticacion).
 */
@Controller
public class DescargaManualController {

    private static final Logger log = LoggerFactory.getLogger(DescargaManualController.class);

    /** URL publica de ESTA instancia (la misma que usan los mails). */
    @Value("${app.base-url}")
    private String basePublica;

    // (ruta-en-disco, nombre-dentro-del-zip) — el manual viaja como PDF (render
    // del HTML con Edge headless; regenerar con manual/generar-pdf.ps1).
    // Para LEERLO online existe la ruta /manual que sirve el HTML.
    private static final List<String[]> ARCHIVOS_DEL_MANUAL = List.of(
            new String[]{"manual/MANUAL-DE-DESARROLLO.pdf", "MANUAL-DE-DESARROLLO.pdf"},
            new String[]{"PARA-COMPANEROS.md", "PARA-COMPANEROS.md"},
            new String[]{"bruno/README.md", "bruno/README.md"},
            new String[]{"src/main/resources/sql/jwt_schema.sql", "sql/jwt_schema.sql"},
            new String[]{"README.md", "docs/README.md"},
            new String[]{"docs/ARQUITECTURA.md", "docs/ARQUITECTURA.md"},
            new String[]{"docs/DECISIONES.md", "docs/DECISIONES.md"},
            new String[]{"docs/DESPLIEGUE.md", "docs/DESPLIEGUE.md"},
            new String[]{"docs/docu_tecnica.md", "docs/docu_tecnica.md"},
            new String[]{"docs/docu_tecnica.pdf", "docs/docu_tecnica.pdf"});

    /**
     * Ruta: GET /manual
     * Sirve el MANUAL-DE-DESARROLLO.html como pagina web (la lee el navegador,
     * con estilos e indice navegables; desde ahi se puede imprimir a PDF).
     * Tambien exige sesion iniciada: lo protege la cadena del panel.
     */
    @GetMapping(value = "/manual", produces = "text/html;charset=UTF-8")
    public ResponseEntity<byte[]> verManual() throws IOException {
        Path archivo = Paths.get("").toAbsolutePath().resolve("manual/MANUAL-DE-DESARROLLO.html");
        if (!Files.isRegularFile(archivo)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/html;charset=UTF-8"))
                .body(Files.readAllBytes(archivo));
    }

    @GetMapping("/manual/descargar")
    public void descargar(Authentication auth, HttpServletResponse response) throws IOException {
        Path raiz = Paths.get("").toAbsolutePath();

        response.setContentType("application/zip");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"manual-proyecto-" + LocalDate.now() + ".zip\"");

        int incluidos = 0;
        try (ZipOutputStream zip = new ZipOutputStream(response.getOutputStream())) {
            for (String[] par : ARCHIVOS_DEL_MANUAL) {
                Path origen = raiz.resolve(par[0]);
                if (!Files.isRegularFile(origen)) {
                    continue;
                }
                zip.putNextEntry(new ZipEntry(par[1]));
                copiar(origen, zip);
                zip.closeEntry();
                incluidos++;
            }
        }
        log.info("Descarga del manual: usuario='{}' -> {} archivos",
                auth != null ? auth.getName() : "?", incluidos);
    }

    private void copiar(Path origen, OutputStream destino) throws IOException {
        byte[] buffer = new byte[64 * 1024];
        try (var in = Files.newInputStream(origen)) {
            int n;
            while ((n = in.read(buffer)) != -1) {
                destino.write(buffer, 0, n);
            }
        }
    }

    /**
     * Ruta: GET /bruno/descargar
     * ZIP de la coleccion Bruno (carpeta bruno/ completa: Auth + Noticias +
     * entorno) lista para abrir con "Open Collection".
     *
     * Detalle clave: antes de escribir cada archivo .env/.bru reemplaza el
     * valor de baseUrl por el app.base-url de la instancia que responde el
     * download. Quien descarga de la nube recibe la URL de Railway; quien
     * descarga del panel local recibe la IP de la LAN. Cero ediciones a mano.
     */
    @GetMapping("/bruno/descargar")
    public void descargarBruno(Authentication auth, HttpServletResponse response) throws IOException {
        Path carpeta = Paths.get("").toAbsolutePath().resolve("bruno");
        if (!Files.isDirectory(carpeta)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "coleccion bruno/ no encontrada");
            return;
        }
        response.setContentType("application/zip");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"bruno-noticias-" + LocalDate.now() + ".zip\"");

        int incluidos = 0;
        try (ZipOutputStream zip = new ZipOutputStream(response.getOutputStream());
             var walk = Files.walk(carpeta)) {
            List<Path> archivos = walk.filter(Files::isRegularFile).sorted().toList();
            for (Path f : archivos) {
                String dentro = "bruno/" + carpeta.relativize(f).toString().replace('\\', '/');
                String nombre = f.getFileName().toString();
                zip.putNextEntry(new ZipEntry(dentro));
                if (nombre.endsWith(".env") || nombre.endsWith(".bru")) {
                    String txt = Files.readString(f, StandardCharsets.UTF_8);
                    txt = txt.replaceAll("(?m)(baseUrl\\s*[:=]\\s*)\\S+", "$1" + basePublica);
                    zip.write(txt.getBytes(StandardCharsets.UTF_8));
                } else {
                    copiar(f, zip);
                }
                zip.closeEntry();
                incluidos++;
            }
        }
        log.info("Descarga coleccion Bruno: usuario='{}' -> {} archivos (baseUrl={})",
                auth != null ? auth.getName() : "?", incluidos, basePublica);
    }
}

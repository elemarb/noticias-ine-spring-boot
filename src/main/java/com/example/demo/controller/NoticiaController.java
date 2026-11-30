package com.example.demo.controller;

import com.example.demo.dto.NoticiaDTO;
import com.example.demo.dto.NoticiaRequestDTO;
import com.example.demo.service.NoticiaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

/**
 * Controlador REST para el módulo de Noticias.
 * Expone las rutas HTTP bajo la arquitectura REST vista en el curso:
 * - GET: Consultar todas o una por ID (HTTP 200)
 * - POST: Crear un nuevo recurso (HTTP 201 Created con cabecera Location)
 * - PUT: Actualizar un recurso existente (HTTP 200 OK)
 */
@RestController // Define que los métodos retornan datos JSON directamente en la respuesta HTTP
@RequestMapping("/api/noticias") // Prefijo de la ruta base del recurso
@CrossOrigin(origins = "*") // Habilita peticiones cruzadas (CORS) para clientes frontend
@Tag(name = "Noticias", description = "Endpoints para la administración y consulta de noticias")
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT",
        description = "Pega aqui el 'accessToken' que devuelve POST /api/auth/login (dura 900 s). "
                + "Swagger lo reenvia como 'Authorization: Bearer ...'. GET publico; POST=OPERADOR, PUT=SUPERVISOR, DELETE=ADMIN.")
public class NoticiaController {

        // Inyección de la capa de servicio
        private final NoticiaService noticiaService;

        // Constructor para inyección de dependencias
        public NoticiaController(NoticiaService noticiaService) {
                this.noticiaService = noticiaService;
        }

        /**
         * Endpoint GET para obtener la lista de todas las noticias.
         * URL: GET http://localhost:8080/api/noticias
         *
         * @return Lista de NoticiaDTO con código HTTP 200 OK
         */
        @GetMapping
        @Operation(summary = "Listar todas las noticias", description = "Devuelve todas las noticias registradas en la base de datos con id, titulo, contenido e img")
        @ApiResponses(value = {
                        @ApiResponse(responseCode = "200", description = "Lista de noticias obtenida exitosamente"),
                        @ApiResponse(responseCode = "500", description = "Error interno del servidor")
        })
        public ResponseEntity<List<NoticiaDTO>> listarNoticias() {
                List<NoticiaDTO> noticias = noticiaService.obtenerTodasLasNoticias();
                return ResponseEntity.ok(noticias);
        }

        /**
         * Endpoint GET para obtener una noticia específica por su ID.
         * URL de ejemplo: GET http://localhost:8080/api/noticias/18
         *
         * @param id Identificador numérico de la noticia
         * @return NoticiaDTO con código HTTP 200 OK (o 404 si no existe)
         */
        @GetMapping("/{id}")
        @Operation(summary = "Obtener una noticia por ID", description = "Devuelve la información de una noticia específica según su ID")
        @ApiResponses(value = {
                        @ApiResponse(responseCode = "200", description = "Noticia encontrada exitosamente"),
                        @ApiResponse(responseCode = "404", description = "No se encontró ninguna noticiass con el ID especificado")
        })
        public ResponseEntity<NoticiaDTO> obtenerPorId(
                        @Parameter(description = "ID de la noticia a consultar", example = "18") @PathVariable Integer id) {
                NoticiaDTO noticia = noticiaService.obtenerNoticiaPorId(id);
                return ResponseEntity.ok(noticia);
        }

        /**
         * Endpoint POST para registrar una nueva noticia.
         * Siguiendo la Clase 7 y 8 del curso:
         * - @Valid: Dispara la validación automática de Bean Validation
         * (@NotBlank, @Size).
         * - @RequestBody: Deserializa el cuerpo JSON de la petición HTTP en
         * NoticiaRequestDTO.
         * - Retorna código HTTP 201 (Created) con la cabecera 'Location' apuntando al
         * nuevo recurso.
         *
         * URL: POST http://localhost:8080/api/noticias
         *
         * @param request Datos de la noticia a crear
         * @return NoticiaDTO recién creado con código 201 Created y header Location
         */
        @PostMapping
        @SecurityRequirement(name = "bearerAuth") // Swagger muestra el candado: pide Bearer JWT
        @Operation(summary = "Crear una nueva noticia", description = "Registra una nueva noticia en la base de datos. Requiere titulo, contenido e imagen. AUTENTICACION: token JWT de un usuario con rol OPERADOR (o superior)")
        @ApiResponses(value = {
                        @ApiResponse(responseCode = "201", description = "Noticia creada exitosamente con cabecera Location"),
                        @ApiResponse(responseCode = "400", description = "Datos de entrada inválidos (faltan campos obligatorios)"),
                        @ApiResponse(responseCode = "401", description = "Sin token JWT valido (login primero en POST /api/auth/login)"),
                        @ApiResponse(responseCode = "403", description = "Token valido pero rol insuficiente: se exige OPERADOR")
        })
        public ResponseEntity<NoticiaDTO> crearNoticia(
                        @Valid @RequestBody NoticiaRequestDTO request // Valida los datos recibidos en el cuerpo JSON
        ) {
                // Llamamos al servicio para persistir la noticia
                NoticiaDTO noticiaCreada = noticiaService.crearNoticia(request);

                // Construimos la URI del nuevo recurso creado (ej: /api/noticias/{nuevoId})
                URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                                .path("/{id}")
                                .buildAndExpand(noticiaCreada.getId())
                                .toUri();

                // Retornamos 201 Created con el header Location y el cuerpo de la noticia
                // creada
                return ResponseEntity.created(location).body(noticiaCreada);
        }

        /**
         * Endpoint PUT para actualizar una noticia existente por su ID.
         * Siguiendo la Clase 7 y 8 del curso:
         * - @PathVariable id: Identifica qué noticia modificar.
         * - @Valid @RequestBody: Valida y extrae los nuevos datos.
         * - Retorna HTTP 200 OK con la noticia actualizada (o 404 si el ID no existe).
         *
         * URL de ejemplo: PUT http://localhost:8080/api/noticias/18
         *
         * @param id      Identificador de la noticia a modificar
         * @param request Nuevos datos a aplicar
         * @return NoticiaDTO actualizado con código HTTP 200 OK
         */
        @PutMapping("/{id}")
        @SecurityRequirement(name = "bearerAuth")
        @Operation(summary = "Actualizar una noticia existente", description = "Modifica los datos de una noticia específica identificada por su ID. AUTENTICACION: requiere rol SUPERVISOR (o ADMIN)")
        @ApiResponses(value = {
                        @ApiResponse(responseCode = "200", description = "Noticia actualizada exitosamente"),
                        @ApiResponse(responseCode = "400", description = "Datos de entrada inválidos"),
                        @ApiResponse(responseCode = "401", description = "Sin token JWT valido"),
                        @ApiResponse(responseCode = "403", description = "Rol insuficiente: se exige SUPERVISOR"),
                        @ApiResponse(responseCode = "404", description = "No se encontró la noticia con el ID especificado")
        })
        public ResponseEntity<NoticiaDTO> actualizarNoticia(
                        @Parameter(description = "ID de la noticia a modificar", example = "18") @PathVariable Integer id,
                        @Valid @RequestBody NoticiaRequestDTO request) {
                // Ejecutamos la actualización a través de la capa de servicio
                NoticiaDTO noticiaActualizada = noticiaService.actualizarNoticia(id, request);

                // Retornamos la respuesta HTTP 200 OK con los datos actualizados
                return ResponseEntity.ok(noticiaActualizada);
        }

        /**
         * Endpoint DELETE para eliminar una noticia por su ID.
         * URL de ejemplo: DELETE http://localhost:8080/api/noticias/18
         *
         * @param id Identificador de la noticia a eliminar
         * @return Respuesta HTTP 204 No Content (o 404 si el ID no existe)
         */
        @DeleteMapping("/{id}")
        @SecurityRequirement(name = "bearerAuth")
        @Operation(summary = "Eliminar una noticia", description = "Elimina definitivamente la noticia identificada por su ID. AUTENTICACION: requiere rol ADMIN")
        @ApiResponses(value = {
                        @ApiResponse(responseCode = "204", description = "Noticia eliminada exitosamente"),
                        @ApiResponse(responseCode = "401", description = "Sin token JWT valido"),
                        @ApiResponse(responseCode = "403", description = "Rol insuficiente: se exige ADMIN"),
                        @ApiResponse(responseCode = "404", description = "No se encontró la noticia con el ID especificado")
        })
        public ResponseEntity<Void> eliminarNoticia(
                        @Parameter(description = "ID de la noticia a eliminar", example = "18") @PathVariable Integer id) {
                noticiaService.eliminarPorId(id);
                // 204 No Content: respuesta estándar tras un borrado existoso
                return ResponseEntity.noContent().build();
        }
}

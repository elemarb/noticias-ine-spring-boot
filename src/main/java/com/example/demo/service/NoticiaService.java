package com.example.demo.service;

import com.example.demo.dto.NoticiaDTO;
import com.example.demo.dto.NoticiaRequestDTO;
import com.example.demo.exception.RecursoNoEncontradoException;
import com.example.demo.model.Noticia;
import com.example.demo.repository.NoticiaRepository;
import com.example.demo.util.SanitizadorHtml;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Capa de Lógica de Negocio (Service) para Noticias.
 * 
 * NOTA DE DISEÑO (Sin interfaces innecesarias):
 * En aplicaciones monolíticas donde no se requiere intercambiar múltiples implementaciones
 * (por ejemplo, guardar en memoria o en la nube simultáneamente), la clase de servicio
 * se define directamente con la anotación @Service, eliminando el boilerplate de
 * "interface NoticiaService" e "implements NoticiaServiceImpl".
 */
@Service // Registra la clase como un componente de servicio administrado por el contenedor de Spring
public class NoticiaService {

    // Dependencia del repositorio inyectada para interactuar con MySQL
    private final NoticiaRepository noticiaRepository;

    // Servicio de eventos: publica noticia.creada a la cola de RabbitMQ (Fase 8)
    private final NoticiaEventosService eventosService;

    // Inyección de dependencias recomendada por constructor (sin usar @Autowired en atributos)
    public NoticiaService(NoticiaRepository noticiaRepository,
                          NoticiaEventosService eventosService) {
        this.noticiaRepository = noticiaRepository;
        this.eventosService = eventosService;
    }

    /**
     * Obtiene la lista completa de todas las noticias registradas y las convierte a DTOs.
     *
     * @return Lista de NoticiaDTO con solo los campos públicos (id, titulo, contenido, img)
     */
    @Transactional(readOnly = true) // Consulta optimizada para solo lectura en la base de datos
    public List<NoticiaDTO> obtenerTodasLasNoticias() {
        // Ejecuta internamente: SELECT * FROM noticias ORDER BY id DESC (mas nuevas primero)
        List<Noticia> listaEntidades = noticiaRepository.findAllByOrderByIdDesc();

        // Mapea funcionalmente cada entidad Noticia a NoticiaDTO usando la Stream API de Java
        return listaEntidades.stream()
                .map(this::convertirADTO)
                .collect(Collectors.toList());
    }

    /**
     * Busca una noticia por su identificador primario (ID).
     * Si no existe, lanza RecursoNoEncontradoException (capturada por GlobalExceptionHandler -> 404).
     *
     * @param id Identificador numérico de la noticia
     * @return NoticiaDTO correspondiente al ID solicitado
     */
    @Transactional(readOnly = true)
    public NoticiaDTO obtenerNoticiaPorId(Integer id) {
        // Busca por ID o lanza la excepción personalizada si el Optional está vacío
        Noticia noticia = noticiaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No se encontró ninguna noticia con el ID: " + id
                ));

        return convertirADTO(noticia);
    }

    /**
     * Registra y persiste una nueva noticia en la base de datos.
     * Método transaccional de escritura.
     *
     * @param request Datos validados de la noticia a crear
     * @return NoticiaDTO con su nuevo ID autogenerado por MySQL
     */
    @Transactional // Transacción atómica de escritura: realiza COMMIT si todo sale bien o ROLLBACK si falla
    public NoticiaDTO crearNoticia(NoticiaRequestDTO request) {
        // 1. Determinamos la fecha: si no viene en el JSON, asignamos la fecha de hoy (formato YYYY-MM-DD)
        String fechaRegistro = (request.getFecha() != null && !request.getFecha().trim().isEmpty())
                ? request.getFecha().trim()
                : LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));

        // 2. Determinamos el texto completo: si viene vacío, asignamos el mismo contenido breve
        String textoCompleto = (request.getTexto() != null && !request.getTexto().trim().isEmpty())
                ? request.getTexto().trim()
                : request.getContenido().trim();

        // 3. Construimos la entidad Noticia a partir del DTO recibido aplicando valores por defecto.
        //    OJO: contenido y texto pasan por el sanitizer OWASP porque la vista "Ver" del
        //    frontend los pinta como HTML (th:utext); así se descarta cualquier XSS almacenado.
        Noticia nuevaNoticia = Noticia.builder()
                .titulo(request.getTitulo().trim())
                .contenido(SanitizadorHtml.rico(request.getContenido().trim()))
                .texto(SanitizadorHtml.rico(textoCompleto))
                .img(request.getImg().trim())
                .fecha(fechaRegistro)
                .sw(1)       // Valor inicial por defecto (1 = visible/activo)
                .band(0)     // Bandera por defecto
                .etiq(0)     // Etiqueta por defecto
                .ende(0)     // Variable técnica por defecto
                .ods(0)      // ODS por defecto
                .odsnew(0)   // ODS nuevo por defecto
                .build();

        // 4. Guardamos la nueva entidad en la base de datos (INSERT INTO noticias ...)
        Noticia noticiaGuardada = noticiaRepository.save(nuevaNoticia);

        // 5. Publicamos el evento a la cola (el consumidor envia el aviso; nunca rompe la creacion)
        eventosService.publicarCreacion(noticiaGuardada);

        // 6. Convertimos y retornamos el DTO de la noticia guardada con su nuevo ID generado
        return convertirADTO(noticiaGuardada);
    }

    /**
     * Actualiza una noticia existente en la base de datos.
     * Método transaccional de modificación.
     *
     * @param id Identificador de la noticia a actualizar
     * @param request Nuevos datos a guardar
     * @return NoticiaDTO con los datos actualizados
     */
    @Transactional // Transacción de escritura
    public NoticiaDTO actualizarNoticia(Integer id, NoticiaRequestDTO request) {
        // 1. Buscamos primero si la noticia existe por su ID; si no, lanza 404
        Noticia noticiaExistente = noticiaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No se puede actualizar. No se encontró la noticia con el ID: " + id
                ));

        // 2. Modificamos los campos con los nuevos valores recibidos
        //    (el contenido/texto HTML se sanea antes de persistir)
        noticiaExistente.setTitulo(request.getTitulo().trim());
        noticiaExistente.setContenido(SanitizadorHtml.rico(request.getContenido().trim()));
        noticiaExistente.setImg(request.getImg().trim());

        // Si se envió un texto nuevo lo actualizamos; si no, conservamos el contenido
        if (request.getTexto() != null && !request.getTexto().trim().isEmpty()) {
            noticiaExistente.setTexto(SanitizadorHtml.rico(request.getTexto().trim()));
        }

        // Si se envió una fecha nueva la actualizamos
        if (request.getFecha() != null && !request.getFecha().trim().isEmpty()) {
            noticiaExistente.setFecha(request.getFecha().trim());
        }

        // 3. Guardamos los cambios en la base de datos (UPDATE noticias SET ... WHERE id = ?)
        Noticia noticiaActualizada = noticiaRepository.save(noticiaExistente);

        // 4. Retornamos el DTO con los datos actualizados
        return convertirADTO(noticiaActualizada);
    }

    /**
     * Método auxiliar privado para transformar la entidad Noticia a NoticiaDTO.
     *
     * @param noticia La entidad proveniente de la base de datos
     * @return El objeto NoticiaDTO listo para enviarse por HTTP
     */
    private NoticiaDTO convertirADTO(Noticia noticia) {
        return NoticiaDTO.builder()
                .id(noticia.getId())               // Mapea el ID
                .titulo(noticia.getTitulo())       // Mapea el Título
                .contenido(noticia.getContenido()) // Mapea el Contenido
                .img(noticia.getImg())             // Mapea la Imagen
                .build();
    }

    // ===================================================================
    // MÉTODOS PARA EL FRONTEND DE PLANTILLAS HTML (manipulan la ENTIDAD completa,
    // no solo los 4 campos públicos del DTO de la API REST)
    // ===================================================================

    /**
     * Devuelve la lista completa de entidades Noticia (todas las columnas),
     * ordenadas por ID DESCENDENTE (las mas nuevas primero).
     * La usa la vista de listado del panel administrativo.
     */
    @Transactional(readOnly = true)
    public List<Noticia> listarEntidades() {
        return noticiaRepository.findAllByOrderByIdDesc();
    }

    /**
     * Busca entidades cuyo título contenga el texto indicado (filtro de búsqueda de la vista).
     * Si el texto viene vacío o nulo, devuelve todas (comportamiento de "listar todo").
     * Ambos casos ordenan por ID de mayor a menor.
     */
    @Transactional(readOnly = true)
    public List<Noticia> buscarPorTitulo(String texto) {
        if (texto == null || texto.trim().isEmpty()) {
            return noticiaRepository.findAllByOrderByIdDesc();
        }
        return noticiaRepository.findByTituloContainingIgnoreCaseOrderByIdDesc(texto.trim());
    }

    /**
     * Obtiene la ENTIDAD completa por su ID (para precargar el formulario de edición).
     */
    @Transactional(readOnly = true)
    public Noticia obtenerEntidadPorId(Integer id) {
        return noticiaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No se encontró ninguna noticia con el ID: " + id
                ));
    }

    /**
     * Guarda o actualiza una entidad Noticia directamente (la usa el formulario web).
     * Si la entidad trae ID -> UPDATE; si viene sin ID -> INSERT.
     *
     * PUNTO ÚNICO DE SANEADO: contenido y texto vienen del editor WYSIWYG y se
     * limpian con la política OWASP (elimina <script>, handlers on*, iframes,
     * CSS malicioso...) antes de escribir en MySQL; y 'enlace' no podrá usar
     * esquemas javascript:/data:.
     */
    @Transactional
    public Noticia guardarEntidad(Noticia noticia) {
        boolean esNueva = noticia.getId() == null; // panel: CREATE si llega sin id
        noticia.setContenido(SanitizadorHtml.rico(noticia.getContenido()));
        noticia.setTexto(SanitizadorHtml.rico(noticia.getTexto()));
        noticia.setEnlace(SanitizadorHtml.enlace(noticia.getEnlace()));
        Noticia guardada = noticiaRepository.save(noticia);
        if (esNueva) {
            // Solo se avisa al CREAR (editar/borrar no generan correo): evento a la cola
            eventosService.publicarCreacion(guardada);
        }
        return guardada;
    }

    /**
     * Elimina una noticia por su ID (completa las operaciones CRUD del frontend).
     * Verifica primero la existencia para poder lanzar 404 si no existe.
     */
    @Transactional
    public void eliminarPorId(Integer id) {
        if (!noticiaRepository.existsById(id)) {
            throw new RecursoNoEncontradoException(
                    "No se puede eliminar. No se encontró la noticia con el ID: " + id
            );
        }
        noticiaRepository.deleteById(id); // DELETE FROM noticias WHERE id = ?
    }
}

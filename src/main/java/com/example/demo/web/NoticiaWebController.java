package com.example.demo.web;

import com.example.demo.model.Noticia;
import com.example.demo.service.NoticiaService;
import com.example.demo.web.form.NoticiaForm;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Controlador MVC del módulo "Noticias" del frontend de plantillas.
 * Ofrece el CRUD completo servido como páginas HTML (sin JavaScript fetch):
 *
 * GET  /noticias            -> LISTAR (Read) con filtro de búsqueda ?q=
 * GET  /noticias/nuevo      -> formulario de CREACIÓN (Create)
 * POST /noticias            -> guardar noticia nueva (Create)
 * GET  /noticias/{id}       -> detalle de una noticia (Read)
 * GET  /noticias/{id}/editar-> formulario de EDICIÓN precargado (Update)
 * POST /noticias            -> guardar edición (el id viaja oculto en el form) (Update)
 * POST /noticias/{id}/eliminar -> ELIMINAR (Delete) con confirmación JS simple
 */
@Controller // Devuelve nombres de vistas HTML (no JSON como el @RestController de /api/noticias)
@RequestMapping("/noticias") // Prefijo de todas las rutas del módulo web
public class NoticiaWebController {

    private final NoticiaService noticiaService;

    public NoticiaWebController(NoticiaService noticiaService) {
        this.noticiaService = noticiaService;
    }

    /**
     * LISTAR: plantilla noticias/lista.html con la tabla de noticias.
     * El parámetro opcional ?q= activa la búsqueda por título.
     */
    @GetMapping
    public String listar(
            @RequestParam(value = "q", required = false) String consulta,
            Model model) {
        // Atributo 'noticias': accesible en la plantilla con ${noticias} / th:each
        model.addAttribute("noticias", noticiaService.buscarPorTitulo(consulta));
        model.addAttribute("consulta", consulta == null ? "" : consulta);
        return "noticias/lista";
    }

    /**
     * Formulario de NUEVA noticia: se envía un NoticiaForm vacío a la vista
     * para que los inputs con th:field arranquen en blanco.
     */
    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        if (!model.containsAttribute("noticiaForm")) {
            model.addAttribute("noticiaForm", new NoticiaForm());
        }
        return "noticias/formulario";
    }

    /**
     * DETALLE: muestra todas las columnas de una noticia (plantilla noticias/detalle.html).
     */
    @GetMapping("/{id}")
    public String detalle(@PathVariable Integer id, Model model) {
        model.addAttribute("noticia", noticiaService.obtenerEntidadPorId(id));
        return "noticias/detalle";
    }

    /**
     * Formulario de EDICIÓN: carga la entidad, la copia a un NoticiaForm
     * (form-backing object) y la envía a la misma plantilla 'formulario'.
     */
    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Integer id, Model model) {
        if (!model.containsAttribute("noticiaForm")) {
            model.addAttribute("noticiaForm", mapearDesdeEntidad(noticiaService.obtenerEntidadPorId(id)));
        }
        return "noticias/formulario";
    }

    /**
     * GUARDAR (Create u Update): Spring vincula los campos del POST al NoticiaForm,
     * ejecuta @Valid y deja los errores de validación en el BindingResult.
     *
     * - Si hay errores -> se re-renderiza el formulario SIN perder lo escrito.
     * - Si es válido   -> se guarda y se hace REDIRECT (patrón Post/Redirect/Get).
     */
    @PostMapping("/guardar")
    public String guardar(
            @Valid @ModelAttribute("noticiaForm") NoticiaForm form,
            BindingResult resultados,
            RedirectAttributes flash) {

        // 1. Re-validación: si algún campo falla, volvemos al formulario (no se toca la BD)
        if (resultados.hasErrors()) {
            return "noticias/formulario";
        }

        // 2. Determinar si es creación (sin id) o actualización (con id)
        Noticia noticia;
        if (form.getId() == null) {
            noticia = new Noticia(); // INSERT: Hibernate generará el id autoincremental
        } else {
            noticia = noticiaService.obtenerEntidadPorId(form.getId()); // UPDATE: carga la existente
        }

        // 3. Copiar los campos editados de la entidad desde el formulario
        noticia.setTitulo(form.getTitulo().trim());
        noticia.setContenido(form.getContenido().trim());
        noticia.setImg(form.getImg().trim());
        noticia.setEnlace(form.getEnlace());
        noticia.setArchivo(form.getArchivo());
        noticia.setCarpeta(form.getCarpeta());

        // Regla de negocio: si el texto largo viene vacío, se rellena con el contenido breve
        String texto = (form.getTexto() != null && !form.getTexto().trim().isEmpty())
                ? form.getTexto().trim()
                : form.getContenido().trim();
        noticia.setTexto(texto);

        // Regla de negocio: sin fecha indicada -> fecha de hoy (YYYY-MM-DD)
        String fecha = (form.getFecha() != null && !form.getFecha().trim().isEmpty())
                ? form.getFecha().trim()
                : LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        noticia.setFecha(fecha);

        // Estado de visibilidad (el <select> del form siempre envía 1 o 0)
        noticia.setSw(form.getSw() != null ? form.getSw() : 1);

        // Valores por defecto SOLO en noticias nuevas (las técnicas de la tabla 'ine.noticias')
        if (form.getId() == null) {
            noticia.setBand(0);
            noticia.setEtiq(0);
            noticia.setEnde(0);
            noticia.setOds(0);
            noticia.setOdsnew(0);
        }

        // 4. Persistencia (save = INSERT o UPDATE según exista el id)
        noticiaService.guardarEntidad(noticia);

        // 5. Mensaje flash (vive solo hasta la siguiente petición) + PRG: redirigir al listado
        flash.addFlashAttribute("mensajeExito",
                form.getId() == null
                        ? "Noticia creada correctamente."
                        : "Noticia actualizada correctamente.");
        return "redirect:/noticias";
    }

    /**
     * ELIMINAR: los formularios HTML nativos solo soportan GET/POST, por eso el
     * borrado se dispara con POST a esta ruta (el botón "Eliminar" de la tabla
     * envía este mini-formulario con confirmación JavaScript).
     */
    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Integer id, RedirectAttributes flash) {
        noticiaService.eliminarPorId(id); // Lanza 404 web -> WebExceptionHandler
        flash.addFlashAttribute("mensajeExito", "Noticia eliminada correctamente.");
        return "redirect:/noticias";
    }

    /**
     * Convierte la entidad JPA completa al formulario para precargar la edición.
     */
    private NoticiaForm mapearDesdeEntidad(Noticia n) {
        NoticiaForm form = new NoticiaForm();
        form.setId(n.getId());
        form.setTitulo(n.getTitulo());
        form.setContenido(n.getContenido());
        form.setTexto(n.getTexto());
        form.setEnlace(n.getEnlace());
        form.setArchivo(n.getArchivo());
        form.setCarpeta(n.getCarpeta());
        form.setImg(n.getImg());
        form.setFecha(n.getFecha());
        form.setSw(n.getSw());
        return form;
    }
}

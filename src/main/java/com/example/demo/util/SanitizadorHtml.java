package com.example.demo.util;

import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;

import java.util.regex.Pattern;

/**
 * Utilidad de SANEADO HTML del lado del servidor (OWASP Java HTML Sanitizer).
 *
 * ¿Por qué hace falta?
 * - El panel guarda HTML real de un editor WYSIWYG (negritas, listas, enlaces, imágenes)
 *   y la vista "Ver" lo imprime con th:utext (sin escapar). Sin filtro, un editor
 *   malintencionado podría almacenar <script>, onerror=... o href="javascript:..."
 *   y ejecutar código en el navegador de quien vea la noticia (XSS almacenado).
 * - Este sanitizer es una "lista blanca": conserva solo etiquetas/atributos de formato
 *   web seguros y elimina todo lo demás ANTES de tocar la base de datos.
 *   Trix limpia al pegar, pero el navegador del usuario NO es una frontera de seguridad:
 *   la defensa real es esta (cualquiera puede hacer POST directos a /noticias/guardar).
 */
public final class SanitizadorHtml {

    // Evita instanciar la clase: solo tiene métodos estáticos
    private SanitizadorHtml() {
    }

    /** Patrones de CSS malicioso históricos (IE expression(), behaviors, @import, url(javascript:)) */
    private static final Pattern CSS_PELIGROSO = Pattern.compile(
            "(?i)(expression\\s*\\(|javascript\\s*:|vbscript\\s*:|behaviou?r\\s*:|@import|url\\s*\\(\\s*[\"']?\\s*(javascript|vbscript|data)\\s*:)");

    /** Esquemas de URL que ejecutan código en lugar de navegar */
    private static final Pattern ESQUEMA_PELIGROSO = Pattern.compile(
            "(?i)^\\s*(javascript|vbscript|data)\\s*:");

    /**
     * Política de HTML "rico" para campos de contenido web:
     * - Formato de texto: párrafos, saltos, encabezados, negrita/cursiva/subrayado, etc.
     * - Listas, citas, bloques de código y tablas (el contenido heredado de la web del INE
     *   viene de un editor CKEditor con <table>, <span style=...>, etc.).
     * - Enlaces <a href> solo a http/https/mailto/tel o rutas relativas, con rel="nofollow".
     * - Imágenes <img src alt width height> con las mismas restricciones de protocolo.
     * - Atributos de presentación (class/style/align/target) solo si el CSS es seguro.
     * Todo lo no listado (script, iframe, on* handlers, form...) se elimina.
     */
    public static final PolicyFactory POLIZA_RICA = new HtmlPolicyBuilder()
            .allowElements(
                    // Estructura de párrafos y secciones
                    "p", "br", "hr", "div", "span",
                    "h1", "h2", "h3", "h4", "h5", "h6",
                    // Formato en línea
                    "strong", "b", "em", "i", "u", "s", "sub", "sup", "mark", "small",
                    "blockquote", "pre", "code",
                    // Listas
                    "ul", "ol", "li", "dl", "dt", "dd",
                    // Tablas (contenido histórico del sitio)
                    "table", "thead", "tbody", "tfoot", "tr", "td", "th", "caption",
                    // Figuras e imágenes del editor
                    "figure", "figcaption", "img", "a")
            .allowAttributes("class", "align", "target").globally()
            // El atributo style solo pasa si no contiene CSS peligroso
            .allowAttributes("style").matching(css -> !CSS_PELIGROSO.matcher(css).find()).globally()
            .allowAttributes("href").onElements("a")
            .allowAttributes("src", "alt", "width", "height").onElements("img")
            // Los href/src solo pueden usar estos esquemas (las rutas relativas, sin
            // esquema —como 'noticias/foto.jpg'— están permitidas por defecto)
            .allowUrlProtocols("http", "https", "mailto", "tel")
            // Buenas prácticas SEO/seguridad para los enlaces salientes
            .requireRelNofollowOnLinks()
            .toFactory();

    /**
     * Limpia un campo de contenido HTML (titulo no: se pinta escapado con th:text).
     *
     * @param html Valor crudo venido del editor WYSIWYG o de la API
     * @return El HTML seguro listo para persistir (null/blank se devuelven igual)
     */
    public static String rico(String html) {
        if (html == null || html.isBlank()) {
            return html;
        }
        return POLIZA_RICA.sanitize(html);
    }

    /**
     * Valida un campo de URL/enlace puro (no HTML): rechaza esquemas que ejecutan
     * código como javascript:, vbscript: o data:.
     *
     * @param url Valor del enlace
     * @return La URL recortada, o null si está vacía o es peligrosa
     */
    public static String enlace(String url) {
        if (url == null) {
            return null;
        }
        String limpio = url.trim();
        if (limpio.isEmpty() || ESQUEMA_PELIGROSO.matcher(limpio).find()) {
            return null;
        }
        return limpio;
    }
}

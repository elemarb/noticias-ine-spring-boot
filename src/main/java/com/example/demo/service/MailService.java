package com.example.demo.service;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import com.example.demo.model.Noticia;

import java.nio.charset.StandardCharsets;

/**
 * MailService: avisa por correo cuando nace una noticia (Clase 13 aplicada).
 *
 * - El cuerpo del mail se renderiza con una PLANTILLA HTML (la misma tecnologia
 *   del frontend: plantillas del motor HTML se puede usar fuera del navegador).
 * - Corre con @Async: el POST que crea la noticia NO espera al SMTP; el aviso
 *   sale por detras y un correo caido NUNCA rompe la operacion (try/catch + log).
 * - El destino de desarrollo es Papercut SMTP (localhost:25): intercepta el
 *   mensaje y lo muestra en su ventana sin salir a internet.
 */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final JavaMailSender mailSender;
    private final SpringTemplateEngine templateEngine;

    private final boolean habilitado;
    private final String remitente;
    private final String destinatario;
    private final String baseUrl;

    public MailService(JavaMailSender mailSender,
                       SpringTemplateEngine templateEngine,
                       @Value("${app.mail.enabled}") boolean habilitado,
                       @Value("${app.mail.from}") String remitente,
                       @Value("${app.mail.to}") String destinatario,
                       @Value("${app.base-url}") String baseUrl) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.habilitado = habilitado;
        this.remitente = remitente;
        this.destinatario = destinatario;
        this.baseUrl = baseUrl;
    }

    /**
     * Envia el aviso de "nueva noticia".
     *
     * ANTES (Fase 7): se llamaba directo con @Async desde el service.
     * AHORA (Fase 8): lo invoca el consumidor de la cola SIN @Async y SIN
     * tragarse la excepcion — asi, si el SMTP falla, el error viaja al
     * framework AMQP y dispara los reintentos/dead-letter declarados en
     * application.properties. El hilo HTTP del usuario nunca espera al mail.
     */
    public void notificarNuevaNoticia(Noticia noticia) {
        if (!habilitado || noticia == null) {
            return;
        }
        try {
            // 1. Armar el HTML a partir de la plantilla templates/emails/noticia-creada.html
            Context contexto = new Context();
            contexto.setVariable("noticia", noticia);
            contexto.setVariable("baseUrl", baseUrl);
            String html = templateEngine.process("emails/noticia-creada", contexto);

            // 2. Mensaje MIME multipart-capaz con charset UTF-8 (los acentos!)
            MimeMessage mensaje = mailSender.createMimeMessage();
            MimeMessageHelper helper =
                    new MimeMessageHelper(mensaje, true, StandardCharsets.UTF_8.name());
            helper.setFrom(remitente);
            helper.setTo(destinatario.split(","));
            helper.setSubject("[INE] Nueva noticia publicada: " + noticia.getTitulo());
            helper.setText(html, true);

            // 3. Entregar al SMTP configurado (Papercut en localhost:25)
            mailSender.send(mensaje);
            log.info("✉️ Aviso por correo enviado a {} por la noticia id={}",
                    destinatario, noticia.getId());

        } catch (Exception ex) {
            // Re-lanzamos: el CONSUMIDOR de la cola debe enterarse para reintentar
            log.warn("Fallo el envio de aviso de la noticia id={}: {}",
                    noticia.getId(), ex.getMessage());
            throw new IllegalStateException("Aviso por correo falló", ex);
        }
    }
}

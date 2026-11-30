package com.example.demo.listener;

import com.example.demo.dto.NoticiaCreadaEvento;
import com.example.demo.model.Noticia;
import com.example.demo.repository.NoticiaRepository;
import com.example.demo.service.MailService;
import org.slf4j.Logger;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import static com.example.demo.config.RabbitConfig.COLA_CREADA;

/**
 * Consumidor del evento noticia.creada (Clases 13/14): lee de la cola
 * y reacciona (envia el aviso de correo). Si el correo falla, la excepcion
 * viaja al framework: reintentos 3x (backoff 2s, x2) y, agotados, el mensaje
 * va a la DLQ noticias.creada.dlq (configuracion en application.properties).
 *
 * Este listener es la contracara de NoticiaEventosService: el productor
 * NO conoce al consumidor; se pueden agregar mas consumidores sin tocar el CRUD.
 */
@Component
public class NoticiaAvisoListener {

    private static final Logger log = org.slf4j.LoggerFactory.getLogger(NoticiaAvisoListener.class);

    private final NoticiaRepository noticias;
    private final MailService mail;

    public NoticiaAvisoListener(NoticiaRepository noticias, MailService mail) {
        this.noticias = noticias;
        this.mail = mail;
    }

    @RabbitListener(queues = COLA_CREADA)
    public void alCreado(NoticiaCreadaEvento evento) {
        log.info("Consumido evento de cola: id={} titulo='{}'", evento.getId(), evento.getTitulo());

        // Se vuelve a leer la noticia de la BD (fuente de verdad) y se avisa por correo.
        // Si ya fue eliminada entre tanto, no se hace nada (mensaje procesado = ack).
        Noticia noticia = noticias.findById(evento.getId()).orElse(null);
        if (noticia == null) {
            log.warn("Evento para noticia id={} que ya no existe; se descarta con ack", evento.getId());
            return;
        }
        mail.notificarNuevaNoticia(noticia);   // lanza AQUI la excepcion si el SMTP cae
    }
}

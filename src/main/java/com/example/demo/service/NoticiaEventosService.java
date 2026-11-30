package com.example.demo.service;

import com.example.demo.dto.NoticiaCreadaEvento;
import com.example.demo.model.Noticia;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import static com.example.demo.config.RabbitConfig.*;

/**
 * Productor de eventos de noticias (Clase 13):
 * tras crear una noticia, se publica el evento en el exchange con la routing
 * key "noticia.creada"; el binding lo enruta a la cola noticias.creada.
 * El HTTP del usuario NO espera al consumidor: publicar es casi gratis
 * (~1 ms) y se devuelve la respuesta al instante.
 */
@Service
public class NoticiaEventosService {

    private static final Logger log = LoggerFactory.getLogger(NoticiaEventosService.class);

    private final RabbitTemplate rabbit;

    public NoticiaEventosService(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    public void publicarCreacion(Noticia noticia) {
        NoticiaCreadaEvento evento =
                new NoticiaCreadaEvento(noticia.getId(), noticia.getTitulo(), noticia.getFecha());
        try {
            rabbit.convertAndSend(EXCHANGE_NOTICIAS, ROUTING_CREADA, evento);
            log.info("Evento noticia.creada publicado a la cola {} (id={})", COLA_CREADA, evento.getId());
        } catch (Exception ex) {
            // La publicacion es ACCESORIA: sin broker, la noticia se creo igual
            // (el aviso simplemente no sale hasta que RabbitMQ vuelva a estar arriba)
            log.warn("RabbitMQ no disponible, no se publico el evento de la noticia id={}: {}",
                    noticia.getId(), ex.getMessage());
        }
    }
}

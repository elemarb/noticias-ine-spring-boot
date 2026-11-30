package com.example.demo.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topologia de colas del proyecto (Clases 13 y 14 del curso):
 *
 *   productor (NoticiaService)
 *        │ publica { "evento":"noticia.creada", ... }
 *        ▼
 *   noticias.exchange (direct) ──routing key "noticia.creada"──▶  cola noticias.creada
 *                                                                     │ consumidor: NoticiaAvisoListener
 *                                                                     │  (envia el aviso por correo)
 *                                                            si falla tras 3 reintentos
 *                                                                     ▼
 *   noticias.dlx (direct) ──routing key "muerto"──▶  cola noticias.creada.dlq  (dead-letter)
 *
 * El dead-letter hace visible el "mensaje envenenado": en la consola
 * localhost:15672 se ve la cola DLQ con el mensaje que nadie pudo procesar,
 * en vez de desaparecer silenciosamente.
 */
@Configuration // el autoconfigure del starter registra @EnableRabbit y el container factory
public class RabbitConfig {

    public static final String EXCHANGE_NOTICIAS   = "noticias.exchange";
    public static final String EXCHANGE_MUERTES    = "noticias.dlx";
    public static final String COLA_CREADA         = "noticias.creada";
    public static final String COLA_CREADA_DLQ     = "noticias.creada.dlq";
    public static final String ROUTING_CREADA      = "noticia.creada";
    public static final String ROUTING_MUERTO      = "muerto";

    // ---- Exchange principal y de muertes ----
    @Bean
    public DirectExchange noticiasExchange() {
        return new DirectExchange(EXCHANGE_NOTICIAS, true, false);
    }

    @Bean
    public DirectExchange muertesExchange() {
        return new DirectExchange(EXCHANGE_MUERTES, true, false);
    }

    // ---- Cola sana: declarada con sus "argumentos de muerte" ----
    @Bean
    public Queue colaCreada() {
        return QueueBuilder.durable(COLA_CREADA)
                .deadLetterExchange(EXCHANGE_MUERTES)   // x-dead-letter-exchange
                .deadLetterRoutingKey(ROUTING_MUERTO)   // x-dead-letter-routing-key
                .build();
    }

    @Bean
    public Binding bindingCreada() {
        return BindingBuilder.bind(colaCreada()).to(noticiasExchange()).with(ROUTING_CREADA);
    }

    // ---- Cola dead-letter (donca caen los que agotaron reintentos) ----
    @Bean
    public Queue colaCreadaDlq() {
        return QueueBuilder.durable(COLA_CREADA_DLQ).build();
    }

    @Bean
    public Binding bindingDlq() {
        return BindingBuilder.bind(colaCreadaDlq()).to(muertesExchange()).with(ROUTING_MUERTO);
    }

    /**
     * Fabrica de conexiones con cache. Se declara explicitamente por
     * compatibilidad de modularidad en Spring Boot 4: si el autoconfigure
     * clasico esta presente (@ConditionalOnMissingBean) cede; si no, esta
     * lectura de spring.rabbitmq.* garantiza que el bean existe igualmente.
     */
    @Bean
    @ConditionalOnMissingBean(ConnectionFactory.class)
    public ConnectionFactory connectionFactory(
            @Value("${spring.rabbitmq.host}") String host,
            @Value("${spring.rabbitmq.port}") int port,
            @Value("${spring.rabbitmq.username}") String user,
            @Value("${spring.rabbitmq.password}") String pass) {
        CachingConnectionFactory cf = new CachingConnectionFactory(host, port);
        cf.setUsername(user);
        cf.setPassword(pass);
        return cf;
    }

    /**
     * Convierte los objetos a JSON dentro del mensaje (en vez de la
     * serializacion Java nativa): los mensajes que se ven en la consola
     * 15672 son legibles y cualquier consumidor no-Java podria leerlos.
     */
    @Bean
    public Jackson2JsonMessageConverter conversorJson() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory cf, Jackson2JsonMessageConverter conversor) {
        RabbitTemplate template = new RabbitTemplate(cf);
        template.setMessageConverter(conversor);
        return template;
    }
}

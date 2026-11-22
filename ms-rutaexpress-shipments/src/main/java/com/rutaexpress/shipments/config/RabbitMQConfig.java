package com.rutaexpress.shipments.config;

import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// configuración del PRODUCTOR RabbitMQ: nombres centralizados y los exchanges donde publica shipments
// las colas, DLQ y bindings los declara el consumidor (ms-rutaexpress-notify)
@Configuration
public class RabbitMQConfig {

    // exchanges (mismos nombres y tipo que en notify; caso, sección 8)
    public static final String DIRECT_EXCHANGE = "cmd.direct";
    public static final String TOPIC_EXCHANGE = "cmd.topic";

    // routing keys que usa shipments
    public static final String RK_EMAIL_PREFIX = "email.";                       // email.aceptado, email.en_ruta... (topic email.*)
    public static final String RK_WAREHOUSE_CREATE = "warehouse.ticket.create";  // topic warehouse.#
    public static final String RK_WAREHOUSE_CANCEL = "warehouse.ticket.cancel";  // topic warehouse.#
    public static final String RK_LABEL_GEN = "label.gen";                       // direct (key exacta)

    // tipos de mensaje (propiedad "type" del mensaje AMQP)
    public static final String TYPE_EMAIL = "shipment.email";
    public static final String TYPE_TICKET = "shipment.warehouse-ticket";
    public static final String TYPE_LABEL = "shipment.label";

    // exchange direct (directo): durable, no se borra solo. Declararlo igual que el consumidor no cambia nada si ya existe
    @Bean
    public DirectExchange directExchange() {
        return new DirectExchange(DIRECT_EXCHANGE, true, false);
    }

    // exchange topic (por patrón): durable, no se borra solo
    @Bean
    public TopicExchange topicExchange() {
        return new TopicExchange(TOPIC_EXCHANGE, true, false);
    }
}

package com.rutaexpress.shipments.messaging;

import static com.rutaexpress.shipments.config.RabbitMQConfig.DIRECT_EXCHANGE;
import static com.rutaexpress.shipments.config.RabbitMQConfig.RK_EMAIL_PREFIX;
import static com.rutaexpress.shipments.config.RabbitMQConfig.RK_LABEL_GEN;
import static com.rutaexpress.shipments.config.RabbitMQConfig.RK_WAREHOUSE_CANCEL;
import static com.rutaexpress.shipments.config.RabbitMQConfig.RK_WAREHOUSE_CREATE;
import static com.rutaexpress.shipments.config.RabbitMQConfig.TOPIC_EXCHANGE;
import static com.rutaexpress.shipments.config.RabbitMQConfig.TYPE_EMAIL;
import static com.rutaexpress.shipments.config.RabbitMQConfig.TYPE_LABEL;
import static com.rutaexpress.shipments.config.RabbitMQConfig.TYPE_TICKET;

import java.util.Date;
import java.util.UUID;

import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import com.rutaexpress.shipments.model.Shipment;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

// productor RabbitMQ (publicador de comandos): convierte cada comando en JSON y lo publica en el exchange que corresponde
@Slf4j
@Component
@RequiredArgsConstructor
public class ShipmentCommandPublisher {

    // dependencias: las entrega Spring por el constructor que escribe Lombok
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    // notifyRecipient (avisar al destinatario): email por cmd.topic con key email.<estado> → q.cmd.email
    public void notifyRecipient(Shipment envio) {
        String eventId = newEventId();
        String texto = "Su envío " + envio.getTrackingNumber() + " ahora está " + envio.getStatus();
        EmailCommand comando = new EmailCommand(eventId, String.valueOf(envio.getId()), envio.getStatus().name(),
                envio.getRecipientEmail(), texto);
        publish(TOPIC_EXCHANGE, RK_EMAIL_PREFIX + envio.getStatus().name().toLowerCase(), TYPE_EMAIL, eventId, comando);
    }

    // createPickingTicket (crear ticket de bodega): cmd.topic con warehouse.ticket.create → q.cmd.warehouse
    public void createPickingTicket(Shipment envio) {
        String eventId = newEventId();
        WarehouseTicketCommand comando = new WarehouseTicketCommand(eventId, String.valueOf(envio.getId()),
                envio.getOriginAddress(), "CREATE");
        publish(TOPIC_EXCHANGE, RK_WAREHOUSE_CREATE, TYPE_TICKET, eventId, comando);
    }

    // cancelPickingTicket (anular ticket de bodega): cmd.topic con warehouse.ticket.cancel → q.cmd.warehouse
    public void cancelPickingTicket(Shipment envio) {
        String eventId = newEventId();
        WarehouseTicketCommand comando = new WarehouseTicketCommand(eventId, String.valueOf(envio.getId()),
                envio.getOriginAddress(), "CANCEL");
        publish(TOPIC_EXCHANGE, RK_WAREHOUSE_CANCEL, TYPE_TICKET, eventId, comando);
    }

    // requestLabel (pedir etiqueta): cmd.direct con la key exacta label.gen → q.cmd.label
    public void requestLabel(Shipment envio) {
        String eventId = newEventId();
        LabelCommand comando = new LabelCommand(eventId, String.valueOf(envio.getId()),
                envio.getRecipientName(), envio.getDestinationAddress());
        publish(DIRECT_EXCHANGE, RK_LABEL_GEN, TYPE_LABEL, eventId, comando);
    }

    // publish (publicar): el comando va en el cuerpo como JSON y los metadatos en las propiedades AMQP
    private void publish(String exchange, String routingKey, String type, String eventId, Object comando) {
        try {
            Message mensaje = MessageBuilder.withBody(objectMapper.writeValueAsBytes(comando))
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                    .setContentEncoding("UTF-8")
                    .setMessageId(eventId)
                    .setType(type)
                    .setTimestamp(new Date())
                    .build();
            rabbitTemplate.send(exchange, routingKey, mensaje);
            log.info("[PUBLICADO] exchange={} key={} tipo={} eventId={}", exchange, routingKey, type, eventId);
        } catch (AmqpException | JacksonException e) {
            // el envío ya quedó guardado: si RabbitMQ falla no se cae la operación (desacople)
            log.error("[PUBLICACION-FALLIDA] exchange={} key={} eventId={} motivo={}",
                    exchange, routingKey, eventId, e.getMessage());
        }
    }

    // newEventId (nuevo id de evento): identificador único del mensaje, para la idempotencia en notify
    private String newEventId() {
        return UUID.randomUUID().toString();
    }
}

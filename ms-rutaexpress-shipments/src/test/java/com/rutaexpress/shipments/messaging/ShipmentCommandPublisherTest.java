package com.rutaexpress.shipments.messaging;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import com.rutaexpress.shipments.model.Shipment;
import com.rutaexpress.shipments.model.ShipmentStatus;

import tools.jackson.databind.json.JsonMapper;

// test con Mockito del productor RabbitMQ: revisa a qué exchange y con qué routing key sale cada comando
@ExtendWith(MockitoExtension.class)
class ShipmentCommandPublisherTest {

    // RabbitTemplate falso (mock): no hay RabbitMQ, solo se revisa qué se le pidió enviar
    @Mock
    private RabbitTemplate rabbitTemplate;

    private ShipmentCommandPublisher publisher;
    private Shipment envio;

    // antes de cada test: el publicador con un JSON real y un envío ACEPTADO
    @BeforeEach
    void preparar() {
        publisher = new ShipmentCommandPublisher(rabbitTemplate, JsonMapper.builder().build());
        envio = Shipment.create("SRV-1", "Origen 1", "Destino 2", "Juan Soto", "juan@correo.cl", "user-1");
        envio.changeStatus(ShipmentStatus.ACEPTADO);
    }

    // apoyo: el texto JSON que viaja en el cuerpo del mensaje
    private String cuerpo(Message mensaje) {
        return new String(mensaje.getBody(), StandardCharsets.UTF_8);
    }

    // METODO 1: el email al destinatario sale por cmd.topic con la key email.<estado>
    @Test
    void notifyRecipientGoesToTopicExchange() {
        // Act
        publisher.notifyRecipient(envio);

        // Assert: exchange, routing key y contenido
        ArgumentCaptor<Message> mensaje = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate).send(eq("cmd.topic"), eq("email.aceptado"), mensaje.capture());
        assertEquals("shipment.email", mensaje.getValue().getMessageProperties().getType());
        assertEquals("application/json", mensaje.getValue().getMessageProperties().getContentType());
        assertTrue(cuerpo(mensaje.getValue()).contains("\"customerEmail\":\"juan@correo.cl\""));
        assertTrue(cuerpo(mensaje.getValue()).contains("\"status\":\"ACEPTADO\""));
    }

    // METODO 2: el ticket de bodega sale por cmd.topic con warehouse.ticket.create y acción CREATE
    @Test
    void createPickingTicketSendsCreate() {
        // Act
        publisher.createPickingTicket(envio);

        // Assert
        ArgumentCaptor<Message> mensaje = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate).send(eq("cmd.topic"), eq("warehouse.ticket.create"), mensaje.capture());
        assertTrue(cuerpo(mensaje.getValue()).contains("\"action\":\"CREATE\""));
    }

    // METODO 3: anular el ticket sale con warehouse.ticket.cancel y acción CANCEL
    @Test
    void cancelPickingTicketSendsCancel() {
        // Act
        publisher.cancelPickingTicket(envio);

        // Assert
        ArgumentCaptor<Message> mensaje = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate).send(eq("cmd.topic"), eq("warehouse.ticket.cancel"), mensaje.capture());
        assertTrue(cuerpo(mensaje.getValue()).contains("\"action\":\"CANCEL\""));
    }

    // METODO 4: la etiqueta sale por cmd.direct con la key exacta label.gen
    @Test
    void requestLabelGoesToDirectExchange() {
        // Act
        publisher.requestLabel(envio);

        // Assert
        ArgumentCaptor<Message> mensaje = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate).send(eq("cmd.direct"), eq("label.gen"), mensaje.capture());
        assertEquals("shipment.label", mensaje.getValue().getMessageProperties().getType());
    }

    // METODO 5: si RabbitMQ falla, la operación no se cae (el envío ya quedó guardado)
    @Test
    void rabbitDownDoesNotBreakTheOperation() {
        // Arrange: el mock lanza un error al enviar
        doThrow(new AmqpException("sin conexión con RabbitMQ"))
                .when(rabbitTemplate).send(anyString(), anyString(), any(Message.class));

        // Act y Assert
        assertDoesNotThrow(() -> publisher.notifyRecipient(envio));
    }
}

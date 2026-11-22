package com.rutaexpress.shipments.messaging;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import com.rutaexpress.shipments.model.Shipment;
import com.rutaexpress.shipments.model.ShipmentStatus;

import tools.jackson.databind.json.JsonMapper;

// test con Mockito del productor Kafka: revisa tópico, key y contenido de los dos eventos (contrato con report y audit)
@ExtendWith(MockitoExtension.class)
class ShipmentEventProducerTest {

    // KafkaTemplate falso (mock): no hay brokers, solo se revisa qué se le pidió enviar
    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    private ShipmentEventProducer producer;
    private Shipment envio;

    // antes de cada test: el productor con un JSON real y un envío con id 42, ya ACEPTADO
    @BeforeEach
    void preparar() {
        producer = new ShipmentEventProducer(kafkaTemplate, JsonMapper.builder().build());
        envio = Shipment.create("SRV-1", "Origen 1", "Destino 2", "Juan Soto", "juan@correo.cl", "user-1");
        ReflectionTestUtils.setField(envio, "id", 42L);   // el id lo pondría Oracle al guardar
        envio.changeStatus(ShipmentStatus.ACEPTADO);
    }

    // METODO 1: el cambio de estado va a shipments.events con key = id del envío (orden por envío)
    @Test
    void statusChangeGoesToShipmentsEventsKeyedByShipmentId() {
        // Arrange: el envío al broker "queda pendiente" (no hace falta respuesta)
        when(kafkaTemplate.send(anyString(), anyString(), anyString())).thenReturn(new CompletableFuture<>());

        // Act
        producer.publishStatusChanged(envio, ShipmentStatus.CREADO, "oid-despachador");

        // Assert
        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq("shipments.events"), eq("42"), json.capture());
        assertTrue(json.getValue().contains("\"type\":\"SHIPMENT_ACEPTADO\""));
        assertTrue(json.getValue().contains("\"previousStatus\":\"CREADO\""));
        assertTrue(json.getValue().contains("\"newStatus\":\"ACEPTADO\""));
        assertTrue(json.getValue().contains("\"customerId\":\"user-1\""));
    }

    // METODO 2: el mismo cambio va a audit.timeline con key = eventId y el actor del token
    @Test
    void statusChangeGoesToAuditTimelineKeyedByEventId() {
        // Arrange
        when(kafkaTemplate.send(anyString(), anyString(), anyString())).thenReturn(new CompletableFuture<>());

        // Act
        producer.publishStatusChanged(envio, ShipmentStatus.CREADO, "oid-despachador");

        // Assert: la key es el eventId que va dentro del JSON
        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq("audit.timeline"), key.capture(), json.capture());
        assertTrue(json.getValue().contains("\"eventId\":\"" + key.getValue() + "\""));
        assertTrue(json.getValue().contains("\"type\":\"AUDIT_STATUS_CHANGED\""));
        assertTrue(json.getValue().contains("\"actorId\":\"oid-despachador\""));
        assertTrue(json.getValue().contains("\"fromStatus\":\"CREADO\""));
        assertTrue(json.getValue().contains("\"toStatus\":\"ACEPTADO\""));
    }

    // METODO 3: un envío recién creado (sin estado anterior) publica SHIPMENT_CREADO y la acción CREACION
    @Test
    void creationPublishesCreatedEvent() {
        // Arrange: un envío nuevo, sin cambiar de estado
        when(kafkaTemplate.send(anyString(), anyString(), anyString())).thenReturn(new CompletableFuture<>());
        Shipment nuevo = Shipment.create("SRV-1", "Origen 1", "Destino 2", "Juan Soto", "juan@correo.cl", "user-1");
        ReflectionTestUtils.setField(nuevo, "id", 43L);

        // Act
        producer.publishStatusChanged(nuevo, null, "user-1");

        // Assert
        ArgumentCaptor<String> evento = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq("shipments.events"), eq("43"), evento.capture());
        assertTrue(evento.getValue().contains("\"type\":\"SHIPMENT_CREADO\""));
        ArgumentCaptor<String> auditoria = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq("audit.timeline"), anyString(), auditoria.capture());
        assertTrue(auditoria.getValue().contains("\"action\":\"CREACION\""));
    }

    // METODO 4: si Kafka falla, la operación no se cae (el envío ya quedó guardado)
    @Test
    void kafkaDownDoesNotBreakTheOperation() {
        // Arrange: el mock lanza un error al enviar
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenThrow(new RuntimeException("sin brokers disponibles"));

        // Act y Assert
        assertDoesNotThrow(() -> producer.publishStatusChanged(envio, ShipmentStatus.CREADO, "oid-despachador"));
    }
}

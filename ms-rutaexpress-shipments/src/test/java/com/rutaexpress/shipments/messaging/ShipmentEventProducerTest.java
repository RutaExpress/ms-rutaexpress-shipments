package com.rutaexpress.shipments.messaging;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.Header;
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

// test con Mockito del productor Kafka: revisa tópico, key, contenido y headers de los dos eventos (contrato con report y audit)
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
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(new CompletableFuture<>());

        // Act
        producer.publishStatusChanged(envio, ShipmentStatus.CREADO, "oid-despachador");

        // Assert
        ProducerRecord<String, String> registro = enviadoA("shipments.events");
        assertEquals("42", registro.key());
        assertTrue(registro.value().contains("\"type\":\"SHIPMENT_ACEPTADO\""));
        assertTrue(registro.value().contains("\"previousStatus\":\"CREADO\""));
        assertTrue(registro.value().contains("\"newStatus\":\"ACEPTADO\""));
        assertTrue(registro.value().contains("\"customerId\":\"user-1\""));
    }

    // METODO 2: el mismo cambio va a audit.timeline con key = eventId y el actor del token
    @Test
    void statusChangeGoesToAuditTimelineKeyedByEventId() {
        // Arrange
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(new CompletableFuture<>());

        // Act
        producer.publishStatusChanged(envio, ShipmentStatus.CREADO, "oid-despachador");

        // Assert: la key es el eventId que va dentro del JSON
        ProducerRecord<String, String> registro = enviadoA("audit.timeline");
        assertTrue(registro.value().contains("\"eventId\":\"" + registro.key() + "\""));
        assertTrue(registro.value().contains("\"type\":\"AUDIT_STATUS_CHANGED\""));
        assertTrue(registro.value().contains("\"actorId\":\"oid-despachador\""));
        assertTrue(registro.value().contains("\"fromStatus\":\"CREADO\""));
        assertTrue(registro.value().contains("\"toStatus\":\"ACEPTADO\""));
    }

    // METODO 3: un envío recién creado (sin estado anterior) publica SHIPMENT_CREADO y la acción CREACION
    @Test
    void creationPublishesCreatedEvent() {
        // Arrange: un envío nuevo, sin cambiar de estado
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(new CompletableFuture<>());
        Shipment nuevo = Shipment.create("SRV-1", "Origen 1", "Destino 2", "Juan Soto", "juan@correo.cl", "user-1");
        ReflectionTestUtils.setField(nuevo, "id", 43L);

        // Act
        producer.publishStatusChanged(nuevo, null, "user-1");

        // Assert
        ProducerRecord<String, String> evento = enviadoA("shipments.events");
        assertEquals("43", evento.key());
        assertTrue(evento.value().contains("\"type\":\"SHIPMENT_CREADO\""));
        ProducerRecord<String, String> auditoria = enviadoA("audit.timeline");
        assertTrue(auditoria.value().contains("\"action\":\"CREACION\""));
    }

    // METODO 4: si Kafka falla, la operación no se cae (el envío ya quedó guardado)
    @Test
    void kafkaDownDoesNotBreakTheOperation() {
        // Arrange: el mock lanza un error al enviar
        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenThrow(new RuntimeException("sin brokers disponibles"));

        // Act y Assert
        assertDoesNotThrow(() -> producer.publishStatusChanged(envio, ShipmentStatus.CREADO, "oid-despachador"));
    }

    // METODO 5: cada evento lleva los 7 headers de trazabilidad (se ven en la pestaña Headers de Kafka UI)
    @Test
    void eventsCarryTraceHeaders() {
        // Arrange
        when(kafkaTemplate.send(any(ProducerRecord.class))).thenReturn(new CompletableFuture<>());

        // Act
        producer.publishStatusChanged(envio, ShipmentStatus.CREADO, "oid-despachador");

        // Assert: shipments.events
        ProducerRecord<String, String> evento = enviadoA("shipments.events");
        assertTrue(evento.value().contains("\"eventId\":\"" + header(evento, "eventId") + "\""));
        assertTrue(evento.value().contains("\"traceId\":\"" + header(evento, "traceId") + "\""));
        assertTrue(evento.value().contains("\"correlationId\":\"" + header(evento, "correlationId") + "\""));
        assertEquals("SHIPMENT_ACEPTADO", header(evento, "eventType"));
        assertEquals("1", header(evento, "eventVersion"));
        assertEquals("ms-rutaexpress-shipments", header(evento, "source"));
        assertEquals("application/json", header(evento, "contentType"));

        // Assert: audit.timeline comparte traceId y correlationId (misma operación), con su propio eventId y tipo
        ProducerRecord<String, String> auditoria = enviadoA("audit.timeline");
        assertEquals(auditoria.key(), header(auditoria, "eventId"));
        assertEquals("AUDIT_STATUS_CHANGED", header(auditoria, "eventType"));
        assertEquals(header(evento, "traceId"), header(auditoria, "traceId"));
        assertEquals(header(evento, "correlationId"), header(auditoria, "correlationId"));
    }

    // enviadoA (enviado a): captura los 2 registros enviados y devuelve el del tópico pedido
    @SuppressWarnings("unchecked")
    private ProducerRecord<String, String> enviadoA(String topico) {
        ArgumentCaptor<ProducerRecord<String, String>> captor = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafkaTemplate, times(2)).send(captor.capture());
        List<ProducerRecord<String, String>> registros = captor.getAllValues();
        return registros.stream().filter(r -> r.topic().equals(topico)).findFirst()
                .orElseThrow(() -> new AssertionError("no se envió nada a " + topico));
    }

    // header (encabezado): lee el último header con ese nombre como texto UTF-8
    private String header(ProducerRecord<String, String> registro, String nombre) {
        Header h = registro.headers().lastHeader(nombre);
        assertNotNull(h, "falta el header " + nombre);
        return new String(h.value(), StandardCharsets.UTF_8);
    }
}

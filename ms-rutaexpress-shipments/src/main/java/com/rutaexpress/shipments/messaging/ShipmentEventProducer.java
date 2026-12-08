package com.rutaexpress.shipments.messaging;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import com.rutaexpress.shipments.config.KafkaTopics;
import com.rutaexpress.shipments.model.Shipment;
import com.rutaexpress.shipments.model.ShipmentStatus;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;

// productor Kafka (productor de eventos): shipments es el único productor (guía 11.3)
// por cada creación o cambio de estado publica 2 eventos: uno para reportería y otro para auditoría
@Slf4j
@Component
@RequiredArgsConstructor
public class ShipmentEventProducer {

    // dependencias: las entrega Spring por el constructor que escribe Lombok
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    // publishStatusChanged (publicar cambio de estado): anterior = null significa que el envío recién se creó
    public void publishStatusChanged(Shipment envio, ShipmentStatus anterior, String actorId) {
        Instant ahora = Instant.now();
        String traceId = UUID.randomUUID().toString();
        String correlationId = UUID.randomUUID().toString();   // el mismo para los 2 eventos de esta operación
        ShipmentStatus nuevo = envio.getStatus();

        // 1) shipments.events: key = id del envío, así todos sus eventos caen en la misma partición y en orden
        EventEnvelope<ShipmentEventPayload> evento = new EventEnvelope<>(
                UUID.randomUUID().toString(), KafkaTopics.TYPE_SHIPMENT_PREFIX + nuevo.name(), ahora, traceId, correlationId,
                new ShipmentEventPayload(envio.getId(), envio.getTrackingNumber(), envio.getServiceId(),
                        envio.getCustomerId(), anterior, nuevo, toInstant(envio.getCreatedAt())));
        send(KafkaTopics.SHIPMENTS_EVENTS, String.valueOf(envio.getId()), evento);

        // 2) audit.timeline: key = eventId, así la compactación no borra historia (cada evento es único)
        String auditEventId = UUID.randomUUID().toString();
        String accion = anterior == null ? KafkaTopics.ACTION_CREATION : KafkaTopics.ACTION_STATUS_CHANGE;
        EventEnvelope<AuditEventPayload> auditoria = new EventEnvelope<>(
                auditEventId, KafkaTopics.TYPE_AUDIT_STATUS_CHANGED, ahora, traceId, correlationId,
                new AuditEventPayload(envio.getId(), envio.getTrackingNumber(), actorId, accion,
                        anterior, nuevo, KafkaTopics.SOURCE));
        send(KafkaTopics.AUDIT_TIMELINE, auditEventId, auditoria);
    }

    // send (enviar): JSON como texto + headers de trazabilidad; si Kafka falla se registra y la operación sigue
    private void send(String topico, String key, EventEnvelope<?> evento) {
        try {
            String json = objectMapper.writeValueAsString(evento);
            ProducerRecord<String, String> registro = new ProducerRecord<>(topico, key, json);
            addHeader(registro, KafkaTopics.HEADER_TRACE_ID, evento.traceId());
            addHeader(registro, KafkaTopics.HEADER_EVENT_ID, evento.eventId());
            addHeader(registro, KafkaTopics.HEADER_EVENT_VERSION, KafkaTopics.EVENT_VERSION);
            addHeader(registro, KafkaTopics.HEADER_CORRELATION_ID, evento.correlationId());
            addHeader(registro, KafkaTopics.HEADER_EVENT_TYPE, evento.type());
            addHeader(registro, KafkaTopics.HEADER_SOURCE, KafkaTopics.SOURCE);
            addHeader(registro, KafkaTopics.HEADER_CONTENT_TYPE, KafkaTopics.CONTENT_TYPE);
            kafkaTemplate.send(registro).whenComplete((resultado, error) -> {
                if (error != null) {
                    log.error("[KAFKA-FALLIDO] topico={} key={} motivo={}", topico, key, error.getMessage());
                } else {
                    log.info("[KAFKA] topico={} key={} particion={} offset={}", topico, key,
                            resultado.getRecordMetadata().partition(), resultado.getRecordMetadata().offset());
                }
            });
        } catch (RuntimeException e) {
            log.error("[KAFKA-FALLIDO] topico={} key={} motivo={}", topico, key, e.getMessage());
        }
    }

    // addHeader (agregar encabezado): Kafka guarda los headers como bytes; se escriben en UTF-8
    private void addHeader(ProducerRecord<String, String> registro, String nombre, String valor) {
        registro.headers().add(nombre, valor.getBytes(StandardCharsets.UTF_8));
    }

    // toInstant (a instante): la fecha local del envío pasada a UTC, como pide el contrato con report y audit
    private Instant toInstant(LocalDateTime fecha) {
        return fecha == null ? null : fecha.atZone(ZoneId.systemDefault()).toInstant();
    }
}

package com.rutaexpress.shipments.messaging;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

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

    // send (enviar): JSON como texto; si Kafka falla se registra y la operación sigue (el envío ya está en Oracle)
    private void send(String topico, String key, Object evento) {
        try {
            String json = objectMapper.writeValueAsString(evento);
            kafkaTemplate.send(topico, key, json).whenComplete((resultado, error) -> {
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

    // toInstant (a instante): la fecha local del envío pasada a UTC, como pide el contrato con report y audit
    private Instant toInstant(LocalDateTime fecha) {
        return fecha == null ? null : fecha.atZone(ZoneId.systemDefault()).toInstant();
    }
}

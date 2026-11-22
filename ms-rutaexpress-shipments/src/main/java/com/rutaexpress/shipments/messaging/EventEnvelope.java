package com.rutaexpress.shipments.messaging;

import java.time.Instant;

// envelope (sobre) común de los eventos de Kafka (guía 11.4): metadatos + payload (contenido)
// <T> es el tipo del contenido: ShipmentEventPayload o AuditEventPayload
public record EventEnvelope<T>(
        String eventId,         // id único del evento (idempotencia al consumir)
        String type,            // qué pasó: SHIPMENT_ACEPTADO, AUDIT_STATUS_CHANGED...
        Instant timestamp,      // cuándo se publicó (UTC)
        String traceId,         // id de la petición (en el paso 2 llega desde el BFF)
        String correlationId,   // une los eventos de una misma operación
        T payload               // contenido del evento
) {}

package com.rutaexpress.shipments.messaging;

import java.time.Instant;

import com.rutaexpress.shipments.model.ShipmentStatus;

// contenido de SHIPMENT_<ESTADO> en shipments.events (lo leen report y audit)
public record ShipmentEventPayload(
        Long shipmentId,
        String trackingNumber,
        String serviceId,
        String customerId,
        ShipmentStatus previousStatus,   // null cuando el envío recién se crea
        ShipmentStatus newStatus,
        Instant createdAt
) {}

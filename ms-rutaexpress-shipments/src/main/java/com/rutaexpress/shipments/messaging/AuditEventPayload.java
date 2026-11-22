package com.rutaexpress.shipments.messaging;

import com.rutaexpress.shipments.model.ShipmentStatus;

// contenido de AUDIT_STATUS_CHANGED en audit.timeline (lo lee audit): quién, qué, cuándo y desde dónde
public record AuditEventPayload(
        Long shipmentId,
        String trackingNumber,
        String actorId,                  // quién: el oid del usuario del token
        String action,                   // qué: CREACION o CAMBIO_ESTADO
        ShipmentStatus fromStatus,       // null en la creación
        ShipmentStatus toStatus,
        String source                    // desde dónde: ms-rutaexpress-shipments
) {}

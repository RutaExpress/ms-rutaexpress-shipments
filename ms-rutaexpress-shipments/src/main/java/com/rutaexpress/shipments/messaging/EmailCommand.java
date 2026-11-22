package com.rutaexpress.shipments.messaging;

// comando para q.cmd.email (mismos campos que lee notify)
public record EmailCommand(
        String eventId,
        String shipmentId,
        String status,
        String customerEmail,   // email del destinatario
        String message
) {}

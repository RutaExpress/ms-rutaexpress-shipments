package com.rutaexpress.shipments.messaging;

// comando para q.cmd.label (mismos campos que lee notify)
public record LabelCommand(
        String eventId,
        String shipmentId,
        String recipientName,
        String destinationAddress
) {}

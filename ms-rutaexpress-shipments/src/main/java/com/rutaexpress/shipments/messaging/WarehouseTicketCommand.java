package com.rutaexpress.shipments.messaging;

// comando para q.cmd.warehouse (mismos campos que lee notify)
public record WarehouseTicketCommand(
        String eventId,
        String shipmentId,
        String originAddress,
        String action   // CREATE o CANCEL
) {}

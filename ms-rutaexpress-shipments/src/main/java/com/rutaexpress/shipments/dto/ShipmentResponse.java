package com.rutaexpress.shipments.dto;

import java.time.LocalDateTime;

import com.rutaexpress.shipments.model.Shipment;
import com.rutaexpress.shipments.model.ShipmentStatus;

// DTO de salida (respuesta del envío): lo que ve el front. La entidad nunca sale por la API
public record ShipmentResponse(
        Long id,
        String trackingNumber,
        String serviceId,
        String originAddress,
        String destinationAddress,
        String recipientName,
        String recipientEmail,
        String customerId,
        ShipmentStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    // fábrica from (desde): arma la respuesta copiando los campos de la entidad
    public static ShipmentResponse from(Shipment envio) {
        return new ShipmentResponse(
                envio.getId(),
                envio.getTrackingNumber(),
                envio.getServiceId(),
                envio.getOriginAddress(),
                envio.getDestinationAddress(),
                envio.getRecipientName(),
                envio.getRecipientEmail(),
                envio.getCustomerId(),
                envio.getStatus(),
                envio.getCreatedAt(),
                envio.getUpdatedAt());
    }
}

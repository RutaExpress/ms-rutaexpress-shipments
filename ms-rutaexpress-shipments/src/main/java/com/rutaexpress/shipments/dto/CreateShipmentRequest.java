package com.rutaexpress.shipments.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// DTO de entrada (crear envío): body de POST /api/v1/shipments
// el tracking, el estado y el cliente NO vienen aquí: los pone el backend (customerId llega en el header X-User-Id)
public record CreateShipmentRequest(

        // servicio de envío elegido (obligatorio)
        @NotBlank(message = "serviceId es obligatorio")
        String serviceId,

        // dirección de origen (obligatoria, máximo 255 como la columna)
        @NotBlank(message = "originAddress es obligatoria")
        @Size(max = 255, message = "originAddress: máximo 255 caracteres")
        String originAddress,

        // dirección de destino (obligatoria, máximo 255)
        @NotBlank(message = "destinationAddress es obligatoria")
        @Size(max = 255, message = "destinationAddress: máximo 255 caracteres")
        String destinationAddress,

        // nombre del destinatario (obligatorio, máximo 120)
        @NotBlank(message = "recipientName es obligatorio")
        @Size(max = 120, message = "recipientName: máximo 120 caracteres")
        String recipientName,

        // correo del destinatario (obligatorio y con formato de email)
        @NotBlank(message = "recipientEmail es obligatorio")
        @Email(message = "recipientEmail no tiene formato de email")
        String recipientEmail
) {}

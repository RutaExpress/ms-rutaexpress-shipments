package com.rutaexpress.shipments.dto;

import com.rutaexpress.shipments.model.ShipmentStatus;

import jakarta.validation.constraints.NotNull;

// DTO de entrada (cambiar estado): body de PUT /api/v1/shipments/{id}/status
public record ShipmentStatusUpdateRequest(

        // estado al que se quiere pasar (obligatorio; si no es uno del enum, Spring responde 400)
        @NotNull(message = "status es obligatorio")
        ShipmentStatus status
) {}

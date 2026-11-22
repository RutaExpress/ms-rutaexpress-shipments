package com.rutaexpress.shipments.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.rutaexpress.shipments.model.ShipmentStatus;

// DTO de filtros (criterio de búsqueda): GET /api/v1/shipments?status=&from=&to=. Todos opcionales (null = sin filtro)
public record ShipmentSearchCriteria(
        ShipmentStatus status,   // estado
        LocalDate from,          // desde (incluido)
        LocalDate to             // hasta (incluido)
) {

    // fromDateTime (desde con hora): el día "desde" a las 00:00, o null si no vino
    public LocalDateTime fromDateTime() {
        return from != null ? from.atStartOfDay() : null;
    }

    // toDateTimeExclusive (hasta, sin incluir): el día SIGUIENTE a las 00:00, para que con "<" entre el día "hasta" completo
    public LocalDateTime toDateTimeExclusive() {
        return to != null ? to.plusDays(1).atStartOfDay() : null;
    }
}

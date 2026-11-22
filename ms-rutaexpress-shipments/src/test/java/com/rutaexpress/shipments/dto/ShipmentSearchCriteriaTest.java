package com.rutaexpress.shipments.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import com.rutaexpress.shipments.model.ShipmentStatus;

// test unitario de ShipmentSearchCriteria (filtros del listado): convierte los días en el rango que usa la consulta
class ShipmentSearchCriteriaTest {

    // METODO 1: fromDateTime (desde con hora) empieza el día "desde" a las 00:00
    @Test
    void fromStartsAtMidnight() {
        // Arrange
        ShipmentSearchCriteria filtros = new ShipmentSearchCriteria(null, LocalDate.of(2026, 11, 1), null);

        // Act
        LocalDateTime desde = filtros.fromDateTime();

        // Assert
        assertEquals(LocalDateTime.of(2026, 11, 1, 0, 0), desde);
    }

    // METODO 2: toDateTimeExclusive (hasta, sin incluir) es el día SIGUIENTE a las 00:00: así entra el día "hasta" completo
    @Test
    void toIsNextDayAtMidnight() {
        // Arrange
        ShipmentSearchCriteria filtros = new ShipmentSearchCriteria(ShipmentStatus.ACEPTADO, null, LocalDate.of(2026, 11, 19));

        // Act
        LocalDateTime hasta = filtros.toDateTimeExclusive();

        // Assert
        assertEquals(LocalDateTime.of(2026, 11, 20, 0, 0), hasta);
    }

    // METODO 3: sin fechas, los dos quedan null (la consulta no filtra por fecha)
    @Test
    void withoutDatesBothAreNull() {
        // Arrange
        ShipmentSearchCriteria filtros = new ShipmentSearchCriteria(null, null, null);

        // Act y Assert
        assertNull(filtros.fromDateTime());
        assertNull(filtros.toDateTimeExclusive());
    }
}

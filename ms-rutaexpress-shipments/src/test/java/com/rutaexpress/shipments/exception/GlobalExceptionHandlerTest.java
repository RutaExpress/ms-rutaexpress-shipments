package com.rutaexpress.shipments.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;

// test unitario del manejador global: cada excepción de negocio se traduce a su código HTTP (ProblemDetail)
class GlobalExceptionHandlerTest {

    // el manejador se crea a mano: no hace falta Spring para probar la traducción
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    // METODO 1: envío que no existe → 404 con el mensaje de la excepción
    @Test
    void notFoundBecomes404() {
        // Arrange
        ShipmentNotFoundException error = new ShipmentNotFoundException(7L);

        // Act
        ProblemDetail respuesta = handler.handleNotFound(error);

        // Assert
        assertEquals(404, respuesta.getStatus());
        assertEquals("Envío no encontrado", respuesta.getTitle());
        assertEquals("Envío con ID 7 no fue encontrado.", respuesta.getDetail());
    }

    // METODO 2: transición no permitida → 409 (choca con el estado actual)
    @Test
    void invalidTransitionBecomes409() {
        // Arrange
        InvalidStatusTransitionException error = new InvalidStatusTransitionException(
                "No se puede pasar de CREADO a EN_RUTA. Permitidos: [ACEPTADO, CANCELADO]");

        // Act
        ProblemDetail respuesta = handler.handleTransition(error);

        // Assert
        assertEquals(409, respuesta.getStatus());
        assertEquals("Transición de estado no permitida", respuesta.getTitle());
        assertEquals("No se puede pasar de CREADO a EN_RUTA. Permitidos: [ACEPTADO, CANCELADO]", respuesta.getDetail());
    }
}

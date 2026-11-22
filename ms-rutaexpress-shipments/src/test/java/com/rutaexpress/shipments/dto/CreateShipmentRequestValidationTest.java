package com.rutaexpress.shipments.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

// test unitario de las validaciones de los DTO de entrada (sin Spring: el validador se crea a mano)
class CreateShipmentRequestValidationTest {

    // validador (revisa @NotBlank, @Email, @Size, @NotNull): uno solo para todos los tests
    private static Validator validator;

    @BeforeAll
    static void crearValidador() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    // metodo de apoyo: un request con todos los datos bien
    private CreateShipmentRequest valido() {
        return new CreateShipmentRequest("SRV-1", "Origen 1", "Destino 2", "Juan Soto", "juan@correo.cl");
    }

    // METODO 1: un request completo no tiene errores
    @Test
    void validRequestHasNoErrors() {
        // Act
        Set<ConstraintViolation<CreateShipmentRequest>> errores = validator.validate(valido());

        // Assert
        assertTrue(errores.isEmpty());
    }

    // METODO 2: serviceId en blanco se rechaza con su mensaje
    @Test
    void blankServiceIdIsRejected() {
        // Arrange
        CreateShipmentRequest request = new CreateShipmentRequest(" ", "Origen 1", "Destino 2", "Juan Soto", "juan@correo.cl");

        // Act
        Set<ConstraintViolation<CreateShipmentRequest>> errores = validator.validate(request);

        // Assert: un solo error, en el campo serviceId
        assertEquals(1, errores.size());
        ConstraintViolation<CreateShipmentRequest> error = errores.iterator().next();
        assertEquals("serviceId", error.getPropertyPath().toString());
        assertEquals("serviceId es obligatorio", error.getMessage());
    }

    // METODO 3: un correo sin formato de email se rechaza
    @Test
    void invalidEmailIsRejected() {
        // Arrange
        CreateShipmentRequest request = new CreateShipmentRequest("SRV-1", "Origen 1", "Destino 2", "Juan Soto", "correo-sin-arroba");

        // Act
        Set<ConstraintViolation<CreateShipmentRequest>> errores = validator.validate(request);

        // Assert
        assertEquals(1, errores.size());
        assertEquals("recipientEmail no tiene formato de email", errores.iterator().next().getMessage());
    }

    // METODO 4: un nombre de más de 120 caracteres se rechaza (largo de la columna en Oracle)
    @Test
    void recipientNameLongerThan120IsRejected() {
        // Arrange
        CreateShipmentRequest request = new CreateShipmentRequest("SRV-1", "Origen 1", "Destino 2", "x".repeat(121), "juan@correo.cl");

        // Act
        Set<ConstraintViolation<CreateShipmentRequest>> errores = validator.validate(request);

        // Assert
        assertEquals(1, errores.size());
        assertEquals("recipientName: máximo 120 caracteres", errores.iterator().next().getMessage());
    }

    // METODO 5: cambiar estado sin decir a cuál se rechaza
    @Test
    void statusUpdateWithoutStatusIsRejected() {
        // Arrange
        ShipmentStatusUpdateRequest request = new ShipmentStatusUpdateRequest(null);

        // Act
        Set<ConstraintViolation<ShipmentStatusUpdateRequest>> errores = validator.validate(request);

        // Assert
        assertEquals(1, errores.size());
        assertEquals("status es obligatorio", errores.iterator().next().getMessage());
    }
}

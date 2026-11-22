package com.rutaexpress.shipments.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.rutaexpress.shipments.exception.InvalidStatusTransitionException;


public class ShipmentTest {

    //metodo de apoyo arma un envio de prueba

    private Shipment newShipment() {
        return Shipment.create("SRV-1", "Origen 1", "Destino 2", "juan", "juan@correo.cl","user-1");
    }

    //Metodo 1 se crea un envio en estado CREADO
    @Test
    void createStartsInCreadoWithTracking() {
        // Arrange y Act: crear el envio
        Shipment envio = newShipment();

        // Assert
        assertEquals(ShipmentStatus.CREADO, envio.getStatus());
        //tracking con forma RX-AAAAMMDD-XXXXXX (6 letras o numeros)
        assertTrue(envio.getTrackingNumber().matches("RX-\\d{8}-[A-Z0-9]{6}"));
        assertNotNull(envio.getCreatedAt());
        assertEquals(envio.getCreatedAt(), envio.getUpdatedAt());
        //el id lo pone la base
        assertNull(envio.getId());
    }
    
    //METODO 2: changeStatus devuelve el estado anterior 
    @Test
    void changeStatusReturnsPreviousStatus() {
        // Arrange
        Shipment envio = newShipment();

        // Act
        ShipmentStatus anterior = envio.changeStatus(ShipmentStatus.ACEPTADO);

        // Assert
        assertEquals(ShipmentStatus.CREADO, anterior);
        assertEquals(ShipmentStatus.ACEPTADO, envio.getStatus());
        assertFalse(envio.getUpdatedAt().isBefore(envio.getCreatedAt()));
    }

    //METODO 3: no se llega a EN_RUTA sin pasar por bodega (HU 5)
    @Test
    void cannotGoToEnRutaWithoutPassingThroughBodega() {
        // Arrange
        Shipment envio = newShipment();

        // Act: assertThrows 
        InvalidStatusTransitionException error = assertThrows(
                InvalidStatusTransitionException.class,
                () -> envio.changeStatus(ShipmentStatus.EN_RUTA));

        // Assert: el mensaje exacto (convencion 13) 
        assertEquals("No se puede pasar de CREADO a EN_RUTA. Permitidos: [ACEPTADO, CANCELADO]",
                error.getMessage());
        assertEquals(ShipmentStatus.CREADO, envio.getStatus());
    }

    //METODO 4: un envio CANCELADO no puede cambiar a ningun estado 
    @ParameterizedTest(name = "CANCELADO -> {0} lanza error")
    @EnumSource(ShipmentStatus.class)
    void finalStateCannotChange(ShipmentStatus destino) {
        // Arrange: llevarlo a CANCELADO (paso permitido desde CREADO)
        Shipment envio = newShipment();
        envio.changeStatus(ShipmentStatus.CANCELADO);

        // Act
        InvalidStatusTransitionException error = assertThrows(
                InvalidStatusTransitionException.class,
                () -> envio.changeStatus(destino));

        // Assert
        assertEquals("No se puede pasar de CANCELADO a " + destino + ". Permitidos: []", error.getMessage());
        assertEquals(ShipmentStatus.CANCELADO, envio.getStatus());
    }

}

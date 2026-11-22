package com.rutaexpress.shipments.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

import com.rutaexpress.shipments.model.Shipment;
import com.rutaexpress.shipments.model.ShipmentStatus;

// test unitario de ShipmentResponse (respuesta del envío): la entidad se convierte en el JSON de salida
class ShipmentResponseTest {

    // METODO 1: from (desde) copia los 11 campos del envío a la respuesta
    @Test
    void fromCopiesAllFields() {
        // Arrange: un envío real, ya aceptado
        Shipment envio = Shipment.create("SRV-1", "Origen 1", "Destino 2", "Juan Soto", "juan@correo.cl", "user-1");
        envio.changeStatus(ShipmentStatus.ACEPTADO);

        // Act
        ShipmentResponse respuesta = ShipmentResponse.from(envio);

        // Assert: cada campo de la respuesta es igual al del envío
        assertNull(respuesta.id());
        assertEquals(envio.getTrackingNumber(), respuesta.trackingNumber());
        assertEquals("SRV-1", respuesta.serviceId());
        assertEquals("Origen 1", respuesta.originAddress());
        assertEquals("Destino 2", respuesta.destinationAddress());
        assertEquals("Juan Soto", respuesta.recipientName());
        assertEquals("juan@correo.cl", respuesta.recipientEmail());
        assertEquals("user-1", respuesta.customerId());
        assertEquals(ShipmentStatus.ACEPTADO, respuesta.status());
        assertEquals(envio.getCreatedAt(), respuesta.createdAt());
        assertEquals(envio.getUpdatedAt(), respuesta.updatedAt());
    }
}

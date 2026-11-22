package com.rutaexpress.shipments.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.rutaexpress.shipments.dto.CreateShipmentRequest;
import com.rutaexpress.shipments.dto.ShipmentResponse;
import com.rutaexpress.shipments.dto.ShipmentSearchCriteria;
import com.rutaexpress.shipments.exception.InvalidStatusTransitionException;
import com.rutaexpress.shipments.exception.ShipmentNotFoundException;
import com.rutaexpress.shipments.messaging.ShipmentCommandPublisher;
import com.rutaexpress.shipments.messaging.ShipmentEventProducer;
import com.rutaexpress.shipments.model.Shipment;
import com.rutaexpress.shipments.model.ShipmentStatus;
import com.rutaexpress.shipments.repository.ShipmentRepository;

// test con Mockito del service (servicio de envíos): la lógica de coordinación sin Oracle, RabbitMQ ni Kafka
@ExtendWith(MockitoExtension.class)
class ShipmentServiceTest {

    // dependencias falsas (mocks): se programa qué responden y se revisa qué se les pidió
    @Mock
    private ShipmentRepository repository;

    @Mock
    private ShipmentCommandPublisher commandPublisher;

    @Mock
    private ShipmentEventProducer eventProducer;

    // el service real, armado con los 3 mocks por su constructor
    @InjectMocks
    private ShipmentService service;

    // apoyo: un envío con id 1 que ya recorrió los estados indicados (desde CREADO)
    private Shipment envioEn(ShipmentStatus... camino) {
        Shipment envio = Shipment.create("SRV-1", "Origen 1", "Destino 2", "Juan Soto", "juan@correo.cl", "user-1");
        ReflectionTestUtils.setField(envio, "id", 1L);
        for (ShipmentStatus paso : camino) {
            envio.changeStatus(paso);
        }
        return envio;
    }

    // apoyo: el repository "guarda" y devuelve el mismo envío que recibe
    private void guardarDevuelveElMismo() {
        when(repository.save(any(Shipment.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
    }

    // METODO 1: crear guarda el envío, publica SHIPMENT_CREADO en Kafka y no manda comandos a RabbitMQ
    @Test
    void createSavesAndPublishesCreatedEvent() {
        // Arrange: Oracle "pone" el id 1 al guardar
        CreateShipmentRequest request = new CreateShipmentRequest("SRV-1", "Origen 1", "Destino 2", "Juan Soto", "juan@correo.cl");
        when(repository.save(any(Shipment.class))).thenAnswer(invocacion -> {
            Shipment guardado = invocacion.getArgument(0);
            ReflectionTestUtils.setField(guardado, "id", 1L);
            return guardado;
        });

        // Act
        ShipmentResponse respuesta = service.create(request, "user-1");

        // Assert
        assertEquals(1L, respuesta.id());
        assertEquals(ShipmentStatus.CREADO, respuesta.status());
        assertEquals("user-1", respuesta.customerId());
        verify(eventProducer).publishStatusChanged(any(Shipment.class), isNull(), eq("user-1"));
        verifyNoInteractions(commandPublisher);   // CREADO no avisa por RabbitMQ (el caso avisa desde ACEPTADO)
    }

    // METODO 2: ver un envío que existe devuelve su respuesta
    @Test
    void getByIdReturnsTheShipment() {
        // Arrange
        when(repository.findById(1L)).thenReturn(Optional.of(envioEn()));

        // Act
        ShipmentResponse respuesta = service.getById(1L);

        // Assert
        assertEquals(1L, respuesta.id());
        assertEquals(ShipmentStatus.CREADO, respuesta.status());
    }

    // METODO 3: un id que no existe lanza ShipmentNotFoundException (→ 404)
    @Test
    void unknownIdThrowsNotFound() {
        // Arrange
        when(repository.findById(99L)).thenReturn(Optional.empty());

        // Act y Assert
        assertThrows(ShipmentNotFoundException.class,
                () -> service.changeStatus(99L, ShipmentStatus.ACEPTADO, "oid-despachador"));
    }

    // METODO 4: pasar a ACEPTADO manda email y ticket de bodega, y publica el evento con el actor
    @Test
    void aceptadoSendsEmailTicketAndEvent() {
        // Arrange
        Shipment envio = envioEn();
        when(repository.findById(1L)).thenReturn(Optional.of(envio));
        guardarDevuelveElMismo();

        // Act
        service.changeStatus(1L, ShipmentStatus.ACEPTADO, "oid-despachador");

        // Assert
        verify(commandPublisher).notifyRecipient(envio);
        verify(commandPublisher).createPickingTicket(envio);
        verifyNoMoreInteractions(commandPublisher);
        verify(eventProducer).publishStatusChanged(envio, ShipmentStatus.CREADO, "oid-despachador");
    }

    // METODO 5: pasar a EN_BODEGA solo pide la etiqueta
    @Test
    void enBodegaRequestsLabel() {
        // Arrange
        Shipment envio = envioEn(ShipmentStatus.ACEPTADO);
        when(repository.findById(1L)).thenReturn(Optional.of(envio));
        guardarDevuelveElMismo();

        // Act
        service.changeStatus(1L, ShipmentStatus.EN_BODEGA, "oid-despachador");

        // Assert
        verify(commandPublisher).requestLabel(envio);
        verifyNoMoreInteractions(commandPublisher);
    }

    // METODO 6: cancelar un envío que venía de ACEPTADO avisa y anula el ticket (ya tenía uno)
    @Test
    void canceladoFromAceptadoCancelsTheTicket() {
        // Arrange
        Shipment envio = envioEn(ShipmentStatus.ACEPTADO);
        when(repository.findById(1L)).thenReturn(Optional.of(envio));
        guardarDevuelveElMismo();

        // Act
        service.changeStatus(1L, ShipmentStatus.CANCELADO, "oid-despachador");

        // Assert
        verify(commandPublisher).notifyRecipient(envio);
        verify(commandPublisher).cancelPickingTicket(envio);
    }

    // METODO 7: cancelar desde CREADO avisa, pero no anula ticket (todavía no existía)
    @Test
    void canceladoFromCreadoDoesNotCancelTicket() {
        // Arrange
        Shipment envio = envioEn();
        when(repository.findById(1L)).thenReturn(Optional.of(envio));
        guardarDevuelveElMismo();

        // Act
        service.changeStatus(1L, ShipmentStatus.CANCELADO, "oid-despachador");

        // Assert
        verify(commandPublisher).notifyRecipient(envio);
        verify(commandPublisher, never()).cancelPickingTicket(any());
    }

    // METODO 8: una transición no permitida no guarda ni avisa a nadie (→ 409)
    @Test
    void invalidTransitionDoesNotSaveNorPublish() {
        // Arrange
        when(repository.findById(1L)).thenReturn(Optional.of(envioEn()));

        // Act y Assert
        assertThrows(InvalidStatusTransitionException.class,
                () -> service.changeStatus(1L, ShipmentStatus.EN_RUTA, "oid-despachador"));
        verify(repository, never()).save(any());
        verifyNoInteractions(commandPublisher, eventProducer);
    }

    // METODO 9: buscar pasa los días a rango con hora y filtra por el cliente (guía 9.3)
    @Test
    void searchConvertsDatesAndFiltersByCustomer() {
        // Arrange
        ShipmentSearchCriteria filtros = new ShipmentSearchCriteria(ShipmentStatus.ACEPTADO,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 19));
        when(repository.search(any(), any(), any(), any())).thenReturn(List.of(envioEn(ShipmentStatus.ACEPTADO)));

        // Act
        List<ShipmentResponse> lista = service.search(filtros, "user-1");

        // Assert: la consulta recibe el día siguiente a las 00:00 como "hasta"
        assertEquals(1, lista.size());
        verify(repository).search(ShipmentStatus.ACEPTADO, "user-1",
                LocalDateTime.of(2026, 11, 1, 0, 0), LocalDateTime.of(2026, 11, 20, 0, 0));
    }
}

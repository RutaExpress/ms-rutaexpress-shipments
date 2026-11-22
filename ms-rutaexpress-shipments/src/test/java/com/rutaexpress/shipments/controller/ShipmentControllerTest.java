package com.rutaexpress.shipments.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.rutaexpress.shipments.dto.ShipmentResponse;
import com.rutaexpress.shipments.dto.ShipmentSearchCriteria;
import com.rutaexpress.shipments.exception.InvalidStatusTransitionException;
import com.rutaexpress.shipments.exception.ShipmentNotFoundException;
import com.rutaexpress.shipments.model.ShipmentStatus;
import com.rutaexpress.shipments.service.ShipmentService;

// test de integración web (@WebMvcTest): levanta solo la capa web (controller + manejador global + JSON)
// y llama a los endpoints como lo haría el BFF, sin servidor real, sin Oracle ni brokers
@WebMvcTest(ShipmentController.class)
class ShipmentControllerTest {

    // MockMvc (simulador de peticiones HTTP): lo crea Spring para el test
    @Autowired
    private MockMvc mockMvc;

    // el service es un mock dentro del contexto de Spring (@MockitoBean)
    @MockitoBean
    private ShipmentService service;

    // apoyo: una respuesta de ejemplo con el estado indicado
    private ShipmentResponse respuesta(ShipmentStatus estado) {
        LocalDateTime fecha = LocalDateTime.of(2026, 11, 19, 10, 0);
        return new ShipmentResponse(1L, "RX-20261119-ABC123", "SRV-1", "Origen 1", "Destino 2",
                "Juan Soto", "juan@correo.cl", "user-1", estado, fecha, fecha);
    }

    // apoyo: el body JSON para crear un envío
    private static final String CREAR_JSON = """
            {"serviceId":"SRV-1","originAddress":"Origen 1","destinationAddress":"Destino 2",
             "recipientName":"Juan Soto","recipientEmail":"juan@correo.cl"}
            """;

    // METODO 1: POST con datos válidos → 201 Created con el envío en CREADO (HU 2)
    @Test
    void createReturns201() throws Exception {
        // Arrange
        when(service.create(any(), eq("user-1"))).thenReturn(respuesta(ShipmentStatus.CREADO));

        // Act y Assert
        mockMvc.perform(post("/api/v1/shipments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-User-Id", "user-1")
                        .content(CREAR_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CREADO"))
                .andExpect(jsonPath("$.trackingNumber").value("RX-20261119-ABC123"));
    }

    // METODO 2: POST con un email sin formato → 400 con el detalle por campo, sin llamar al service
    @Test
    void createWithInvalidEmailReturns400() throws Exception {
        // Arrange: el mismo JSON con el correo malo
        String json = CREAR_JSON.replace("juan@correo.cl", "correo-sin-arroba");

        // Act y Assert
        mockMvc.perform(post("/api/v1/shipments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Error de validación"))
                .andExpect(jsonPath("$..invalidFields.recipientEmail").value("recipientEmail no tiene formato de email"));
        verifyNoInteractions(service);
    }

    // METODO 3: GET de un id que no existe → 404 con el mensaje de la excepción
    @Test
    void getUnknownReturns404() throws Exception {
        // Arrange
        when(service.getById(99L)).thenThrow(new ShipmentNotFoundException(99L));

        // Act y Assert
        mockMvc.perform(get("/api/v1/shipments/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Envío con ID 99 no fue encontrado."));
    }

    // METODO 4: PUT a un estado válido → 200 con el estado nuevo y el actor del header
    @Test
    void changeStatusReturns200() throws Exception {
        // Arrange
        when(service.changeStatus(1L, ShipmentStatus.ACEPTADO, "oid-despachador"))
                .thenReturn(respuesta(ShipmentStatus.ACEPTADO));

        // Act y Assert
        mockMvc.perform(put("/api/v1/shipments/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-User-Id", "oid-despachador")
                        .content("{\"status\":\"ACEPTADO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACEPTADO"));
        verify(service).changeStatus(1L, ShipmentStatus.ACEPTADO, "oid-despachador");
    }

    // METODO 5: PUT a un estado no permitido → 409 (HU 5)
    @Test
    void invalidTransitionReturns409() throws Exception {
        // Arrange
        when(service.changeStatus(eq(1L), eq(ShipmentStatus.EN_RUTA), any()))
                .thenThrow(new InvalidStatusTransitionException(
                        "No se puede pasar de CREADO a EN_RUTA. Permitidos: [ACEPTADO, CANCELADO]"));

        // Act y Assert
        mockMvc.perform(put("/api/v1/shipments/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"EN_RUTA\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Transición de estado no permitida"));
    }

    // METODO 6: PUT con un estado que no existe en el enum → 400 «Cuerpo inválido»
    @Test
    void unknownStatusReturns400() throws Exception {
        // Act y Assert
        mockMvc.perform(put("/api/v1/shipments/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PERDIDO\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Cuerpo inválido"));
        verifyNoInteractions(service);
    }

    // METODO 7: GET con filtros → 200 y el service recibe los filtros y el cliente (guía 9.3)
    @Test
    void listPassesFiltersAndCustomer() throws Exception {
        // Arrange
        when(service.search(any(), any())).thenReturn(List.of(respuesta(ShipmentStatus.ACEPTADO)));

        // Act y Assert
        mockMvc.perform(get("/api/v1/shipments")
                        .param("status", "ACEPTADO")
                        .param("from", "2026-11-01")
                        .param("to", "2026-11-19")
                        .param("customerId", "user-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("ACEPTADO"));
        verify(service).search(new ShipmentSearchCriteria(ShipmentStatus.ACEPTADO,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 19)), "user-1");
    }
}

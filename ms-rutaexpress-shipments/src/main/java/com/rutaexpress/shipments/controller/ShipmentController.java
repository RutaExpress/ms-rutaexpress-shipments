package com.rutaexpress.shipments.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.rutaexpress.shipments.dto.CreateShipmentRequest;
import com.rutaexpress.shipments.dto.ShipmentResponse;
import com.rutaexpress.shipments.dto.ShipmentSearchCriteria;
import com.rutaexpress.shipments.dto.ShipmentStatusUpdateRequest;
import com.rutaexpress.shipments.model.ShipmentStatus;
import com.rutaexpress.shipments.service.ShipmentService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// controlador REST de envíos (solo HTTP): recibe el DTO validado, llama al service y devuelve DTO y código
// lo llama el BFF; X-User-Id es el oid del usuario del token (lo pone el BFF, nunca el front)
@RestController
@RequestMapping("/api/v1/shipments")
@RequiredArgsConstructor
public class ShipmentController {

    // dependencia: el service, inyectado por el constructor que escribe Lombok
    private final ShipmentService service;

    // POST /api/v1/shipments (crear): 201 Created con el envío en CREADO
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ShipmentResponse create(@Valid @RequestBody CreateShipmentRequest request,
                                   @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return service.create(request, userId);
    }

    // GET /api/v1/shipments?status=&from=&to=&customerId= (listar): todos opcionales
    // customerId lo agrega el BFF solo cuando quien pide es un Cliente (ve solo lo suyo)
    @GetMapping
    public List<ShipmentResponse> list(
            @RequestParam(required = false) ShipmentStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String customerId) {
        return service.search(new ShipmentSearchCriteria(status, from, to), customerId);
    }

    // GET /api/v1/shipments/{id} (ver uno): 404 si no existe
    @GetMapping("/{id}")
    public ShipmentResponse get(@PathVariable Long id) {
        return service.getById(id);
    }

    // PUT /api/v1/shipments/{id}/status (cambiar estado): body {"status":"ACEPTADO"}; 409 si no se puede
    @PutMapping("/{id}/status")
    public ShipmentResponse changeStatus(@PathVariable Long id,
                                         @Valid @RequestBody ShipmentStatusUpdateRequest request,
                                         @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return service.changeStatus(id, request.status(), userId);
    }
}

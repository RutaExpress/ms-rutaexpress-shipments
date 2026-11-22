package com.rutaexpress.shipments.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rutaexpress.shipments.dto.CreateShipmentRequest;
import com.rutaexpress.shipments.dto.ShipmentResponse;
import com.rutaexpress.shipments.dto.ShipmentSearchCriteria;
import com.rutaexpress.shipments.exception.ShipmentNotFoundException;
import com.rutaexpress.shipments.messaging.ShipmentCommandPublisher;
import com.rutaexpress.shipments.messaging.ShipmentEventProducer;
import com.rutaexpress.shipments.model.Shipment;
import com.rutaexpress.shipments.model.ShipmentStatus;
import com.rutaexpress.shipments.repository.ShipmentRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// servicio de envíos (reglas de coordinación): guarda en Oracle y decide qué avisar por RabbitMQ y Kafka
// la regla de estados vive en Shipment; aquí se coordina quién hace qué y en qué orden
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class ShipmentService {

    // dependencias: las entrega Spring por el constructor que escribe Lombok (sin @Autowired)
    private final ShipmentRepository repository;
    private final ShipmentCommandPublisher commandPublisher;
    private final ShipmentEventProducer eventProducer;

    // create (crear): arma el envío con Shipment.create, lo guarda y publica SHIPMENT_CREADO en Kafka
    public ShipmentResponse create(CreateShipmentRequest request, String customerId) {
        Shipment envio = Shipment.create(request.serviceId(), request.originAddress(), request.destinationAddress(),
                request.recipientName(), request.recipientEmail(), customerId);
        Shipment guardado = repository.save(envio);
        log.info("[ENVIO-CREADO] id={} tracking={}", guardado.getId(), guardado.getTrackingNumber());
        eventProducer.publishStatusChanged(guardado, null, customerId);   // CREADO no avisa por RabbitMQ (el caso avisa desde ACEPTADO)
        return ShipmentResponse.from(guardado);
    }

    // getById (ver por id): 404 si no existe
    @Transactional(readOnly = true)
    public ShipmentResponse getById(Long id) {
        return ShipmentResponse.from(findOrThrow(id));
    }

    // search (buscar): filtros opcionales; customerId llega solo cuando el que pide es un Cliente
    @Transactional(readOnly = true)
    public List<ShipmentResponse> search(ShipmentSearchCriteria filtros, String customerId) {
        return repository.search(filtros.status(), customerId, filtros.fromDateTime(), filtros.toDateTimeExclusive())
                .stream()
                .map(ShipmentResponse::from)
                .toList();
    }

    // changeStatus (cambiar estado): la regla la revisa Shipment (409 si no se puede); después guarda y avisa
    public ShipmentResponse changeStatus(Long id, ShipmentStatus nuevo, String actorId) {
        Shipment envio = findOrThrow(id);
        ShipmentStatus anterior = envio.changeStatus(nuevo);
        Shipment guardado = repository.save(envio);
        log.info("[ESTADO] envío={} {} -> {}", guardado.getId(), anterior, nuevo);
        publishCommands(guardado, anterior);
        eventProducer.publishStatusChanged(guardado, anterior, actorId);
        return ShipmentResponse.from(guardado);
    }

    // findOrThrow (buscar o lanzar): trae el envío de Oracle o lanza ShipmentNotFoundException (→ 404)
    private Shipment findOrThrow(Long id) {
        return repository.findById(id).orElseThrow(() -> new ShipmentNotFoundException(id));
    }

    // publishCommands (publicar comandos): qué comando de RabbitMQ genera cada estado (tabla del caso)
    private void publishCommands(Shipment envio, ShipmentStatus anterior) {
        switch (envio.getStatus()) {
            case ACEPTADO -> {
                commandPublisher.notifyRecipient(envio);
                commandPublisher.createPickingTicket(envio);
            }
            case EN_BODEGA -> commandPublisher.requestLabel(envio);
            case EN_RUTA, ENTREGADO -> commandPublisher.notifyRecipient(envio);
            case CANCELADO -> {
                commandPublisher.notifyRecipient(envio);
                if (anterior == ShipmentStatus.ACEPTADO || anterior == ShipmentStatus.EN_BODEGA) {
                    commandPublisher.cancelPickingTicket(envio);   // solo si ya tenía ticket
                }
            }
            case CREADO -> { }
        }
    }
}

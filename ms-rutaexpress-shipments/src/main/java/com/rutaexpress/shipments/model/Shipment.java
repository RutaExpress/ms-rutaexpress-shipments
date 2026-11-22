package com.rutaexpress.shipments.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import com.rutaexpress.shipments.exception.InvalidStatusTransitionException;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "shipments")

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Shipment {

    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 40)
    private String trackingNumber;
    @Column(length = 64)
    private String serviceId;
    @Column(length = 255)
    private String originAddress;
    @Column(length = 255)
    private String destinationAddress;
    @Column(length = 120)
    private String recipientName;
    @Column(length = 160)
    private String recipientEmail;
    @Column(length = 64)
    private String customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ShipmentStatus status;

 
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // metodo 
    public static Shipment 
    create(String serviceId, String originAddress, String destinationAddress,
        String recipientName, String recipientEmail, String customerId) {
        Shipment envio = new Shipment();
        envio.trackingNumber = newTrackingNumber();
        envio.serviceId = serviceId;
        envio.originAddress = originAddress;
        envio.destinationAddress = destinationAddress;
        envio.recipientName = recipientName;
        envio.recipientEmail = recipientEmail;
        envio.customerId = customerId;
        envio.status = ShipmentStatus.CREADO;
        // una sola hora para las dos fechas: así createdAt == updatedAt
        LocalDateTime ahora = LocalDateTime.now();
        envio.createdAt = ahora;
        envio.updatedAt = ahora;
        return envio;
    }

    // cambiar estado: pregunta a ShipmentStatus si se puede y devuelve el estado anterior
    public ShipmentStatus changeStatus(ShipmentStatus next) {
        
        if (!status.canTransitionTo(next)) {
            throw new InvalidStatusTransitionException(
                "No se puede pasar de " + status + " a " + next + ". Permitidos: " + status.allowedNext());
        }
        ShipmentStatus anterior = status;
        status = next;
        updatedAt = LocalDateTime.now();
        return anterior;
    }

    // número de seguimiento nuevo: RX- + fecha + 6 caracteres al azar
    private static String newTrackingNumber() {
        return "RX-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }
}
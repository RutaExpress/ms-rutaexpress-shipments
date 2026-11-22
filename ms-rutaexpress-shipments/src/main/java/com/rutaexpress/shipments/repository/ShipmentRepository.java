package com.rutaexpress.shipments.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.rutaexpress.shipments.model.Shipment;
import com.rutaexpress.shipments.model.ShipmentStatus;

// repositorio (acceso a datos) de la tabla shipments: Spring escribe la implementación
public interface ShipmentRepository extends JpaRepository<Shipment, Long> {

    // buscar (search) con filtros opcionales: si un parámetro llega null, no filtra por ese campo
    // customerId (cliente): filtro por cliente que pide la guía 9.3
    @Query("""
            select s from Shipment s
            where (:status is null or s.status = :status)
              and (:customerId is null or s.customerId = :customerId)
              and (:from is null or s.createdAt >= :from)
              and (:to is null or s.createdAt < :to)
            order by s.createdAt desc
            """)
    List<Shipment> search(@Param("status") ShipmentStatus status,
                          @Param("customerId") String customerId,
                          @Param("from") LocalDateTime from,
                          @Param("to") LocalDateTime to);
}

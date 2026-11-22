package com.rutaexpress.shipments.config;

// nombres de Kafka centralizados (caso, sección 9). Los tópicos los crea el compose de rutaexpress-infra
public final class KafkaTopics {

    // tópicos donde publica shipments
    public static final String SHIPMENTS_EVENTS = "shipments.events";   // key = id del envío
    public static final String AUDIT_TIMELINE = "audit.timeline";       // key = eventId

    // tipos de evento (campo "type" del envelope)
    public static final String TYPE_SHIPMENT_PREFIX = "SHIPMENT_";               // SHIPMENT_CREADO, SHIPMENT_ACEPTADO...
    public static final String TYPE_AUDIT_STATUS_CHANGED = "AUDIT_STATUS_CHANGED";

    // acciones de auditoría y nombre del servicio que publica (source)
    public static final String ACTION_CREATION = "CREACION";
    public static final String ACTION_STATUS_CHANGE = "CAMBIO_ESTADO";
    public static final String SOURCE = "ms-rutaexpress-shipments";

    // constructor privado: solo constantes, nadie crea objetos de esta clase
    private KafkaTopics() {
    }
}

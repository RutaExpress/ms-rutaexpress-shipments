package com.rutaexpress.shipments.exception;

// excepción de negocio (envío no encontrado): el manejador global la convierte en 404
public class ShipmentNotFoundException extends RuntimeException {

    // constructor: arma el mensaje con el id que no existe y se lo pasa al padre con super
    public ShipmentNotFoundException(Long id) {
        super("Envío con ID " + id + " no fue encontrado.");
    }
}

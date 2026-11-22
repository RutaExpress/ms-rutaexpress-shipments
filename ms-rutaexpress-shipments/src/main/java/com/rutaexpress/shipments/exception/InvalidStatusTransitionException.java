package com.rutaexpress.shipments.exception;

// excepción de negocio (transición de estado inválida)
public class InvalidStatusTransitionException extends RuntimeException {

    // constructor  recibe el mensaje y se lo pasa al padre con super
    public InvalidStatusTransitionException(String message) {
        super(message);
    }
}
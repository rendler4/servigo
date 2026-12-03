package com.example.servigohex.domain.exceptions;

// Transición de estado no permitida (p. ej. completar una solicitud pendiente) -> 409.
public class InvalidRequestStateException extends RuntimeException {
    public InvalidRequestStateException(String mensaje) {
        super(mensaje);
    }
}

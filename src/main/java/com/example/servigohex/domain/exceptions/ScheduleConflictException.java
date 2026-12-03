package com.example.servigohex.domain.exceptions;

// La cita se cruza con otra ya aceptada del mismo proveedor -> 409.
public class ScheduleConflictException extends RuntimeException {
    public ScheduleConflictException(String mensaje) {
        super(mensaje);
    }
}

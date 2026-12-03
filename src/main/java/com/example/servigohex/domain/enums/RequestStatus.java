package com.example.servigohex.domain.enums;

/**
 * Estados de una solicitud. Transiciones válidas:
 * PENDING -> ACCEPTED | REJECTED, y ACCEPTED -> COMPLETED.
 */
public enum RequestStatus {
    PENDING,
    ACCEPTED,
    REJECTED,
    COMPLETED;

    public boolean puedeCambiarA(RequestStatus nuevo) {
        return switch (this) {
            case PENDING -> nuevo == ACCEPTED || nuevo == REJECTED;
            case ACCEPTED -> nuevo == COMPLETED;
            case REJECTED, COMPLETED -> false;
        };
    }

    // Estados que ocupan la agenda del proveedor: dos de estas citas no pueden traslaparse.
    public boolean ocupaAgenda() {
        return this == ACCEPTED || this == COMPLETED;
    }
}

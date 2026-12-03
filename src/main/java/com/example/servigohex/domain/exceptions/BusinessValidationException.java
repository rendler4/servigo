package com.example.servigohex.domain.exceptions;

// Datos que pasan Bean Validation pero rompen una regla de negocio (horario invertido, plan repetido...) -> 400.
public class BusinessValidationException extends RuntimeException {
    public BusinessValidationException(String mensaje) {
        super(mensaje);
    }
}

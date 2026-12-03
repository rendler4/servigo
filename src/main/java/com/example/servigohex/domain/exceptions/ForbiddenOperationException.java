package com.example.servigohex.domain.exceptions;

// El usuario está autenticado pero no puede operar sobre el recurso (p. ej. no es el dueño) -> 403.
public class ForbiddenOperationException extends RuntimeException {
    public ForbiddenOperationException(String mensaje) {
        super(mensaje);
    }
}

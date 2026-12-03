package com.example.servigohex.domain.enums;

public enum ServiceMode {
    IN_PERSON,  // en persona (el cliente va al lugar del proveedor)
    AT_HOME,    // a domicilio (el proveedor va donde el cliente)
    BOTH;

    // Un servicio BOTH aparece tanto al filtrar por IN_PERSON como por AT_HOME.
    public boolean incluye(ServiceMode buscado) {
        return this == buscado || this == BOTH;
    }
}

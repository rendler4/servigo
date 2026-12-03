package com.example.servigohex.application.ports.out;

import com.example.servigohex.domain.enums.RequestStatus;
import com.example.servigohex.domain.models.ServiceRequest;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ServiceRequestRepositoryPort {

    ServiceRequest save(ServiceRequest solicitud);

    Optional<ServiceRequest> findById(Long id);

    // status null = todos los estados. Ordenadas de la cita más reciente a la más antigua.
    List<ServiceRequest> findByClient(Long clientId, RequestStatus status);

    List<ServiceRequest> findByProvider(Long providerId, RequestStatus status);

    // Citas del proveedor en una fecha que ocupan agenda (aceptadas o completadas).
    List<ServiceRequest> findOccupyingProviderAgenda(Long providerId, LocalDate fecha);

    /**
     * Bloquea la agenda del proveedor hasta que termine la transacción actual
     * (SELECT ... FOR UPDATE sobre su perfil). Así dos aceptaciones simultáneas
     * no pueden pasar ambas la verificación de traslapes.
     */
    void lockProviderAgenda(Long providerId);
}

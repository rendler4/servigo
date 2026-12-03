package com.example.servigohex.infrastructure.adapters.out.persistence;

import com.example.servigohex.application.ports.out.ServiceRequestRepositoryPort;
import com.example.servigohex.domain.enums.RequestStatus;
import com.example.servigohex.domain.exceptions.ResourceNotFoundException;
import com.example.servigohex.domain.models.ServiceRequest;
import com.example.servigohex.infrastructure.adapters.out.persistence.entities.ServiceRequestEntity;
import com.example.servigohex.infrastructure.adapters.out.persistence.repositories.ProfileJpaRepository;
import com.example.servigohex.infrastructure.adapters.out.persistence.repositories.ServiceJpaRepository;
import com.example.servigohex.infrastructure.adapters.out.persistence.repositories.ServiceRequestJpaRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
public class ServiceRequestPersistenceAdapter implements ServiceRequestRepositoryPort {

    private static final EnumSet<RequestStatus> OCUPAN_AGENDA = EnumSet.of(RequestStatus.ACCEPTED, RequestStatus.COMPLETED);

    private final ServiceRequestJpaRepository serviceRequestJpaRepository;
    private final ServiceJpaRepository serviceJpaRepository;
    private final ProfileJpaRepository profileJpaRepository;

    public ServiceRequestPersistenceAdapter(ServiceRequestJpaRepository serviceRequestJpaRepository,
                                            ServiceJpaRepository serviceJpaRepository,
                                            ProfileJpaRepository profileJpaRepository) {
        this.serviceRequestJpaRepository = serviceRequestJpaRepository;
        this.serviceJpaRepository = serviceJpaRepository;
        this.profileJpaRepository = profileJpaRepository;
    }

    @Override
    @Transactional
    public ServiceRequest save(ServiceRequest solicitud) {
        ServiceRequestEntity entity = solicitud.getId() == null
                ? new ServiceRequestEntity()
                : serviceRequestJpaRepository.findById(solicitud.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("No se encontró la solicitud con id " + solicitud.getId()));

        entity.setService(serviceJpaRepository.findById(solicitud.getServiceId())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el servicio con id " + solicitud.getServiceId())));
        entity.setClient(profileJpaRepository.findById(solicitud.getClientId())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el cliente con id " + solicitud.getClientId())));
        entity.setProvider(profileJpaRepository.findById(solicitud.getProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el proveedor con id " + solicitud.getProviderId())));
        entity.setRequestedDate(solicitud.getRequestedDate());
        entity.setRequestedTime(solicitud.getRequestedTime());
        entity.setDurationMinutes(solicitud.getDurationMinutes());
        entity.setMessage(solicitud.getMessage());
        entity.setStatus(solicitud.getStatus());
        entity.setCompletedAt(solicitud.getCompletedAt());

        return toDomain(serviceRequestJpaRepository.saveAndFlush(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ServiceRequest> findById(Long id) {
        return serviceRequestJpaRepository.findById(id).map(ServiceRequestPersistenceAdapter::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceRequest> findByClient(Long clientId, RequestStatus status) {
        return toDomain(status == null
                ? serviceRequestJpaRepository.findByClient_IdOrderByRequestedDateDescRequestedTimeDesc(clientId)
                : serviceRequestJpaRepository.findByClient_IdAndStatusOrderByRequestedDateDescRequestedTimeDesc(clientId, status));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceRequest> findByProvider(Long providerId, RequestStatus status) {
        return toDomain(status == null
                ? serviceRequestJpaRepository.findByProvider_IdOrderByRequestedDateDescRequestedTimeDesc(providerId)
                : serviceRequestJpaRepository.findByProvider_IdAndStatusOrderByRequestedDateDescRequestedTimeDesc(providerId, status));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceRequest> findOccupyingProviderAgenda(Long providerId, LocalDate fecha) {
        return toDomain(serviceRequestJpaRepository.findByProvider_IdAndRequestedDateAndStatusIn(providerId, fecha, OCUPAN_AGENDA));
    }

    // Requiere una transacción abierta (la abre ServiceRequestService.cambiarEstado); el bloqueo dura hasta su commit.
    @Override
    @Transactional
    public void lockProviderAgenda(Long providerId) {
        profileJpaRepository.lockById(providerId)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el proveedor con id " + providerId));
    }

    private static List<ServiceRequest> toDomain(List<ServiceRequestEntity> entidades) {
        return entidades.stream()
                .map(ServiceRequestPersistenceAdapter::toDomain)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    static ServiceRequest toDomain(ServiceRequestEntity e) {
        return ServiceRequest.builder()
                .id(e.getId())
                .serviceId(e.getService().getId())
                .serviceTitle(e.getService().getTitle())
                .clientId(e.getClient().getId())
                .clientName(e.getClient().getFullName())
                .providerId(e.getProvider().getId())
                .providerName(e.getProvider().getFullName())
                .requestedDate(e.getRequestedDate())
                .requestedTime(e.getRequestedTime())
                .durationMinutes(e.getDurationMinutes())
                .message(e.getMessage())
                .status(e.getStatus())
                .completedAt(e.getCompletedAt())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}

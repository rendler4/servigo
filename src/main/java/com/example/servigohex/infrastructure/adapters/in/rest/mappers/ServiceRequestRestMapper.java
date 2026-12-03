package com.example.servigohex.infrastructure.adapters.in.rest.mappers;

import com.example.servigohex.domain.models.ServiceRequest;
import com.example.servigohex.infrastructure.adapters.in.rest.dto.CreateServiceRequestRequest;
import com.example.servigohex.infrastructure.adapters.in.rest.dto.ServiceRequestResponse;

public final class ServiceRequestRestMapper {

    private ServiceRequestRestMapper() {
    }

    public static ServiceRequest toDomain(CreateServiceRequestRequest r) {
        return ServiceRequest.builder()
                .serviceId(r.getServiceId())
                .requestedDate(r.getRequestedDate())
                .requestedTime(r.getRequestedTime())
                .message(r.getMessage())
                .build();
    }

    public static ServiceRequestResponse toResponse(ServiceRequest s) {
        return ServiceRequestResponse.builder()
                .id(s.getId())
                .serviceId(s.getServiceId())
                .serviceTitle(s.getServiceTitle())
                .clientId(s.getClientId())
                .clientName(s.getClientName())
                .providerId(s.getProviderId())
                .providerName(s.getProviderName())
                .requestedDate(s.getRequestedDate())
                .requestedTime(s.getRequestedTime())
                .endTime(s.getRequestedTime().plusMinutes(s.getDurationMinutes()))
                .durationMinutes(s.getDurationMinutes())
                .message(s.getMessage())
                .status(s.getStatus())
                .completedAt(s.getCompletedAt())
                .createdAt(s.getCreatedAt())
                .build();
    }
}

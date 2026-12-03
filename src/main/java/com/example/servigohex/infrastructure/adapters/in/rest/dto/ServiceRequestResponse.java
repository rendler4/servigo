package com.example.servigohex.infrastructure.adapters.in.rest.dto;

import com.example.servigohex.domain.enums.RequestStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

// De cliente y proveedor solo se exponen id y nombre: el contacto ocurre dentro de la app.
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ServiceRequestResponse {

    private Long id;
    private Long serviceId;
    private String serviceTitle;
    private Long clientId;
    private String clientName;
    private Long providerId;
    private String providerName;
    private LocalDate requestedDate;
    private LocalTime requestedTime;
    private LocalTime endTime;
    private Integer durationMinutes;
    private String message;
    private RequestStatus status;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
}

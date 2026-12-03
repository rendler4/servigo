package com.example.servigohex.domain.models;

import com.example.servigohex.domain.enums.RequestStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

// Solicitud o cita que un cliente agenda a un servicio. Al completarse queda como historial.
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ServiceRequest {

    private Long id;
    private Long serviceId;
    private String serviceTitle;
    private Long clientId;
    private String clientName;
    private Long providerId;
    private String providerName;
    private LocalDate requestedDate;
    private LocalTime requestedTime;
    private Integer durationMinutes;
    private String message;
    private RequestStatus status;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public LocalDateTime inicio() {
        return LocalDateTime.of(requestedDate, requestedTime);
    }

    public LocalDateTime fin() {
        return inicio().plusMinutes(durationMinutes);
    }

    // Intervalos semiabiertos [inicio, fin): una cita que empieza justo cuando otra termina no se traslapa.
    public boolean seTraslapaCon(ServiceRequest otra) {
        return inicio().isBefore(otra.fin()) && otra.inicio().isBefore(fin());
    }
}

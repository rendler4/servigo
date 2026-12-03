package com.example.servigohex.infrastructure.adapters.in.rest.dto;

import com.example.servigohex.domain.enums.ServiceMode;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

// Del proveedor solo se expone id y nombre: nunca su correo ni su teléfono.
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ServiceOfferingResponse {

    private Long id;
    private String title;
    private String description;
    private BigDecimal price;
    private Long categoryId;
    private String categoryName;
    private ServiceMode serviceMode;
    private String location;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private Integer durationMinutes;
    private String imageUrl;
    private Boolean active;
    private Long providerId;
    private String providerName;
    private List<Plan> plans;
    private List<Schedule> schedules;
    private LocalDateTime createdAt;

    // Solo en la búsqueda en el mapa (RF05).
    private Double distanceKm;

    public record Plan(Long id, String name, String description, BigDecimal price) {
    }

    public record Schedule(Long id,
                           Integer dayOfWeek,
                           @Schema(type = "string", format = "time", example = "08:00:00") LocalTime startTime,
                           @Schema(type = "string", format = "time", example = "17:00:00") LocalTime endTime) {
    }
}

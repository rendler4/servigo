package com.example.servigohex.domain.models;

import com.example.servigohex.domain.enums.ServiceMode;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Servicio publicado por un proveedor. Se llama ServiceOffering (y no Service)
 * para no confundirlo con la anotación @Service de Spring.
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ServiceOffering {

    private Long id;
    private Long providerId;
    private String providerName;
    private Long categoryId;
    private String categoryName;
    private String title;
    private String description;
    private BigDecimal price;
    private ServiceMode serviceMode;
    private String location;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private Integer durationMinutes;
    private String imageUrl;
    private Boolean active;   // null en una edición = no cambiar el estado

    @Builder.Default
    private List<ServicePlan> plans = new ArrayList<>();

    @Builder.Default
    private List<ServiceSchedule> schedules = new ArrayList<>();

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

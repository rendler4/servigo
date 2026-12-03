package com.example.servigohex.infrastructure.adapters.out.persistence.mappers;

import com.example.servigohex.domain.models.ServiceOffering;
import com.example.servigohex.domain.models.ServicePlan;
import com.example.servigohex.domain.models.ServiceSchedule;
import com.example.servigohex.infrastructure.adapters.out.persistence.entities.ServiceEntity;
import com.example.servigohex.infrastructure.adapters.out.persistence.entities.ServicePlanEntity;
import com.example.servigohex.infrastructure.adapters.out.persistence.entities.ServiceScheduleEntity;

import java.util.ArrayList;
import java.util.stream.Collectors;

/**
 * Entidad -> dominio para servicios. Manual (no MapStruct) porque aplana las
 * relaciones con proveedor y categoría, y la dirección dominio -> entidad la
 * resuelve el adaptador, que necesita sincronizar las colecciones hijas.
 */
public final class ServiceOfferingPersistenceMapper {

    private ServiceOfferingPersistenceMapper() {
    }

    public static ServiceOffering toDomain(ServiceEntity e) {
        return ServiceOffering.builder()
                .id(e.getId())
                .providerId(e.getProvider().getId())
                .providerName(e.getProvider().getFullName())
                .categoryId(e.getCategory().getId())
                .categoryName(e.getCategory().getName())
                .title(e.getTitle())
                .description(e.getDescription())
                .price(e.getPrice())
                .serviceMode(e.getServiceMode())
                .location(e.getLocation())
                .latitude(e.getLatitude())
                .longitude(e.getLongitude())
                .durationMinutes(e.getDurationMinutes())
                .imageUrl(e.getImageUrl())
                .active(e.isActive())
                .plans(e.getPlans().stream()
                        .map(ServiceOfferingPersistenceMapper::toDomain)
                        .collect(Collectors.toCollection(ArrayList::new)))
                .schedules(e.getSchedules().stream()
                        .map(ServiceOfferingPersistenceMapper::toDomain)
                        .collect(Collectors.toCollection(ArrayList::new)))
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    static ServicePlan toDomain(ServicePlanEntity e) {
        return ServicePlan.builder()
                .id(e.getId())
                .name(e.getName())
                .description(e.getDescription())
                .price(e.getPrice())
                .build();
    }

    static ServiceSchedule toDomain(ServiceScheduleEntity e) {
        return ServiceSchedule.builder()
                .id(e.getId())
                .dayOfWeek(e.getDayOfWeek())
                .startTime(e.getStartTime())
                .endTime(e.getEndTime())
                .build();
    }
}

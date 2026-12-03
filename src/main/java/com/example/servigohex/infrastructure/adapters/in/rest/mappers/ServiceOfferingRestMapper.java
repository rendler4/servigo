package com.example.servigohex.infrastructure.adapters.in.rest.mappers;

import com.example.servigohex.domain.models.NearbyServiceOffering;
import com.example.servigohex.domain.models.PageResult;
import com.example.servigohex.domain.models.ServiceOffering;
import com.example.servigohex.domain.models.ServicePlan;
import com.example.servigohex.domain.models.ServiceSchedule;
import com.example.servigohex.infrastructure.adapters.in.rest.dto.PageResponse;
import com.example.servigohex.infrastructure.adapters.in.rest.dto.ServiceOfferingRequest;
import com.example.servigohex.infrastructure.adapters.in.rest.dto.ServiceOfferingResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * DTO <-> dominio para servicios. Manual a propósito: en una edición, plans y
 * schedules en null significan "no cambiar", y MapStruct con @Builder.Default
 * los convertiría en listas vacías (que significan "eliminar todos").
 */
public final class ServiceOfferingRestMapper {

    private ServiceOfferingRestMapper() {
    }

    public static ServiceOffering toDomain(ServiceOfferingRequest r) {
        ServiceOffering servicio = ServiceOffering.builder()
                .title(r.getTitle())
                .description(r.getDescription())
                .price(r.getPrice())
                .categoryId(r.getCategoryId())
                .serviceMode(r.getServiceMode())
                .location(r.getLocation())
                .latitude(r.getLatitude())
                .longitude(r.getLongitude())
                .durationMinutes(r.getDurationMinutes())
                .imageUrl(r.getImageUrl())
                .active(r.getActive())
                .build();
        servicio.setPlans(r.getPlans() == null ? null : r.getPlans().stream()
                .map(p -> ServicePlan.builder().name(p.getName()).description(p.getDescription()).price(p.getPrice()).build())
                .collect(Collectors.toCollection(ArrayList::new)));
        servicio.setSchedules(r.getSchedules() == null ? null : r.getSchedules().stream()
                .map(h -> ServiceSchedule.builder().dayOfWeek(h.getDayOfWeek())
                        .startTime(h.getStartTime()).endTime(h.getEndTime()).build())
                .collect(Collectors.toCollection(ArrayList::new)));
        return servicio;
    }

    public static ServiceOfferingResponse toResponse(ServiceOffering s) {
        return ServiceOfferingResponse.builder()
                .id(s.getId())
                .title(s.getTitle())
                .description(s.getDescription())
                .price(s.getPrice())
                .categoryId(s.getCategoryId())
                .categoryName(s.getCategoryName())
                .serviceMode(s.getServiceMode())
                .location(s.getLocation())
                .latitude(s.getLatitude())
                .longitude(s.getLongitude())
                .durationMinutes(s.getDurationMinutes())
                .imageUrl(s.getImageUrl())
                .active(s.getActive())
                .providerId(s.getProviderId())
                .providerName(s.getProviderName())
                .plans(s.getPlans().stream()
                        .map(p -> new ServiceOfferingResponse.Plan(p.getId(), p.getName(), p.getDescription(), p.getPrice()))
                        .toList())
                .schedules(s.getSchedules().stream()
                        .map(h -> new ServiceOfferingResponse.Schedule(h.getId(), h.getDayOfWeek(), h.getStartTime(), h.getEndTime()))
                        .toList())
                .createdAt(s.getCreatedAt())
                .build();
    }

    public static ServiceOfferingResponse toResponse(NearbyServiceOffering cercano) {
        ServiceOfferingResponse response = toResponse(cercano.service());
        response.setDistanceKm(Math.round(cercano.distanceKm() * 100) / 100.0);
        return response;
    }

    public static PageResponse<ServiceOfferingResponse> toPageResponse(PageResult<ServiceOffering> pagina) {
        List<ServiceOfferingResponse> contenido = pagina.content().stream()
                .map(ServiceOfferingRestMapper::toResponse)
                .toList();
        return new PageResponse<>(contenido, pagina.page(), pagina.size(), pagina.totalElements(), pagina.totalPages());
    }
}

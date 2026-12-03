package com.example.servigohex.infrastructure.adapters.out.persistence;

import com.example.servigohex.application.ports.out.ServiceOfferingRepositoryPort;
import com.example.servigohex.domain.exceptions.ResourceNotFoundException;
import com.example.servigohex.domain.models.PageResult;
import com.example.servigohex.domain.models.ServiceOffering;
import com.example.servigohex.domain.models.ServicePlan;
import com.example.servigohex.domain.models.ServiceSchedule;
import com.example.servigohex.domain.models.ServiceSearchCriteria;
import com.example.servigohex.infrastructure.adapters.out.persistence.entities.ServiceEntity;
import com.example.servigohex.infrastructure.adapters.out.persistence.entities.ServicePlanEntity;
import com.example.servigohex.infrastructure.adapters.out.persistence.entities.ServiceScheduleEntity;
import com.example.servigohex.infrastructure.adapters.out.persistence.mappers.ServiceOfferingPersistenceMapper;
import com.example.servigohex.infrastructure.adapters.out.persistence.repositories.ProfileJpaRepository;
import com.example.servigohex.infrastructure.adapters.out.persistence.repositories.ServiceCategoryJpaRepository;
import com.example.servigohex.infrastructure.adapters.out.persistence.repositories.ServiceJpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class ServiceOfferingPersistenceAdapter implements ServiceOfferingRepositoryPort {

    private final ServiceJpaRepository serviceJpaRepository;
    private final ProfileJpaRepository profileJpaRepository;
    private final ServiceCategoryJpaRepository serviceCategoryJpaRepository;

    public ServiceOfferingPersistenceAdapter(ServiceJpaRepository serviceJpaRepository,
                                             ProfileJpaRepository profileJpaRepository,
                                             ServiceCategoryJpaRepository serviceCategoryJpaRepository) {
        this.serviceJpaRepository = serviceJpaRepository;
        this.profileJpaRepository = profileJpaRepository;
        this.serviceCategoryJpaRepository = serviceCategoryJpaRepository;
    }

    @Override
    @Transactional
    public ServiceOffering save(ServiceOffering servicio) {
        ServiceEntity entity = servicio.getId() == null
                ? new ServiceEntity()
                : serviceJpaRepository.findById(servicio.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("No se encontró el servicio con id " + servicio.getId()));

        entity.setProvider(profileJpaRepository.findById(servicio.getProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el proveedor con id " + servicio.getProviderId())));
        entity.setCategory(serviceCategoryJpaRepository.findById(servicio.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la categoría con id " + servicio.getCategoryId())));
        entity.setTitle(servicio.getTitle());
        entity.setDescription(servicio.getDescription());
        entity.setPrice(servicio.getPrice());
        entity.setServiceMode(servicio.getServiceMode());
        entity.setLocation(servicio.getLocation());
        entity.setLatitude(servicio.getLatitude());
        entity.setLongitude(servicio.getLongitude());
        entity.setDurationMinutes(servicio.getDurationMinutes());
        entity.setImageUrl(servicio.getImageUrl());
        entity.setActive(Boolean.TRUE.equals(servicio.getActive()));

        sincronizarPlanes(entity, servicio.getPlans());
        sincronizarHorarios(entity, servicio.getSchedules());

        return ServiceOfferingPersistenceMapper.toDomain(serviceJpaRepository.saveAndFlush(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ServiceOffering> findById(Long id) {
        return serviceJpaRepository.findById(id).map(ServiceOfferingPersistenceMapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<ServiceOffering> searchActive(ServiceSearchCriteria criterios) {
        PageRequest pagina = PageRequest.of(criterios.getPage(), criterios.getSize(),
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id")));
        Page<ServiceEntity> resultado = serviceJpaRepository.findAll(
                ServiceSpecifications.activosQueCumplen(criterios), pagina);
        return new PageResult<>(
                resultado.getContent().stream()
                        .map(ServiceOfferingPersistenceMapper::toDomain)
                        .collect(Collectors.toCollection(ArrayList::new)),
                resultado.getNumber(), resultado.getSize(),
                resultado.getTotalElements(), resultado.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceOffering> findActiveWithin(BigDecimal minLat, BigDecimal maxLat, BigDecimal minLng, BigDecimal maxLng) {
        return serviceJpaRepository.findActiveWithin(minLat, maxLat, minLng, maxLng).stream()
                .map(ServiceOfferingPersistenceMapper::toDomain)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    /**
     * Actualiza en sitio los planes que se conservan (mismo nombre, sin distinguir
     * mayúsculas) y solo borra/crea los que cambian. Borrar y reinsertar todos
     * chocaría con la restricción única (service_id, name): Hibernate ejecuta los
     * INSERT antes que los DELETE al hacer flush.
     */
    private static void sincronizarPlanes(ServiceEntity entity, List<ServicePlan> planes) {
        Map<String, ServicePlanEntity> actuales = entity.getPlans().stream()
                .collect(Collectors.toMap(p -> clave(p.getName()), Function.identity()));
        Set<String> conservados = new HashSet<>();
        List<ServicePlanEntity> nuevos = new ArrayList<>();

        for (ServicePlan plan : planes) {
            String clave = clave(plan.getName());
            conservados.add(clave);
            ServicePlanEntity destino = actuales.get(clave);
            if (destino == null) {
                destino = new ServicePlanEntity();
                destino.setService(entity);
                nuevos.add(destino);
            }
            destino.setName(plan.getName().trim());
            destino.setDescription(plan.getDescription());
            destino.setPrice(plan.getPrice());
        }
        entity.getPlans().removeIf(p -> !conservados.contains(clave(p.getName())));
        entity.getPlans().addAll(nuevos);
    }

    private static void sincronizarHorarios(ServiceEntity entity, List<ServiceSchedule> horarios) {
        entity.getSchedules().clear();
        for (ServiceSchedule h : horarios) {
            ServiceScheduleEntity e = new ServiceScheduleEntity();
            e.setService(entity);
            e.setDayOfWeek(h.getDayOfWeek());
            e.setStartTime(h.getStartTime());
            e.setEndTime(h.getEndTime());
            entity.getSchedules().add(e);
        }
    }

    private static String clave(String nombre) {
        return nombre.trim().toLowerCase(Locale.ROOT);
    }
}

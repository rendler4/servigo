package com.example.servigohex.application.ports.out;

import com.example.servigohex.domain.models.PageResult;
import com.example.servigohex.domain.models.ServiceOffering;
import com.example.servigohex.domain.models.ServiceSearchCriteria;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface ServiceOfferingRepositoryPort {

    // Crea (id null) o actualiza el servicio junto con sus planes y horarios.
    ServiceOffering save(ServiceOffering servicio);

    Optional<ServiceOffering> findById(Long id);

    PageResult<ServiceOffering> searchActive(ServiceSearchCriteria criterios);

    // Servicios activos dentro de una caja de coordenadas (filtro previo de la búsqueda por radio).
    List<ServiceOffering> findActiveWithin(BigDecimal minLat, BigDecimal maxLat, BigDecimal minLng, BigDecimal maxLng);
}

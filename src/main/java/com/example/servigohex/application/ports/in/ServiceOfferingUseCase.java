package com.example.servigohex.application.ports.in;

import com.example.servigohex.domain.models.NearbyServiceOffering;
import com.example.servigohex.domain.models.PageResult;
import com.example.servigohex.domain.models.ServiceOffering;
import com.example.servigohex.domain.models.ServiceSearchCriteria;

import java.util.List;

public interface ServiceOfferingUseCase {

    // RF03: el proveedor autenticado (por su correo del JWT) publica un servicio con planes y horarios.
    ServiceOffering publicar(String providerEmail, ServiceOffering servicio);

    // RF04: catálogo de servicios activos con filtros y paginación.
    PageResult<ServiceOffering> buscar(ServiceSearchCriteria criterios);

    // RF05: servicios activos dentro de un radio, ordenados por distancia.
    List<NearbyServiceOffering> buscarCercanos(double lat, double lng, double radiusKm);

    // RF06: detalle; un servicio inactivo solo lo ve su dueño. requesterEmail es null si no hay token.
    ServiceOffering detalle(Long id, String requesterEmail);

    // RF07: el dueño edita su servicio, sus planes y horarios, o lo desactiva.
    ServiceOffering actualizar(Long id, String providerEmail, ServiceOffering cambios);
}

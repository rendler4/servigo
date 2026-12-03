package com.example.servigohex.application.services;

import com.example.servigohex.application.ports.in.ServiceOfferingUseCase;
import com.example.servigohex.application.ports.out.ProfileRepositoryPort;
import com.example.servigohex.application.ports.out.ServiceCategoryRepositoryPort;
import com.example.servigohex.application.ports.out.ServiceOfferingRepositoryPort;
import com.example.servigohex.domain.enums.UserType;
import com.example.servigohex.domain.exceptions.BusinessValidationException;
import com.example.servigohex.domain.exceptions.ForbiddenOperationException;
import com.example.servigohex.domain.exceptions.ResourceNotFoundException;
import com.example.servigohex.domain.models.GeoUtils;
import com.example.servigohex.domain.models.NearbyServiceOffering;
import com.example.servigohex.domain.models.PageResult;
import com.example.servigohex.domain.models.Profile;
import com.example.servigohex.domain.models.ServiceOffering;
import com.example.servigohex.domain.models.ServicePlan;
import com.example.servigohex.domain.models.ServiceSchedule;
import com.example.servigohex.domain.models.ServiceSearchCriteria;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class ServiceOfferingService implements ServiceOfferingUseCase {

    static final int DURACION_POR_DEFECTO_MIN = 60;
    static final int TAMANO_PAGINA_POR_DEFECTO = 10;
    static final int TAMANO_PAGINA_MAXIMO = 50;
    static final double RADIO_MAXIMO_KM = 50;

    private final ServiceOfferingRepositoryPort serviceOfferingRepositoryPort;
    private final ServiceCategoryRepositoryPort serviceCategoryRepositoryPort;
    private final ProfileRepositoryPort profileRepositoryPort;

    public ServiceOfferingService(ServiceOfferingRepositoryPort serviceOfferingRepositoryPort,
                                  ServiceCategoryRepositoryPort serviceCategoryRepositoryPort,
                                  ProfileRepositoryPort profileRepositoryPort) {
        this.serviceOfferingRepositoryPort = serviceOfferingRepositoryPort;
        this.serviceCategoryRepositoryPort = serviceCategoryRepositoryPort;
        this.profileRepositoryPort = profileRepositoryPort;
    }

    @Override
    public ServiceOffering publicar(String providerEmail, ServiceOffering servicio) {
        Profile proveedor = buscarPerfil(providerEmail);
        if (proveedor.getUserType() != UserType.PROVIDER) {
            throw new ForbiddenOperationException("Solo un proveedor puede publicar servicios");
        }
        validarCategoria(servicio.getCategoryId());

        List<ServicePlan> planes = servicio.getPlans() == null ? new ArrayList<>() : servicio.getPlans();
        List<ServiceSchedule> horarios = servicio.getSchedules() == null ? new ArrayList<>() : servicio.getSchedules();
        validarPlanes(planes);
        validarHorarios(horarios);

        servicio.setId(null);
        servicio.setProviderId(proveedor.getId());
        servicio.setActive(true);
        if (servicio.getDurationMinutes() == null) {
            servicio.setDurationMinutes(DURACION_POR_DEFECTO_MIN);
        }
        planes.forEach(plan -> plan.setId(null));
        horarios.forEach(horario -> horario.setId(null));
        servicio.setPlans(planes);
        servicio.setSchedules(horarios);

        return serviceOfferingRepositoryPort.save(servicio);
    }

    @Override
    public PageResult<ServiceOffering> buscar(ServiceSearchCriteria criterios) {
        if (criterios.getMinPrice() != null && criterios.getMaxPrice() != null
                && criterios.getMinPrice().compareTo(criterios.getMaxPrice()) > 0) {
            throw new BusinessValidationException("El precio mínimo no puede ser mayor que el máximo");
        }
        criterios.setText(textoONulo(criterios.getText()));
        criterios.setCity(textoONulo(criterios.getCity()));
        criterios.setPage(Math.max(criterios.getPage(), 0));
        int size = criterios.getSize() <= 0 ? TAMANO_PAGINA_POR_DEFECTO : criterios.getSize();
        criterios.setSize(Math.min(size, TAMANO_PAGINA_MAXIMO));
        return serviceOfferingRepositoryPort.searchActive(criterios);
    }

    @Override
    public List<NearbyServiceOffering> buscarCercanos(double lat, double lng, double radiusKm) {
        if (lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            throw new BusinessValidationException("Coordenadas fuera de rango (lat -90..90, lng -180..180)");
        }
        if (radiusKm <= 0 || radiusKm > RADIO_MAXIMO_KM) {
            throw new BusinessValidationException("El radio debe ser mayor que 0 y máximo " + (int) RADIO_MAXIMO_KM + " km");
        }

        double dLat = GeoUtils.deltaLatitud(radiusKm);
        double dLng = GeoUtils.deltaLongitud(radiusKm, lat);
        List<ServiceOffering> candidatos = serviceOfferingRepositoryPort.findActiveWithin(
                BigDecimal.valueOf(lat - dLat), BigDecimal.valueOf(lat + dLat),
                BigDecimal.valueOf(lng - dLng), BigDecimal.valueOf(lng + dLng));

        // La caja es un filtro grueso; el radio real se aplica con haversine.
        return candidatos.stream()
                .map(s -> new NearbyServiceOffering(s, GeoUtils.distanciaKm(lat, lng,
                        s.getLatitude().doubleValue(), s.getLongitude().doubleValue())))
                .filter(n -> n.distanceKm() <= radiusKm)
                .sorted(Comparator.comparingDouble(NearbyServiceOffering::distanceKm))
                .toList();
    }

    @Override
    public ServiceOffering detalle(Long id, String requesterEmail) {
        ServiceOffering servicio = buscarServicio(id);
        if (Boolean.TRUE.equals(servicio.getActive())) {
            return servicio;
        }
        // Un servicio inactivo solo lo ve su dueño; a los demás se les responde 404 para no revelar que existe.
        boolean esDueno = requesterEmail != null && profileRepositoryPort.findByEmail(requesterEmail)
                .map(p -> p.getId().equals(servicio.getProviderId()))
                .orElse(false);
        if (!esDueno) {
            throw noEncontrado(id);
        }
        return servicio;
    }

    @Override
    public ServiceOffering actualizar(Long id, String providerEmail, ServiceOffering cambios) {
        ServiceOffering existente = buscarServicio(id);
        Profile solicitante = buscarPerfil(providerEmail);
        if (!solicitante.getId().equals(existente.getProviderId())) {
            throw new ForbiddenOperationException("Solo el dueño del servicio puede editarlo");
        }
        validarCategoria(cambios.getCategoryId());

        existente.setCategoryId(cambios.getCategoryId());
        existente.setTitle(cambios.getTitle());
        existente.setDescription(cambios.getDescription());
        existente.setPrice(cambios.getPrice());
        existente.setServiceMode(cambios.getServiceMode());
        existente.setLocation(cambios.getLocation());
        existente.setLatitude(cambios.getLatitude());
        existente.setLongitude(cambios.getLongitude());
        existente.setImageUrl(cambios.getImageUrl());
        if (cambios.getDurationMinutes() != null) {
            existente.setDurationMinutes(cambios.getDurationMinutes());
        }
        if (cambios.getActive() != null) {
            existente.setActive(cambios.getActive());
        }
        // Listas omitidas (null) se conservan; una lista vacía elimina todos los planes u horarios.
        if (cambios.getPlans() != null) {
            validarPlanes(cambios.getPlans());
            existente.setPlans(cambios.getPlans());
        }
        if (cambios.getSchedules() != null) {
            validarHorarios(cambios.getSchedules());
            existente.setSchedules(cambios.getSchedules());
        }

        return serviceOfferingRepositoryPort.save(existente);
    }

    private Profile buscarPerfil(String email) {
        return profileRepositoryPort.findByEmail(email)
                .orElseThrow(() -> new ForbiddenOperationException("El usuario autenticado no tiene un perfil válido"));
    }

    private ServiceOffering buscarServicio(Long id) {
        return serviceOfferingRepositoryPort.findById(id).orElseThrow(() -> noEncontrado(id));
    }

    private static ResourceNotFoundException noEncontrado(Long id) {
        return new ResourceNotFoundException("No se encontró el servicio con id " + id);
    }

    private void validarCategoria(Long categoryId) {
        serviceCategoryRepositoryPort.findById(categoryId)
                .filter(c -> c.isActive())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe una categoría activa con id " + categoryId));
    }

    private static void validarPlanes(List<ServicePlan> planes) {
        Set<String> nombres = new HashSet<>();
        for (ServicePlan plan : planes) {
            if (!nombres.add(plan.getName().trim().toLowerCase(Locale.ROOT))) {
                throw new BusinessValidationException("El plan '" + plan.getName() + "' está repetido");
            }
        }
    }

    private static void validarHorarios(List<ServiceSchedule> horarios) {
        for (ServiceSchedule h : horarios) {
            if (!h.getStartTime().isBefore(h.getEndTime())) {
                throw new BusinessValidationException("La hora de inicio debe ser anterior a la hora de fin");
            }
        }
        for (int i = 0; i < horarios.size(); i++) {
            for (int j = i + 1; j < horarios.size(); j++) {
                ServiceSchedule a = horarios.get(i);
                ServiceSchedule b = horarios.get(j);
                boolean mismoDia = a.getDayOfWeek().equals(b.getDayOfWeek());
                if (mismoDia && a.getStartTime().isBefore(b.getEndTime()) && b.getStartTime().isBefore(a.getEndTime())) {
                    throw new BusinessValidationException("Hay horarios traslapados el mismo día (" + a.getDayOfWeek() + ")");
                }
            }
        }
    }

    private static String textoONulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}

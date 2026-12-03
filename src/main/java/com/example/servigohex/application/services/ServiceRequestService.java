package com.example.servigohex.application.services;

import com.example.servigohex.application.ports.in.ServiceRequestUseCase;
import com.example.servigohex.application.ports.out.ProfileRepositoryPort;
import com.example.servigohex.application.ports.out.ServiceOfferingRepositoryPort;
import com.example.servigohex.application.ports.out.ServiceRequestRepositoryPort;
import com.example.servigohex.domain.enums.RequestStatus;
import com.example.servigohex.domain.enums.UserType;
import com.example.servigohex.domain.exceptions.BusinessValidationException;
import com.example.servigohex.domain.exceptions.ForbiddenOperationException;
import com.example.servigohex.domain.exceptions.InvalidRequestStateException;
import com.example.servigohex.domain.exceptions.ResourceNotFoundException;
import com.example.servigohex.domain.exceptions.ScheduleConflictException;
import com.example.servigohex.domain.models.Profile;
import com.example.servigohex.domain.models.ServiceOffering;
import com.example.servigohex.domain.models.ServiceRequest;
import com.example.servigohex.domain.models.ServiceSchedule;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;

@Service
public class ServiceRequestService implements ServiceRequestUseCase {

    private final ServiceRequestRepositoryPort serviceRequestRepositoryPort;
    private final ServiceOfferingRepositoryPort serviceOfferingRepositoryPort;
    private final ProfileRepositoryPort profileRepositoryPort;
    private final Clock clock;

    public ServiceRequestService(ServiceRequestRepositoryPort serviceRequestRepositoryPort,
                                 ServiceOfferingRepositoryPort serviceOfferingRepositoryPort,
                                 ProfileRepositoryPort profileRepositoryPort,
                                 Clock clock) {
        this.serviceRequestRepositoryPort = serviceRequestRepositoryPort;
        this.serviceOfferingRepositoryPort = serviceOfferingRepositoryPort;
        this.profileRepositoryPort = profileRepositoryPort;
        this.clock = clock;
    }

    @Override
    public ServiceRequest agendar(String clientEmail, ServiceRequest solicitud) {
        Profile cliente = buscarPerfil(clientEmail);
        if (cliente.getUserType() != UserType.CLIENT) {
            throw new ForbiddenOperationException("Solo un cliente puede agendar solicitudes");
        }
        ServiceOffering servicio = serviceOfferingRepositoryPort.findById(solicitud.getServiceId())
                .filter(s -> Boolean.TRUE.equals(s.getActive()))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No existe un servicio activo con id " + solicitud.getServiceId()));
        if (cliente.getId().equals(servicio.getProviderId())) {
            throw new BusinessValidationException("No puedes agendar tu propio servicio");
        }

        // provider_id y la duración se copian del servicio (igual que el trigger del script SQL).
        solicitud.setId(null);
        solicitud.setClientId(cliente.getId());
        solicitud.setProviderId(servicio.getProviderId());
        solicitud.setDurationMinutes(servicio.getDurationMinutes());
        solicitud.setStatus(RequestStatus.PENDING);
        solicitud.setCompletedAt(null);

        if (!solicitud.inicio().isAfter(LocalDateTime.now(clock))) {
            throw new BusinessValidationException("La cita debe ser en una fecha y hora futuras");
        }
        validarDentroDeHorario(solicitud, servicio.getSchedules());
        // Disponibilidad real: las pendientes no ocupan agenda, las aceptadas sí.
        validarSinTraslape(solicitud, "Ese horario ya está ocupado por otra cita aceptada del proveedor");

        return serviceRequestRepositoryPort.save(solicitud);
    }

    @Override
    public List<ServiceRequest> misSolicitudes(String email, RequestStatus status) {
        Profile perfil = buscarPerfil(email);
        return perfil.getUserType() == UserType.PROVIDER
                ? serviceRequestRepositoryPort.findByProvider(perfil.getId(), status)
                : serviceRequestRepositoryPort.findByClient(perfil.getId(), status);
    }

    // Transaccional: el bloqueo de la agenda se mantiene desde la verificación de traslapes hasta el guardado.
    @Override
    @Transactional
    public ServiceRequest cambiarEstado(Long id, String providerEmail, RequestStatus nuevoEstado) {
        ServiceRequest solicitud = serviceRequestRepositoryPort.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la solicitud con id " + id));
        Profile solicitante = buscarPerfil(providerEmail);
        if (!solicitante.getId().equals(solicitud.getProviderId())) {
            throw new ForbiddenOperationException("Solo el proveedor de la solicitud puede cambiar su estado");
        }
        if (!solicitud.getStatus().puedeCambiarA(nuevoEstado)) {
            throw new InvalidRequestStateException("No se puede pasar una solicitud de "
                    + solicitud.getStatus() + " a " + nuevoEstado);
        }

        if (nuevoEstado == RequestStatus.ACCEPTED) {
            serviceRequestRepositoryPort.lockProviderAgenda(solicitud.getProviderId());
            validarSinTraslape(solicitud, "No se puede aceptar: se cruza con otra cita ya aceptada");
        }
        solicitud.setStatus(nuevoEstado);
        if (nuevoEstado == RequestStatus.COMPLETED) {
            solicitud.setCompletedAt(LocalDateTime.now(clock));
        }
        return serviceRequestRepositoryPort.save(solicitud);
    }

    private Profile buscarPerfil(String email) {
        return profileRepositoryPort.findByEmail(email)
                .orElseThrow(() -> new ForbiddenOperationException("El usuario autenticado no tiene un perfil válido"));
    }

    // La cita completa [inicio, inicio + duración] debe caber en un horario del día (0 = domingo ... 6 = sábado).
    private static void validarDentroDeHorario(ServiceRequest solicitud, List<ServiceSchedule> horarios) {
        int dia = solicitud.getRequestedDate().getDayOfWeek().getValue() % 7;
        LocalTime inicio = solicitud.getRequestedTime();
        LocalTime fin = inicio.plusMinutes(solicitud.getDurationMinutes());
        boolean cruzaMedianoche = !fin.isAfter(inicio);

        boolean cabe = !cruzaMedianoche && horarios.stream().anyMatch(h ->
                h.getDayOfWeek() == dia && !inicio.isBefore(h.getStartTime()) && !fin.isAfter(h.getEndTime()));
        if (!cabe) {
            throw new BusinessValidationException("La cita (" + inicio + " a " + fin
                    + ") no cabe en ningún horario de atención del proveedor ese día");
        }
    }

    private void validarSinTraslape(ServiceRequest solicitud, String mensaje) {
        boolean ocupado = serviceRequestRepositoryPort
                .findOccupyingProviderAgenda(solicitud.getProviderId(), solicitud.getRequestedDate()).stream()
                .filter(otra -> !Objects.equals(otra.getId(), solicitud.getId()))
                .anyMatch(solicitud::seTraslapaCon);
        if (ocupado) {
            throw new ScheduleConflictException(mensaje);
        }
    }
}

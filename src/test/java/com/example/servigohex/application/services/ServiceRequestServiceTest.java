package com.example.servigohex.application.services;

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServiceRequestServiceTest {

    // "Ahora" fijo: miércoles 2 de diciembre de 2026, 10:00 en Bogotá.
    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
    private static final Clock RELOJ = Clock.fixed(
            ZonedDateTime.of(2026, 12, 2, 10, 0, 0, 0, BOGOTA).toInstant(), BOGOTA);
    private static final LocalDate LUNES = LocalDate.of(2026, 12, 7);
    private static final LocalDate MARTES = LocalDate.of(2026, 12, 8);
    private static final String CLIENTE = "ana@servigo.co";
    private static final String PROVEEDOR = "luis@servigo.co";

    @Mock
    private ServiceRequestRepositoryPort serviceRequestRepositoryPort;

    @Mock
    private ServiceOfferingRepositoryPort serviceOfferingRepositoryPort;

    @Mock
    private ProfileRepositoryPort profileRepositoryPort;

    private ServiceRequestService service;

    private final Profile cliente = Profile.builder().id(1L).email(CLIENTE).userType(UserType.CLIENT).build();
    private final Profile proveedor = Profile.builder().id(2L).email(PROVEEDOR).userType(UserType.PROVIDER).build();

    @BeforeEach
    void setUp() {
        service = new ServiceRequestService(serviceRequestRepositoryPort, serviceOfferingRepositoryPort,
                profileRepositoryPort, RELOJ);
    }

    // Servicio de 90 minutos que atiende los lunes (día 1) de 08:00 a 12:00 y de 14:00 a 17:00.
    private ServiceOffering servicio() {
        return ServiceOffering.builder()
                .id(10L).providerId(2L).active(true).durationMinutes(90)
                .schedules(new ArrayList<>(List.of(
                        horario(1, "08:00", "12:00"),
                        horario(1, "14:00", "17:00"))))
                .build();
    }

    private static ServiceSchedule horario(int dia, String inicio, String fin) {
        return ServiceSchedule.builder().dayOfWeek(dia)
                .startTime(LocalTime.parse(inicio)).endTime(LocalTime.parse(fin)).build();
    }

    private static ServiceRequest pedido(LocalDate fecha, String hora) {
        return ServiceRequest.builder().serviceId(10L).requestedDate(fecha)
                .requestedTime(LocalTime.parse(hora)).message("Fuga en el baño").build();
    }

    private static ServiceRequest aceptada(Long id, LocalDate fecha, String hora) {
        return ServiceRequest.builder().id(id).serviceId(10L).providerId(2L).clientId(3L)
                .requestedDate(fecha).requestedTime(LocalTime.parse(hora)).durationMinutes(90)
                .status(RequestStatus.ACCEPTED).build();
    }

    private void clienteYServicio() {
        when(profileRepositoryPort.findByEmail(CLIENTE)).thenReturn(Optional.of(cliente));
        when(serviceOfferingRepositoryPort.findById(10L)).thenReturn(Optional.of(servicio()));
    }

    @Nested
    class Agendar {

        @Test
        void dentroDeHorarioYSinCruces_creaPendienteConProveedorYDuracionDelServicio() {
            clienteYServicio();
            when(serviceRequestRepositoryPort.findOccupyingProviderAgenda(2L, LUNES)).thenReturn(List.of());
            when(serviceRequestRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

            ServiceRequest result = service.agendar(CLIENTE, pedido(LUNES, "09:00"));

            assertThat(result.getStatus()).isEqualTo(RequestStatus.PENDING);
            assertThat(result.getClientId()).isEqualTo(1L);
            assertThat(result.getProviderId()).isEqualTo(2L);
            assertThat(result.getDurationMinutes()).isEqualTo(90);
            assertThat(result.getId()).isNull();
        }

        @Test
        void citaQueTerminaJustoAlCierreDelHorario_esValida() {
            clienteYServicio();
            when(serviceRequestRepositoryPort.findOccupyingProviderAgenda(2L, LUNES)).thenReturn(List.of());
            when(serviceRequestRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

            assertThat(service.agendar(CLIENTE, pedido(LUNES, "10:30")).getRequestedTime()).isEqualTo(LocalTime.of(10, 30));
        }

        @Test
        void citaQueSePasaDelCierreDelHorario_lanzaBusinessValidation() {
            clienteYServicio();

            assertThatThrownBy(() -> service.agendar(CLIENTE, pedido(LUNES, "11:00")))
                    .isInstanceOf(BusinessValidationException.class)
                    .hasMessageContaining("no cabe");
            verify(serviceRequestRepositoryPort, never()).save(any());
        }

        @Test
        void diaSinHorarioDeAtencion_lanzaBusinessValidation() {
            clienteYServicio();

            assertThatThrownBy(() -> service.agendar(CLIENTE, pedido(MARTES, "09:00")))
                    .isInstanceOf(BusinessValidationException.class);
        }

        @Test
        void citaQueCruzaLaMedianoche_lanzaBusinessValidation() {
            when(profileRepositoryPort.findByEmail(CLIENTE)).thenReturn(Optional.of(cliente));
            ServiceOffering nocturno = servicio();
            nocturno.setSchedules(new ArrayList<>(List.of(horario(1, "22:00", "23:59"))));
            when(serviceOfferingRepositoryPort.findById(10L)).thenReturn(Optional.of(nocturno));

            assertThatThrownBy(() -> service.agendar(CLIENTE, pedido(LUNES, "23:00")))
                    .isInstanceOf(BusinessValidationException.class);
        }

        @Test
        void fechaPasada_lanzaBusinessValidation() {
            clienteYServicio();

            assertThatThrownBy(() -> service.agendar(CLIENTE, pedido(LocalDate.of(2026, 11, 30), "09:00")))
                    .isInstanceOf(BusinessValidationException.class)
                    .hasMessageContaining("futuras");
        }

        @Test
        void horaYaPasadaDeHoy_lanzaBusinessValidation() {
            clienteYServicio();

            assertThatThrownBy(() -> service.agendar(CLIENTE, pedido(LocalDate.of(2026, 12, 2), "09:59")))
                    .isInstanceOf(BusinessValidationException.class);
        }

        @Test
        void seCruzaConUnaCitaAceptada_lanzaScheduleConflict() {
            clienteYServicio();
            when(serviceRequestRepositoryPort.findOccupyingProviderAgenda(2L, LUNES))
                    .thenReturn(List.of(aceptada(50L, LUNES, "10:00")));

            assertThatThrownBy(() -> service.agendar(CLIENTE, pedido(LUNES, "09:00")))
                    .isInstanceOf(ScheduleConflictException.class);
            verify(serviceRequestRepositoryPort, never()).save(any());
        }

        @Test
        void citaAceptadaQueEmpiezaJustoCuandoTerminaLaNueva_noEsCruce() {
            clienteYServicio();
            when(serviceRequestRepositoryPort.findOccupyingProviderAgenda(2L, LUNES))
                    .thenReturn(List.of(aceptada(50L, LUNES, "10:30")));
            when(serviceRequestRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

            assertThat(service.agendar(CLIENTE, pedido(LUNES, "09:00")).getStatus()).isEqualTo(RequestStatus.PENDING);
        }

        @Test
        void usuarioProveedor_lanzaForbidden() {
            when(profileRepositoryPort.findByEmail(PROVEEDOR)).thenReturn(Optional.of(proveedor));

            assertThatThrownBy(() -> service.agendar(PROVEEDOR, pedido(LUNES, "09:00")))
                    .isInstanceOf(ForbiddenOperationException.class);
        }

        @Test
        void perfilInexistente_lanzaForbidden() {
            when(profileRepositoryPort.findByEmail("nadie@servigo.co")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.agendar("nadie@servigo.co", pedido(LUNES, "09:00")))
                    .isInstanceOf(ForbiddenOperationException.class);
        }

        @Test
        void servicioInactivoOInexistente_lanzaResourceNotFound() {
            when(profileRepositoryPort.findByEmail(CLIENTE)).thenReturn(Optional.of(cliente));
            ServiceOffering inactivo = servicio();
            inactivo.setActive(false);
            when(serviceOfferingRepositoryPort.findById(10L)).thenReturn(Optional.of(inactivo));

            assertThatThrownBy(() -> service.agendar(CLIENTE, pedido(LUNES, "09:00")))
                    .isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        void clienteIgualAlProveedorDelServicio_lanzaBusinessValidation() {
            when(profileRepositoryPort.findByEmail(CLIENTE)).thenReturn(Optional.of(cliente));
            ServiceOffering propio = servicio();
            propio.setProviderId(cliente.getId());
            when(serviceOfferingRepositoryPort.findById(10L)).thenReturn(Optional.of(propio));

            assertThatThrownBy(() -> service.agendar(CLIENTE, pedido(LUNES, "09:00")))
                    .isInstanceOf(BusinessValidationException.class)
                    .hasMessageContaining("propio");
        }
    }

    @Nested
    class MisSolicitudes {

        @Test
        void cliente_veLasQueHizo() {
            when(profileRepositoryPort.findByEmail(CLIENTE)).thenReturn(Optional.of(cliente));
            List<ServiceRequest> esperadas = List.of(aceptada(1L, LUNES, "09:00"));
            when(serviceRequestRepositoryPort.findByClient(1L, RequestStatus.ACCEPTED)).thenReturn(esperadas);

            assertThat(service.misSolicitudes(CLIENTE, RequestStatus.ACCEPTED)).isSameAs(esperadas);
            verify(serviceRequestRepositoryPort, never()).findByProvider(any(), any());
        }

        @Test
        void proveedor_veLasQueRecibio() {
            when(profileRepositoryPort.findByEmail(PROVEEDOR)).thenReturn(Optional.of(proveedor));
            when(serviceRequestRepositoryPort.findByProvider(2L, null)).thenReturn(List.of());

            assertThat(service.misSolicitudes(PROVEEDOR, null)).isEmpty();
            verify(serviceRequestRepositoryPort, never()).findByClient(any(), any());
        }
    }

    @Nested
    class CambiarEstado {

        private ServiceRequest pendiente() {
            ServiceRequest s = aceptada(7L, LUNES, "09:00");
            s.setStatus(RequestStatus.PENDING);
            return s;
        }

        @Test
        void aceptarSinCruces_bloqueaLaAgendaAntesDeVerificarYGuarda() {
            when(serviceRequestRepositoryPort.findById(7L)).thenReturn(Optional.of(pendiente()));
            when(profileRepositoryPort.findByEmail(PROVEEDOR)).thenReturn(Optional.of(proveedor));
            // La propia solicitud aparece en la agenda (p. ej. al reintentar) y no cuenta como cruce.
            when(serviceRequestRepositoryPort.findOccupyingProviderAgenda(2L, LUNES))
                    .thenReturn(List.of(aceptada(7L, LUNES, "09:00"), aceptada(8L, LUNES, "14:00")));
            when(serviceRequestRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

            ServiceRequest result = service.cambiarEstado(7L, PROVEEDOR, RequestStatus.ACCEPTED);

            assertThat(result.getStatus()).isEqualTo(RequestStatus.ACCEPTED);
            InOrder orden = inOrder(serviceRequestRepositoryPort);
            orden.verify(serviceRequestRepositoryPort).lockProviderAgenda(2L);
            orden.verify(serviceRequestRepositoryPort).findOccupyingProviderAgenda(2L, LUNES);
            orden.verify(serviceRequestRepositoryPort).save(any());
        }

        @Test
        void aceptarConCruce_lanzaScheduleConflictYNoGuarda() {
            when(serviceRequestRepositoryPort.findById(7L)).thenReturn(Optional.of(pendiente()));
            when(profileRepositoryPort.findByEmail(PROVEEDOR)).thenReturn(Optional.of(proveedor));
            when(serviceRequestRepositoryPort.findOccupyingProviderAgenda(2L, LUNES))
                    .thenReturn(List.of(aceptada(8L, LUNES, "10:00")));

            assertThatThrownBy(() -> service.cambiarEstado(7L, PROVEEDOR, RequestStatus.ACCEPTED))
                    .isInstanceOf(ScheduleConflictException.class);
            verify(serviceRequestRepositoryPort, never()).save(any());
        }

        @Test
        void rechazar_noBloqueaNiVerificaCruces() {
            when(serviceRequestRepositoryPort.findById(7L)).thenReturn(Optional.of(pendiente()));
            when(profileRepositoryPort.findByEmail(PROVEEDOR)).thenReturn(Optional.of(proveedor));
            when(serviceRequestRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

            assertThat(service.cambiarEstado(7L, PROVEEDOR, RequestStatus.REJECTED).getStatus())
                    .isEqualTo(RequestStatus.REJECTED);
            verify(serviceRequestRepositoryPort, never()).lockProviderAgenda(any());
        }

        @Test
        void completarUnaAceptada_guardaCompletedAtConLaHoraActual() {
            when(serviceRequestRepositoryPort.findById(7L)).thenReturn(Optional.of(aceptada(7L, LUNES, "09:00")));
            when(profileRepositoryPort.findByEmail(PROVEEDOR)).thenReturn(Optional.of(proveedor));
            when(serviceRequestRepositoryPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

            ServiceRequest result = service.cambiarEstado(7L, PROVEEDOR, RequestStatus.COMPLETED);

            assertThat(result.getStatus()).isEqualTo(RequestStatus.COMPLETED);
            assertThat(result.getCompletedAt()).isEqualTo(LocalDateTime.of(2026, 12, 2, 10, 0));
        }

        @Test
        void transicionInvalida_lanzaInvalidRequestState() {
            when(serviceRequestRepositoryPort.findById(7L)).thenReturn(Optional.of(pendiente()));
            when(profileRepositoryPort.findByEmail(PROVEEDOR)).thenReturn(Optional.of(proveedor));

            assertThatThrownBy(() -> service.cambiarEstado(7L, PROVEEDOR, RequestStatus.COMPLETED))
                    .isInstanceOf(InvalidRequestStateException.class)
                    .hasMessageContaining("PENDING a COMPLETED");
        }

        @Test
        void otroProveedor_lanzaForbidden() {
            when(serviceRequestRepositoryPort.findById(7L)).thenReturn(Optional.of(pendiente()));
            Profile otro = Profile.builder().id(99L).email("otro@servigo.co").userType(UserType.PROVIDER).build();
            when(profileRepositoryPort.findByEmail("otro@servigo.co")).thenReturn(Optional.of(otro));

            assertThatThrownBy(() -> service.cambiarEstado(7L, "otro@servigo.co", RequestStatus.ACCEPTED))
                    .isInstanceOf(ForbiddenOperationException.class);
            verify(serviceRequestRepositoryPort, never()).save(any());
        }

        @Test
        void solicitudInexistente_lanzaResourceNotFound() {
            when(serviceRequestRepositoryPort.findById(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.cambiarEstado(404L, PROVEEDOR, RequestStatus.ACCEPTED))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }
}

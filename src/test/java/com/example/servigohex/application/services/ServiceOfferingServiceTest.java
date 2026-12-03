package com.example.servigohex.application.services;

import com.example.servigohex.application.ports.out.ProfileRepositoryPort;
import com.example.servigohex.application.ports.out.ServiceCategoryRepositoryPort;
import com.example.servigohex.application.ports.out.ServiceOfferingRepositoryPort;
import com.example.servigohex.domain.enums.ServiceMode;
import com.example.servigohex.domain.enums.UserType;
import com.example.servigohex.domain.exceptions.BusinessValidationException;
import com.example.servigohex.domain.exceptions.ForbiddenOperationException;
import com.example.servigohex.domain.exceptions.ResourceNotFoundException;
import com.example.servigohex.domain.models.NearbyServiceOffering;
import com.example.servigohex.domain.models.PageResult;
import com.example.servigohex.domain.models.Profile;
import com.example.servigohex.domain.models.ServiceCategory;
import com.example.servigohex.domain.models.ServiceOffering;
import com.example.servigohex.domain.models.ServicePlan;
import com.example.servigohex.domain.models.ServiceSchedule;
import com.example.servigohex.domain.models.ServiceSearchCriteria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServiceOfferingServiceTest {

    private static final String PROVEEDOR_EMAIL = "luis@servigo.co";
    private static final double CALI_LAT = 3.451647;
    private static final double CALI_LNG = -76.531985;

    @Mock
    private ServiceOfferingRepositoryPort serviceOfferingRepositoryPort;

    @Mock
    private ServiceCategoryRepositoryPort serviceCategoryRepositoryPort;

    @Mock
    private ProfileRepositoryPort profileRepositoryPort;

    @InjectMocks
    private ServiceOfferingService service;

    private Profile proveedor;
    private Profile otroProveedor;

    @BeforeEach
    void setUp() {
        proveedor = Profile.builder().id(2L).email(PROVEEDOR_EMAIL).fullName("Luis Pérez").userType(UserType.PROVIDER).build();
        otroProveedor = Profile.builder().id(9L).email("otro@servigo.co").userType(UserType.PROVIDER).build();
    }

    private ServiceOffering nuevoServicio() {
        return ServiceOffering.builder()
                .title("Plomería residencial")
                .description("Reparación de fugas")
                .price(new BigDecimal("80000"))
                .categoryId(1L)
                .serviceMode(ServiceMode.AT_HOME)
                .location("Cali, Valle del Cauca")
                .latitude(BigDecimal.valueOf(CALI_LAT))
                .longitude(BigDecimal.valueOf(CALI_LNG))
                .plans(new ArrayList<>(List.of(plan("Básico", "80000"), plan("Premium", "150000"))))
                .schedules(new ArrayList<>(List.of(horario(1, "08:00", "12:00"), horario(1, "14:00", "17:00"))))
                .build();
    }

    private ServiceOffering existente(boolean activo) {
        ServiceOffering s = nuevoServicio();
        s.setId(10L);
        s.setProviderId(proveedor.getId());
        s.setActive(activo);
        s.setDurationMinutes(90);
        return s;
    }

    private static ServicePlan plan(String nombre, String precio) {
        return ServicePlan.builder().name(nombre).price(new BigDecimal(precio)).build();
    }

    private static ServiceSchedule horario(int dia, String inicio, String fin) {
        return ServiceSchedule.builder().dayOfWeek(dia).startTime(LocalTime.parse(inicio)).endTime(LocalTime.parse(fin)).build();
    }

    private void categoriaActiva() {
        when(serviceCategoryRepositoryPort.findById(1L))
                .thenReturn(Optional.of(ServiceCategory.builder().id(1L).name("Plomería").active(true).build()));
    }

    @Nested
    class Publicar {

        @Test
        void proveedorConDatosValidos_guardaActivoConDuracionPorDefectoYSinIds() {
            when(profileRepositoryPort.findByEmail(PROVEEDOR_EMAIL)).thenReturn(Optional.of(proveedor));
            categoriaActiva();
            when(serviceOfferingRepositoryPort.save(any(ServiceOffering.class))).thenAnswer(inv -> inv.getArgument(0));
            ServiceOffering servicio = nuevoServicio();
            servicio.setId(99L);
            servicio.getPlans().get(0).setId(5L);

            ServiceOffering result = service.publicar(PROVEEDOR_EMAIL, servicio);

            assertThat(result.getId()).isNull();
            assertThat(result.getProviderId()).isEqualTo(2L);
            assertThat(result.getActive()).isTrue();
            assertThat(result.getDurationMinutes()).isEqualTo(60);
            assertThat(result.getPlans()).extracting(ServicePlan::getId).containsOnlyNulls();
            assertThat(result.getSchedules()).hasSize(2);
        }

        @Test
        void sinPlanesNiHorarios_guardaListasVacias() {
            when(profileRepositoryPort.findByEmail(PROVEEDOR_EMAIL)).thenReturn(Optional.of(proveedor));
            categoriaActiva();
            when(serviceOfferingRepositoryPort.save(any(ServiceOffering.class))).thenAnswer(inv -> inv.getArgument(0));
            ServiceOffering servicio = nuevoServicio();
            servicio.setPlans(null);
            servicio.setSchedules(null);
            servicio.setDurationMinutes(45);

            ServiceOffering result = service.publicar(PROVEEDOR_EMAIL, servicio);

            assertThat(result.getPlans()).isEmpty();
            assertThat(result.getSchedules()).isEmpty();
            assertThat(result.getDurationMinutes()).isEqualTo(45);
        }

        @Test
        void usuarioCliente_lanzaForbidden() {
            Profile cliente = Profile.builder().id(1L).email("ana@servigo.co").userType(UserType.CLIENT).build();
            when(profileRepositoryPort.findByEmail("ana@servigo.co")).thenReturn(Optional.of(cliente));

            assertThatThrownBy(() -> service.publicar("ana@servigo.co", nuevoServicio()))
                    .isInstanceOf(ForbiddenOperationException.class);
            verifyNoInteractions(serviceOfferingRepositoryPort);
        }

        @Test
        void perfilInexistente_lanzaForbidden() {
            when(profileRepositoryPort.findByEmail("fantasma@servigo.co")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.publicar("fantasma@servigo.co", nuevoServicio()))
                    .isInstanceOf(ForbiddenOperationException.class);
        }

        @Test
        void categoriaInexistente_lanzaResourceNotFound() {
            when(profileRepositoryPort.findByEmail(PROVEEDOR_EMAIL)).thenReturn(Optional.of(proveedor));
            when(serviceCategoryRepositoryPort.findById(1L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.publicar(PROVEEDOR_EMAIL, nuevoServicio()))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("categoría");
        }

        @Test
        void categoriaInactiva_lanzaResourceNotFound() {
            when(profileRepositoryPort.findByEmail(PROVEEDOR_EMAIL)).thenReturn(Optional.of(proveedor));
            when(serviceCategoryRepositoryPort.findById(1L))
                    .thenReturn(Optional.of(ServiceCategory.builder().id(1L).name("Vieja").active(false).build()));

            assertThatThrownBy(() -> service.publicar(PROVEEDOR_EMAIL, nuevoServicio()))
                    .isInstanceOf(ResourceNotFoundException.class);
            verify(serviceOfferingRepositoryPort, never()).save(any());
        }

        @Test
        void horarioConInicioIgualOPosteriorAlFin_lanzaBusinessValidation() {
            when(profileRepositoryPort.findByEmail(PROVEEDOR_EMAIL)).thenReturn(Optional.of(proveedor));
            categoriaActiva();
            ServiceOffering servicio = nuevoServicio();
            servicio.setSchedules(new ArrayList<>(List.of(horario(2, "17:00", "08:00"))));

            assertThatThrownBy(() -> service.publicar(PROVEEDOR_EMAIL, servicio))
                    .isInstanceOf(BusinessValidationException.class)
                    .hasMessageContaining("inicio");
        }

        @Test
        void horariosTraslapadosElMismoDia_lanzaBusinessValidation() {
            when(profileRepositoryPort.findByEmail(PROVEEDOR_EMAIL)).thenReturn(Optional.of(proveedor));
            categoriaActiva();
            ServiceOffering servicio = nuevoServicio();
            servicio.setSchedules(new ArrayList<>(List.of(horario(3, "08:00", "12:00"), horario(3, "11:00", "15:00"))));

            assertThatThrownBy(() -> service.publicar(PROVEEDOR_EMAIL, servicio))
                    .isInstanceOf(BusinessValidationException.class)
                    .hasMessageContaining("traslapados");
        }

        @Test
        void mismosHorariosEnDiasDistintos_esValido() {
            when(profileRepositoryPort.findByEmail(PROVEEDOR_EMAIL)).thenReturn(Optional.of(proveedor));
            categoriaActiva();
            when(serviceOfferingRepositoryPort.save(any(ServiceOffering.class))).thenAnswer(inv -> inv.getArgument(0));
            ServiceOffering servicio = nuevoServicio();
            servicio.setSchedules(new ArrayList<>(List.of(horario(1, "08:00", "12:00"), horario(2, "08:00", "12:00"))));

            assertThat(service.publicar(PROVEEDOR_EMAIL, servicio).getSchedules()).hasSize(2);
        }

        @Test
        void planesConNombreRepetidoSinImportarMayusculas_lanzaBusinessValidation() {
            when(profileRepositoryPort.findByEmail(PROVEEDOR_EMAIL)).thenReturn(Optional.of(proveedor));
            categoriaActiva();
            ServiceOffering servicio = nuevoServicio();
            servicio.setPlans(new ArrayList<>(List.of(plan("Básico", "1000"), plan(" básico ", "2000"))));

            assertThatThrownBy(() -> service.publicar(PROVEEDOR_EMAIL, servicio))
                    .isInstanceOf(BusinessValidationException.class)
                    .hasMessageContaining("repetido");
        }
    }

    @Nested
    class Buscar {

        @Test
        void precioMinimoMayorQueMaximo_lanzaBusinessValidation() {
            ServiceSearchCriteria criterios = ServiceSearchCriteria.builder()
                    .minPrice(new BigDecimal("100")).maxPrice(new BigDecimal("50")).build();

            assertThatThrownBy(() -> service.buscar(criterios)).isInstanceOf(BusinessValidationException.class);
            verifyNoInteractions(serviceOfferingRepositoryPort);
        }

        @Test
        void normalizaTextosVaciosYPaginacionFueraDeRango() {
            PageResult<ServiceOffering> vacia = new PageResult<>(List.of(), 0, 10, 0, 0);
            when(serviceOfferingRepositoryPort.searchActive(any())).thenReturn(vacia);
            ServiceSearchCriteria criterios = ServiceSearchCriteria.builder()
                    .text("   ").city("  Cali ").page(-3).size(0).build();

            PageResult<ServiceOffering> result = service.buscar(criterios);

            ArgumentCaptor<ServiceSearchCriteria> captor = ArgumentCaptor.forClass(ServiceSearchCriteria.class);
            verify(serviceOfferingRepositoryPort).searchActive(captor.capture());
            assertThat(captor.getValue().getText()).isNull();
            assertThat(captor.getValue().getCity()).isEqualTo("Cali");
            assertThat(captor.getValue().getPage()).isZero();
            assertThat(captor.getValue().getSize()).isEqualTo(10);
            assertThat(result).isSameAs(vacia);
        }

        @Test
        void tamanoDePaginaMayorAlMaximo_seLimitaA50() {
            when(serviceOfferingRepositoryPort.searchActive(any())).thenReturn(new PageResult<>(List.of(), 0, 50, 0, 0));

            service.buscar(ServiceSearchCriteria.builder().page(2).size(500).build());

            ArgumentCaptor<ServiceSearchCriteria> captor = ArgumentCaptor.forClass(ServiceSearchCriteria.class);
            verify(serviceOfferingRepositoryPort).searchActive(captor.capture());
            assertThat(captor.getValue().getSize()).isEqualTo(50);
            assertThat(captor.getValue().getPage()).isEqualTo(2);
        }
    }

    @Nested
    class BuscarCercanos {

        private ServiceOffering en(double lat, double lng, String titulo) {
            return ServiceOffering.builder().title(titulo)
                    .latitude(BigDecimal.valueOf(lat)).longitude(BigDecimal.valueOf(lng)).build();
        }

        @Test
        void filtraPorRadioRealYOrdenaPorDistancia() {
            ServiceOffering lejos = en(CALI_LAT + 0.027, CALI_LNG, "a 3 km");
            ServiceOffering cerca = en(CALI_LAT + 0.009, CALI_LNG, "a 1 km");
            ServiceOffering esquina = en(CALI_LAT + 0.044, CALI_LNG + 0.044, "esquina de la caja, ~6.9 km");
            when(serviceOfferingRepositoryPort.findActiveWithin(any(), any(), any(), any()))
                    .thenReturn(List.of(lejos, esquina, cerca));

            List<NearbyServiceOffering> result = service.buscarCercanos(CALI_LAT, CALI_LNG, 5);

            assertThat(result).extracting(n -> n.service().getTitle()).containsExactly("a 1 km", "a 3 km");
            assertThat(result.get(0).distanceKm()).isBetween(0.9, 1.1);
            assertThat(result.get(1).distanceKm()).isBetween(2.9, 3.1);
        }

        @Test
        void consultaUnaCajaQueCubreElRadio() {
            when(serviceOfferingRepositoryPort.findActiveWithin(any(), any(), any(), any())).thenReturn(List.of());

            service.buscarCercanos(CALI_LAT, CALI_LNG, 10);

            ArgumentCaptor<BigDecimal> minLat = ArgumentCaptor.forClass(BigDecimal.class);
            ArgumentCaptor<BigDecimal> maxLat = ArgumentCaptor.forClass(BigDecimal.class);
            ArgumentCaptor<BigDecimal> minLng = ArgumentCaptor.forClass(BigDecimal.class);
            ArgumentCaptor<BigDecimal> maxLng = ArgumentCaptor.forClass(BigDecimal.class);
            verify(serviceOfferingRepositoryPort).findActiveWithin(minLat.capture(), maxLat.capture(), minLng.capture(), maxLng.capture());
            // 10 km ~ 0.0898 grados de latitud
            assertThat(maxLat.getValue().doubleValue() - minLat.getValue().doubleValue()).isBetween(0.17, 0.19);
            assertThat(maxLng.getValue().doubleValue()).isGreaterThan(CALI_LNG);
            assertThat(minLng.getValue().doubleValue()).isLessThan(CALI_LNG);
        }

        @Test
        void coordenadasFueraDeRango_lanzaBusinessValidation() {
            assertThatThrownBy(() -> service.buscarCercanos(91, 0, 5)).isInstanceOf(BusinessValidationException.class);
            assertThatThrownBy(() -> service.buscarCercanos(0, -181, 5)).isInstanceOf(BusinessValidationException.class);
            verifyNoInteractions(serviceOfferingRepositoryPort);
        }

        @Test
        void radioCeroOMayorAlMaximo_lanzaBusinessValidation() {
            assertThatThrownBy(() -> service.buscarCercanos(CALI_LAT, CALI_LNG, 0)).isInstanceOf(BusinessValidationException.class);
            assertThatThrownBy(() -> service.buscarCercanos(CALI_LAT, CALI_LNG, 51)).isInstanceOf(BusinessValidationException.class);
        }
    }

    @Nested
    class Detalle {

        @Test
        void servicioActivo_esVisibleSinToken() {
            when(serviceOfferingRepositoryPort.findById(10L)).thenReturn(Optional.of(existente(true)));

            assertThat(service.detalle(10L, null).getId()).isEqualTo(10L);
            verifyNoInteractions(profileRepositoryPort);
        }

        @Test
        void servicioInactivo_loVeSuDueno() {
            when(serviceOfferingRepositoryPort.findById(10L)).thenReturn(Optional.of(existente(false)));
            when(profileRepositoryPort.findByEmail(PROVEEDOR_EMAIL)).thenReturn(Optional.of(proveedor));

            assertThat(service.detalle(10L, PROVEEDOR_EMAIL).getActive()).isFalse();
        }

        @Test
        void servicioInactivo_otroUsuarioRecibe404() {
            when(serviceOfferingRepositoryPort.findById(10L)).thenReturn(Optional.of(existente(false)));
            when(profileRepositoryPort.findByEmail("otro@servigo.co")).thenReturn(Optional.of(otroProveedor));

            assertThatThrownBy(() -> service.detalle(10L, "otro@servigo.co")).isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        void servicioInactivo_sinToken_recibe404() {
            when(serviceOfferingRepositoryPort.findById(10L)).thenReturn(Optional.of(existente(false)));

            assertThatThrownBy(() -> service.detalle(10L, null)).isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        void servicioInexistente_lanzaResourceNotFound() {
            when(serviceOfferingRepositoryPort.findById(77L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.detalle(77L, null))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("77");
        }
    }

    @Nested
    class Actualizar {

        @Test
        void dueno_actualizaCamposConservaPlanesOmitidosYReemplazaHorarios() {
            ServiceOffering actual = existente(true);
            when(serviceOfferingRepositoryPort.findById(10L)).thenReturn(Optional.of(actual));
            when(profileRepositoryPort.findByEmail(PROVEEDOR_EMAIL)).thenReturn(Optional.of(proveedor));
            categoriaActiva();
            when(serviceOfferingRepositoryPort.save(any(ServiceOffering.class))).thenAnswer(inv -> inv.getArgument(0));

            ServiceOffering cambios = nuevoServicio();
            cambios.setTitle("Plomería y gas");
            cambios.setPrice(new BigDecimal("95000"));
            cambios.setServiceMode(ServiceMode.BOTH);
            cambios.setActive(false);
            cambios.setDurationMinutes(null);
            cambios.setPlans(null);
            cambios.setSchedules(new ArrayList<>());

            ServiceOffering result = service.actualizar(10L, PROVEEDOR_EMAIL, cambios);

            assertThat(result.getTitle()).isEqualTo("Plomería y gas");
            assertThat(result.getPrice()).isEqualByComparingTo("95000");
            assertThat(result.getServiceMode()).isEqualTo(ServiceMode.BOTH);
            assertThat(result.getActive()).isFalse();
            assertThat(result.getDurationMinutes()).isEqualTo(90);
            assertThat(result.getPlans()).extracting(ServicePlan::getName).containsExactly("Básico", "Premium");
            assertThat(result.getSchedules()).isEmpty();
        }

        @Test
        void activeOmitido_conservaElEstadoYAplicaNuevaDuracionYPlanes() {
            when(serviceOfferingRepositoryPort.findById(10L)).thenReturn(Optional.of(existente(false)));
            when(profileRepositoryPort.findByEmail(PROVEEDOR_EMAIL)).thenReturn(Optional.of(proveedor));
            categoriaActiva();
            when(serviceOfferingRepositoryPort.save(any(ServiceOffering.class))).thenAnswer(inv -> inv.getArgument(0));
            ServiceOffering cambios = nuevoServicio();
            cambios.setDurationMinutes(30);
            cambios.setPlans(new ArrayList<>(List.of(plan("Express", "50000"))));

            ServiceOffering result = service.actualizar(10L, PROVEEDOR_EMAIL, cambios);

            assertThat(result.getActive()).isFalse();
            assertThat(result.getDurationMinutes()).isEqualTo(30);
            assertThat(result.getPlans()).extracting(ServicePlan::getName).containsExactly("Express");
        }

        @Test
        void noDueno_lanzaForbiddenYNoGuarda() {
            when(serviceOfferingRepositoryPort.findById(10L)).thenReturn(Optional.of(existente(true)));
            when(profileRepositoryPort.findByEmail("otro@servigo.co")).thenReturn(Optional.of(otroProveedor));

            assertThatThrownBy(() -> service.actualizar(10L, "otro@servigo.co", nuevoServicio()))
                    .isInstanceOf(ForbiddenOperationException.class);
            verify(serviceOfferingRepositoryPort, never()).save(any());
        }

        @Test
        void servicioInexistente_lanzaResourceNotFound() {
            when(serviceOfferingRepositoryPort.findById(77L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.actualizar(77L, PROVEEDOR_EMAIL, nuevoServicio()))
                    .isInstanceOf(ResourceNotFoundException.class);
        }

        @Test
        void horariosInvalidos_lanzaBusinessValidationYNoGuarda() {
            when(serviceOfferingRepositoryPort.findById(10L)).thenReturn(Optional.of(existente(true)));
            when(profileRepositoryPort.findByEmail(PROVEEDOR_EMAIL)).thenReturn(Optional.of(proveedor));
            categoriaActiva();
            ServiceOffering cambios = nuevoServicio();
            cambios.setSchedules(new ArrayList<>(List.of(horario(5, "10:00", "10:00"))));

            assertThatThrownBy(() -> service.actualizar(10L, PROVEEDOR_EMAIL, cambios))
                    .isInstanceOf(BusinessValidationException.class);
            verify(serviceOfferingRepositoryPort, never()).save(any());
        }
    }
}

package com.example.servigohex.infrastructure.adapters.in.rest.controllers;

import com.example.servigohex.TestWebMvcConfiguration;
import com.example.servigohex.application.ports.in.ServiceOfferingUseCase;
import com.example.servigohex.application.ports.out.TokenProviderPort;
import com.example.servigohex.domain.enums.ServiceMode;
import com.example.servigohex.domain.exceptions.BusinessValidationException;
import com.example.servigohex.domain.exceptions.ForbiddenOperationException;
import com.example.servigohex.domain.exceptions.ResourceNotFoundException;
import com.example.servigohex.domain.models.NearbyServiceOffering;
import com.example.servigohex.domain.models.PageResult;
import com.example.servigohex.domain.models.ServiceOffering;
import com.example.servigohex.domain.models.ServicePlan;
import com.example.servigohex.domain.models.ServiceSchedule;
import com.example.servigohex.domain.models.ServiceSearchCriteria;
import com.example.servigohex.infrastructure.adapters.in.rest.exceptions.GlobalExceptionHandler;
import com.example.servigohex.infrastructure.adapters.in.rest.security.JwtAuthenticationFilter;
import com.example.servigohex.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ServiceOfferingController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, GlobalExceptionHandler.class,
        ServiceOfferingController.class, TestWebMvcConfiguration.class})
class ServiceOfferingControllerTest {

    private static final String PROVEEDOR = "luis@servigo.co";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ServiceOfferingUseCase serviceOfferingUseCase;

    @MockBean
    private TokenProviderPort tokenProviderPort;

    private static final String BODY = """
            {
              "title": "Plomería residencial",
              "description": "Reparación de fugas e instalación de grifería",
              "price": 80000,
              "categoryId": 1,
              "serviceMode": "AT_HOME",
              "location": "Cali, Valle del Cauca",
              "latitude": 3.451647,
              "longitude": -76.531985,
              "durationMinutes": 90,
              "plans": [
                { "name": "Básico", "description": "Diagnóstico", "price": 80000 },
                { "name": "Premium", "price": 150000 }
              ],
              "schedules": [
                { "dayOfWeek": 1, "startTime": "08:00", "endTime": "17:00" }
              ]
            }
            """;

    private ServiceOffering servicio() {
        return ServiceOffering.builder()
                .id(10L).providerId(2L).providerName("Luis Pérez")
                .categoryId(1L).categoryName("Plomería")
                .title("Plomería residencial").description("Reparación de fugas")
                .price(new BigDecimal("80000.00")).serviceMode(ServiceMode.AT_HOME)
                .location("Cali, Valle del Cauca")
                .latitude(new BigDecimal("3.451647")).longitude(new BigDecimal("-76.531985"))
                .durationMinutes(90).active(true)
                .plans(new ArrayList<>(List.of(ServicePlan.builder().id(1L).name("Básico").price(new BigDecimal("80000")).build())))
                .schedules(new ArrayList<>(List.of(ServiceSchedule.builder().id(1L).dayOfWeek(1)
                        .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(17, 0)).build())))
                .build();
    }

    // ---------- RF03 publicar ----------

    @Test
    void publicar_proveedor_devuelve201ConPlanesHorariosYProveedorSinDatosDeContacto() throws Exception {
        when(serviceOfferingUseCase.publicar(eq(PROVEEDOR), any(ServiceOffering.class))).thenReturn(servicio());

        mockMvc.perform(post("/api/v1/servicios")
                        .with(user(PROVEEDOR).roles("PROVIDER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.categoryName").value("Plomería"))
                .andExpect(jsonPath("$.providerName").value("Luis Pérez"))
                .andExpect(jsonPath("$.providerEmail").doesNotExist())
                .andExpect(jsonPath("$.plans[0].name").value("Básico"))
                .andExpect(jsonPath("$.schedules[0].startTime").value("08:00:00"))
                .andExpect(jsonPath("$.distanceKm").doesNotExist());

        ArgumentCaptor<ServiceOffering> captor = ArgumentCaptor.forClass(ServiceOffering.class);
        verify(serviceOfferingUseCase).publicar(eq(PROVEEDOR), captor.capture());
        assertThat(captor.getValue().getPlans()).hasSize(2);
        assertThat(captor.getValue().getSchedules().get(0).getEndTime()).isEqualTo(LocalTime.of(17, 0));
        assertThat(captor.getValue().getActive()).isNull();
    }

    @Test
    void publicar_cliente_devuelve403() throws Exception {
        mockMvc.perform(post("/api/v1/servicios")
                        .with(user("ana@servigo.co").roles("CLIENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isForbidden());

        verify(serviceOfferingUseCase, never()).publicar(any(), any());
    }

    @Test
    void publicar_sinToken_devuelve403() throws Exception {
        mockMvc.perform(post("/api/v1/servicios").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    void publicar_camposObligatoriosFaltantesOFueraDeRango_devuelve400ConDetalle() throws Exception {
        String invalido = """
                {
                  "description": "sin título",
                  "price": 0,
                  "categoryId": 1,
                  "serviceMode": "AT_HOME",
                  "location": "Cali",
                  "latitude": 95,
                  "longitude": -76.5,
                  "schedules": [ { "dayOfWeek": 7, "startTime": "08:00", "endTime": "09:00" } ]
                }
                """;

        mockMvc.perform(post("/api/v1/servicios")
                        .with(user(PROVEEDOR).roles("PROVIDER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details.length()").value(4));
    }

    @Test
    void publicar_horaConFormatoInvalido_devuelve400() throws Exception {
        String horaMala = BODY.replace("\"08:00\"", "\"25:99\"");

        mockMvc.perform(post("/api/v1/servicios")
                        .with(user(PROVEEDOR).roles("PROVIDER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(horaMala))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
    }

    @Test
    void publicar_reglaDeNegocioInvalida_devuelve400() throws Exception {
        when(serviceOfferingUseCase.publicar(eq(PROVEEDOR), any()))
                .thenThrow(new BusinessValidationException("Hay horarios traslapados el mismo día (1)"));

        mockMvc.perform(post("/api/v1/servicios")
                        .with(user(PROVEEDOR).roles("PROVIDER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Hay horarios traslapados el mismo día (1)"));
    }

    // ---------- RF04 catálogo ----------

    @Test
    void buscar_esPublicoYTraduceLosFiltros() throws Exception {
        when(serviceOfferingUseCase.buscar(any())).thenReturn(new PageResult<>(List.of(servicio()), 1, 5, 6, 2));

        mockMvc.perform(get("/api/v1/servicios")
                        .param("q", "fuga").param("categoryId", "1").param("mode", "IN_PERSON")
                        .param("minPrice", "10000").param("maxPrice", "90000").param("city", "Cali")
                        .param("page", "1").param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Plomería residencial"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.totalPages").value(2));

        ArgumentCaptor<ServiceSearchCriteria> captor = ArgumentCaptor.forClass(ServiceSearchCriteria.class);
        verify(serviceOfferingUseCase).buscar(captor.capture());
        ServiceSearchCriteria c = captor.getValue();
        assertThat(c.getText()).isEqualTo("fuga");
        assertThat(c.getMode()).isEqualTo(ServiceMode.IN_PERSON);
        assertThat(c.getMinPrice()).isEqualByComparingTo("10000");
        assertThat(c.getSize()).isEqualTo(5);
    }

    @Test
    void buscar_modalidadInexistente_devuelve400() throws Exception {
        mockMvc.perform(get("/api/v1/servicios").param("mode", "TELEPORT"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parámetro inválido o faltante: mode"));
    }

    // ---------- RF05 mapa ----------

    @Test
    void buscarCercanos_devuelveDistanciaRedondeada() throws Exception {
        when(serviceOfferingUseCase.buscarCercanos(3.45, -76.53, 5.0))
                .thenReturn(List.of(new NearbyServiceOffering(servicio(), 1.23456)));

        mockMvc.perform(get("/api/v1/servicios/cercanos")
                        .param("lat", "3.45").param("lng", "-76.53").param("radiusKm", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].distanceKm").value(1.23));
    }

    @Test
    void buscarCercanos_sinLatitud_devuelve400() throws Exception {
        mockMvc.perform(get("/api/v1/servicios/cercanos").param("lng", "-76.53"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parámetro inválido o faltante: lat"));

        verify(serviceOfferingUseCase, never()).buscarCercanos(anyDouble(), anyDouble(), anyDouble());
    }

    @Test
    void buscarCercanos_radioInvalido_devuelve400() throws Exception {
        when(serviceOfferingUseCase.buscarCercanos(anyDouble(), anyDouble(), anyDouble()))
                .thenThrow(new BusinessValidationException("El radio debe ser mayor que 0 y máximo 50 km"));

        mockMvc.perform(get("/api/v1/servicios/cercanos")
                        .param("lat", "3.45").param("lng", "-76.53").param("radiusKm", "500"))
                .andExpect(status().isBadRequest());
    }

    // ---------- RF06 detalle ----------

    @Test
    void detalle_sinToken_consultaComoAnonimo() throws Exception {
        when(serviceOfferingUseCase.detalle(eq(10L), isNull())).thenReturn(servicio());

        mockMvc.perform(get("/api/v1/servicios/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plans[0].name").value("Básico"))
                .andExpect(jsonPath("$.providerId").value(2));
    }

    @Test
    void detalle_conToken_pasaElCorreoParaVerServiciosInactivosPropios() throws Exception {
        ServiceOffering inactivo = servicio();
        inactivo.setActive(false);
        when(serviceOfferingUseCase.detalle(10L, PROVEEDOR)).thenReturn(inactivo);

        mockMvc.perform(get("/api/v1/servicios/10").with(user(PROVEEDOR).roles("PROVIDER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void detalle_noVisible_devuelve404() throws Exception {
        when(serviceOfferingUseCase.detalle(eq(99L), isNull()))
                .thenThrow(new ResourceNotFoundException("No se encontró el servicio con id 99"));

        mockMvc.perform(get("/api/v1/servicios/99"))
                .andExpect(status().isNotFound());
    }

    // ---------- RF07 editar ----------

    @Test
    void actualizar_dueno_devuelve200() throws Exception {
        ServiceOffering actualizado = servicio();
        actualizado.setActive(false);
        when(serviceOfferingUseCase.actualizar(eq(10L), eq(PROVEEDOR), any())).thenReturn(actualizado);

        mockMvc.perform(put("/api/v1/servicios/10")
                        .with(user(PROVEEDOR).roles("PROVIDER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.replace("\"durationMinutes\": 90,", "\"durationMinutes\": 90, \"active\": false,")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        ArgumentCaptor<ServiceOffering> captor = ArgumentCaptor.forClass(ServiceOffering.class);
        verify(serviceOfferingUseCase).actualizar(eq(10L), eq(PROVEEDOR), captor.capture());
        assertThat(captor.getValue().getActive()).isFalse();
    }

    @Test
    void actualizar_sinPlanesNiHorarios_losEnviaComoNullParaConservarlos() throws Exception {
        when(serviceOfferingUseCase.actualizar(eq(10L), eq(PROVEEDOR), any())).thenReturn(servicio());
        String sinListas = BODY.substring(0, BODY.indexOf(",\n  \"plans\"")) + "\n}";

        mockMvc.perform(put("/api/v1/servicios/10")
                        .with(user(PROVEEDOR).roles("PROVIDER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sinListas))
                .andExpect(status().isOk());

        ArgumentCaptor<ServiceOffering> captor = ArgumentCaptor.forClass(ServiceOffering.class);
        verify(serviceOfferingUseCase).actualizar(eq(10L), eq(PROVEEDOR), captor.capture());
        assertThat(captor.getValue().getPlans()).isNull();
        assertThat(captor.getValue().getSchedules()).isNull();
    }

    @Test
    void actualizar_noDueno_devuelve403ConMensaje() throws Exception {
        when(serviceOfferingUseCase.actualizar(eq(10L), eq("otro@servigo.co"), any()))
                .thenThrow(new ForbiddenOperationException("Solo el dueño del servicio puede editarlo"));

        mockMvc.perform(put("/api/v1/servicios/10")
                        .with(user("otro@servigo.co").roles("PROVIDER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN_OPERATION"));
    }
}

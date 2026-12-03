package com.example.servigohex.infrastructure.adapters.in.rest.controllers;

import com.example.servigohex.TestWebMvcConfiguration;
import com.example.servigohex.application.ports.in.ServiceRequestUseCase;
import com.example.servigohex.application.ports.out.TokenProviderPort;
import com.example.servigohex.domain.enums.RequestStatus;
import com.example.servigohex.domain.exceptions.InvalidRequestStateException;
import com.example.servigohex.domain.exceptions.ScheduleConflictException;
import com.example.servigohex.domain.models.ServiceRequest;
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

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ServiceRequestController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, GlobalExceptionHandler.class,
        ServiceRequestController.class, TestWebMvcConfiguration.class})
class ServiceRequestControllerTest {

    private static final String CLIENTE = "ana@servigo.co";
    private static final String PROVEEDOR = "luis@servigo.co";
    private static final String BODY = """
            { "serviceId": 10, "requestedDate": "2026-12-07", "requestedTime": "09:00", "message": "Fuga en el baño" }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ServiceRequestUseCase serviceRequestUseCase;

    @MockBean
    private TokenProviderPort tokenProviderPort;

    private ServiceRequest solicitud(RequestStatus status) {
        return ServiceRequest.builder()
                .id(7L).serviceId(10L).serviceTitle("Plomería residencial")
                .clientId(1L).clientName("Ana Gómez").providerId(2L).providerName("Luis Pérez")
                .requestedDate(LocalDate.of(2026, 12, 7)).requestedTime(LocalTime.of(9, 0))
                .durationMinutes(90).message("Fuga en el baño").status(status)
                .build();
    }

    @Test
    void agendar_cliente_devuelve201ConHoraDeFinCalculada() throws Exception {
        when(serviceRequestUseCase.agendar(eq(CLIENTE), any())).thenReturn(solicitud(RequestStatus.PENDING));

        mockMvc.perform(post("/api/v1/solicitudes")
                        .with(user(CLIENTE).roles("CLIENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.endTime").value("10:30:00"))
                .andExpect(jsonPath("$.providerName").value("Luis Pérez"));

        ArgumentCaptor<ServiceRequest> captor = ArgumentCaptor.forClass(ServiceRequest.class);
        verify(serviceRequestUseCase).agendar(eq(CLIENTE), captor.capture());
        assertThat(captor.getValue().getRequestedDate()).isEqualTo(LocalDate.of(2026, 12, 7));
        assertThat(captor.getValue().getRequestedTime()).isEqualTo(LocalTime.of(9, 0));
    }

    @Test
    void agendar_proveedor_devuelve403() throws Exception {
        mockMvc.perform(post("/api/v1/solicitudes")
                        .with(user(PROVEEDOR).roles("PROVIDER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isForbidden());

        verify(serviceRequestUseCase, never()).agendar(any(), any());
    }

    @Test
    void agendar_sinFecha_devuelve400() throws Exception {
        mockMvc.perform(post("/api/v1/solicitudes")
                        .with(user(CLIENTE).roles("CLIENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"serviceId\": 10, \"requestedTime\": \"09:00\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0]").value("requestedDate: La fecha es obligatoria (yyyy-MM-dd)"));
    }

    @Test
    void agendar_horarioOcupado_devuelve409() throws Exception {
        when(serviceRequestUseCase.agendar(eq(CLIENTE), any()))
                .thenThrow(new ScheduleConflictException("Ese horario ya está ocupado"));

        mockMvc.perform(post("/api/v1/solicitudes")
                        .with(user(CLIENTE).roles("CLIENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isConflict());
    }

    @Test
    void misSolicitudes_pasaElFiltroDeEstado() throws Exception {
        when(serviceRequestUseCase.misSolicitudes(PROVEEDOR, RequestStatus.PENDING))
                .thenReturn(List.of(solicitud(RequestStatus.PENDING)));

        mockMvc.perform(get("/api/v1/solicitudes/mias").param("status", "PENDING")
                        .with(user(PROVEEDOR).roles("PROVIDER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].clientName").value("Ana Gómez"));
    }

    @Test
    void misSolicitudes_sinToken_devuelve403() throws Exception {
        mockMvc.perform(get("/api/v1/solicitudes/mias"))
                .andExpect(status().isForbidden());
    }

    @Test
    void misSolicitudes_estadoInexistente_devuelve400() throws Exception {
        mockMvc.perform(get("/api/v1/solicitudes/mias").param("status", "CANCELADA")
                        .with(user(CLIENTE).roles("CLIENT")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cambiarEstado_proveedor_devuelve200() throws Exception {
        when(serviceRequestUseCase.cambiarEstado(7L, PROVEEDOR, RequestStatus.ACCEPTED))
                .thenReturn(solicitud(RequestStatus.ACCEPTED));

        mockMvc.perform(patch("/api/v1/solicitudes/7/estado")
                        .with(user(PROVEEDOR).roles("PROVIDER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"status\": \"ACCEPTED\" }"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    @Test
    void cambiarEstado_cliente_devuelve403() throws Exception {
        mockMvc.perform(patch("/api/v1/solicitudes/7/estado")
                        .with(user(CLIENTE).roles("CLIENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"status\": \"ACCEPTED\" }"))
                .andExpect(status().isForbidden());
    }

    @Test
    void cambiarEstado_transicionInvalida_devuelve409() throws Exception {
        when(serviceRequestUseCase.cambiarEstado(7L, PROVEEDOR, RequestStatus.COMPLETED))
                .thenThrow(new InvalidRequestStateException("No se puede pasar una solicitud de PENDING a COMPLETED"));

        mockMvc.perform(patch("/api/v1/solicitudes/7/estado")
                        .with(user(PROVEEDOR).roles("PROVIDER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"status\": \"COMPLETED\" }"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("No se puede pasar una solicitud de PENDING a COMPLETED"));
    }

    @Test
    void cambiarEstado_sinEstado_devuelve400() throws Exception {
        mockMvc.perform(patch("/api/v1/solicitudes/7/estado")
                        .with(user(PROVEEDOR).roles("PROVIDER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ }"))
                .andExpect(status().isBadRequest());
    }
}

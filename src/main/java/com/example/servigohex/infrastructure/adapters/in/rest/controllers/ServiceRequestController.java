package com.example.servigohex.infrastructure.adapters.in.rest.controllers;

import com.example.servigohex.application.ports.in.ServiceRequestUseCase;
import com.example.servigohex.domain.enums.RequestStatus;
import com.example.servigohex.domain.models.ServiceRequest;
import com.example.servigohex.infrastructure.adapters.in.rest.dto.ChangeRequestStatusRequest;
import com.example.servigohex.infrastructure.adapters.in.rest.dto.CreateServiceRequestRequest;
import com.example.servigohex.infrastructure.adapters.in.rest.dto.ServiceRequestResponse;
import com.example.servigohex.infrastructure.adapters.in.rest.mappers.ServiceRequestRestMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/solicitudes")
@Tag(name = "Solicitudes", description = "Agendar, listar y cambiar el estado de las citas (RF09-RF11)")
public class ServiceRequestController {

    private final ServiceRequestUseCase serviceRequestUseCase;

    public ServiceRequestController(ServiceRequestUseCase serviceRequestUseCase) {
        this.serviceRequestUseCase = serviceRequestUseCase;
    }

    @PostMapping
    @PreAuthorize("hasRole('CLIENT')")
    @Operation(summary = "RF09 - Agendar una solicitud",
            description = "Valida servicio activo, fecha futura, que la cita completa quepa en un horario del "
                    + "proveedor y que no se cruce con otra cita ya aceptada")
    @ApiResponse(responseCode = "201", description = "Solicitud creada en estado PENDING")
    @ApiResponse(responseCode = "400", description = "Fecha pasada o fuera del horario de atención")
    @ApiResponse(responseCode = "403", description = "El usuario no es cliente")
    @ApiResponse(responseCode = "404", description = "El servicio no existe o está inactivo")
    @ApiResponse(responseCode = "409", description = "El horario ya está ocupado por una cita aceptada")
    public ResponseEntity<ServiceRequestResponse> agendar(@Valid @RequestBody CreateServiceRequestRequest request,
                                                          Authentication authentication) {
        ServiceRequest creada = serviceRequestUseCase.agendar(
                authentication.getName(), ServiceRequestRestMapper.toDomain(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ServiceRequestRestMapper.toResponse(creada));
    }

    @GetMapping("/mias")
    @Operation(summary = "RF10 - Listar mis solicitudes",
            description = "El cliente ve las que hizo y el proveedor las que recibió; filtro opcional por status")
    @ApiResponse(responseCode = "200", description = "Solicitudes de la cita más reciente a la más antigua")
    public ResponseEntity<List<ServiceRequestResponse>> misSolicitudes(@RequestParam(required = false) RequestStatus status,
                                                                       Authentication authentication) {
        List<ServiceRequestResponse> response = serviceRequestUseCase.misSolicitudes(authentication.getName(), status)
                .stream()
                .map(ServiceRequestRestMapper::toResponse)
                .toList();
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{id}/estado")
    @PreAuthorize("hasRole('PROVIDER')")
    @Operation(summary = "RF11 - Aceptar, rechazar o completar una solicitud",
            description = "PENDING -> ACCEPTED | REJECTED y ACCEPTED -> COMPLETED. Al aceptar se valida que no se "
                    + "traslape con otra cita aceptada; al completar se guarda completedAt")
    @ApiResponse(responseCode = "200", description = "Estado actualizado")
    @ApiResponse(responseCode = "403", description = "El usuario no es el proveedor de la solicitud")
    @ApiResponse(responseCode = "404", description = "La solicitud no existe")
    @ApiResponse(responseCode = "409", description = "Transición inválida o cita traslapada")
    public ResponseEntity<ServiceRequestResponse> cambiarEstado(@PathVariable Long id,
                                                                @Valid @RequestBody ChangeRequestStatusRequest request,
                                                                Authentication authentication) {
        ServiceRequest actualizada = serviceRequestUseCase.cambiarEstado(id, authentication.getName(), request.getStatus());
        return ResponseEntity.ok(ServiceRequestRestMapper.toResponse(actualizada));
    }
}

package com.example.servigohex.infrastructure.adapters.in.rest.controllers;

import com.example.servigohex.application.ports.in.ServiceOfferingUseCase;
import com.example.servigohex.domain.enums.ServiceMode;
import com.example.servigohex.domain.models.ServiceOffering;
import com.example.servigohex.domain.models.ServiceSearchCriteria;
import com.example.servigohex.infrastructure.adapters.in.rest.dto.PageResponse;
import com.example.servigohex.infrastructure.adapters.in.rest.dto.ServiceOfferingRequest;
import com.example.servigohex.infrastructure.adapters.in.rest.dto.ServiceOfferingResponse;
import com.example.servigohex.infrastructure.adapters.in.rest.mappers.ServiceOfferingRestMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/servicios")
@Tag(name = "Servicios", description = "Publicación, catálogo, mapa y edición de servicios (RF03-RF07)")
public class ServiceOfferingController {

    private final ServiceOfferingUseCase serviceOfferingUseCase;

    public ServiceOfferingController(ServiceOfferingUseCase serviceOfferingUseCase) {
        this.serviceOfferingUseCase = serviceOfferingUseCase;
    }

    @PostMapping
    @PreAuthorize("hasRole('PROVIDER')")
    @Operation(summary = "RF03 - Publicar un servicio",
            description = "Precio en COP, categoría, modalidad, ubicación en el mapa, duración y, opcionalmente, planes y horarios")
    @ApiResponse(responseCode = "201", description = "Servicio publicado")
    @ApiResponse(responseCode = "400", description = "Datos inválidos (horario invertido o traslapado, plan repetido...)")
    @ApiResponse(responseCode = "403", description = "El usuario no es proveedor")
    @ApiResponse(responseCode = "404", description = "La categoría no existe o está inactiva")
    public ResponseEntity<ServiceOfferingResponse> publicar(@Valid @RequestBody ServiceOfferingRequest request,
                                                            Authentication authentication) {
        ServiceOffering creado = serviceOfferingUseCase.publicar(
                authentication.getName(), ServiceOfferingRestMapper.toDomain(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(ServiceOfferingRestMapper.toResponse(creado));
    }

    @GetMapping
    @SecurityRequirements
    @Operation(summary = "RF04 - Buscar en el catálogo de servicios activos",
            description = "Filtros opcionales: texto (título o descripción), categoría, modalidad (BOTH aparece en "
                    + "IN_PERSON y AT_HOME), rango de precio y ciudad. Ordenado del más reciente al más antiguo")
    @ApiResponse(responseCode = "200", description = "Página de resultados")
    public ResponseEntity<PageResponse<ServiceOfferingResponse>> buscar(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) ServiceMode mode,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String city,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        ServiceSearchCriteria criterios = ServiceSearchCriteria.builder()
                .text(q).categoryId(categoryId).mode(mode)
                .minPrice(minPrice).maxPrice(maxPrice).city(city)
                .page(page).size(size)
                .build();
        return ResponseEntity.ok(ServiceOfferingRestMapper.toPageResponse(serviceOfferingUseCase.buscar(criterios)));
    }

    @GetMapping("/cercanos")
    @SecurityRequirements
    @Operation(summary = "RF05 - Buscar servicios cercanos en el mapa",
            description = "Servicios activos a máximo radiusKm (hasta 50) del punto, ordenados por distancia")
    @ApiResponse(responseCode = "200", description = "Servicios cercanos con su distancia en km")
    @ApiResponse(responseCode = "400", description = "Coordenadas o radio fuera de rango")
    public ResponseEntity<List<ServiceOfferingResponse>> buscarCercanos(@RequestParam double lat,
                                                                        @RequestParam double lng,
                                                                        @RequestParam(defaultValue = "5") double radiusKm) {
        List<ServiceOfferingResponse> response = serviceOfferingUseCase.buscarCercanos(lat, lng, radiusKm).stream()
                .map(ServiceOfferingRestMapper::toResponse)
                .toList();
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    @Operation(summary = "RF06 - Detalle de un servicio",
            description = "Público para servicios activos. El token es opcional: solo hace falta para que el "
                    + "dueño vea su servicio inactivo. Incluye planes, horarios y proveedor")
    @ApiResponse(responseCode = "200", description = "Servicio encontrado")
    @ApiResponse(responseCode = "404", description = "No existe, o está inactivo y quien consulta no es el dueño")
    public ResponseEntity<ServiceOfferingResponse> detalle(@PathVariable Long id, Authentication authentication) {
        String email = authentication == null ? null : authentication.getName();
        return ResponseEntity.ok(ServiceOfferingRestMapper.toResponse(serviceOfferingUseCase.detalle(id, email)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('PROVIDER')")
    @Operation(summary = "RF07 - Editar mi servicio, sus planes y horarios, o desactivarlo",
            description = "plans/schedules omitidos se conservan y una lista vacía los elimina; active=false lo desactiva")
    @ApiResponse(responseCode = "200", description = "Servicio actualizado")
    @ApiResponse(responseCode = "403", description = "El usuario no es el dueño del servicio")
    @ApiResponse(responseCode = "404", description = "El servicio o la categoría no existen")
    public ResponseEntity<ServiceOfferingResponse> actualizar(@PathVariable Long id,
                                                              @Valid @RequestBody ServiceOfferingRequest request,
                                                              Authentication authentication) {
        ServiceOffering actualizado = serviceOfferingUseCase.actualizar(
                id, authentication.getName(), ServiceOfferingRestMapper.toDomain(request));
        return ResponseEntity.ok(ServiceOfferingRestMapper.toResponse(actualizado));
    }
}

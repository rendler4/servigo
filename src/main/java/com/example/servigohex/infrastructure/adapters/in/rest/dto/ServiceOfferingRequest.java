package com.example.servigohex.infrastructure.adapters.in.rest.dto;

import com.example.servigohex.domain.enums.ServiceMode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Cuerpo para publicar (RF03) y editar (RF07) un servicio. Los planes y
 * horarios van anidados. Al editar: plans/schedules omitidos se conservan y
 * una lista vacía los elimina; active omitido conserva el estado actual.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ServiceOfferingRequest {

    @Schema(example = "Plomería residencial")
    @NotBlank(message = "El título es obligatorio")
    @Size(max = 150, message = "El título admite máximo 150 caracteres")
    private String title;

    @Schema(example = "Reparación de fugas e instalación de grifería")
    @NotBlank(message = "La descripción es obligatoria")
    private String description;

    @Schema(example = "80000", description = "Precio en COP")
    @NotNull(message = "El precio es obligatorio")
    @DecimalMin(value = "0.01", message = "El precio debe ser mayor que 0")
    @Digits(integer = 10, fraction = 2, message = "El precio admite máximo 10 enteros y 2 decimales")
    private BigDecimal price;

    @Schema(example = "1", description = "Id de una categoría activa (GET /api/v1/categorias)")
    @NotNull(message = "La categoría es obligatoria")
    private Long categoryId;

    @Schema(example = "AT_HOME")
    @NotNull(message = "La modalidad es obligatoria (IN_PERSON, AT_HOME o BOTH)")
    private ServiceMode serviceMode;

    @Schema(example = "Cali, Valle del Cauca")
    @NotBlank(message = "La ubicación es obligatoria")
    @Size(max = 150, message = "La ubicación admite máximo 150 caracteres")
    private String location;

    @Schema(example = "3.451647")
    @NotNull(message = "La latitud es obligatoria")
    @DecimalMin(value = "-90", message = "La latitud va de -90 a 90")
    @DecimalMax(value = "90", message = "La latitud va de -90 a 90")
    @Digits(integer = 3, fraction = 6, message = "La latitud admite máximo 6 decimales")
    private BigDecimal latitude;

    @Schema(example = "-76.531985")
    @NotNull(message = "La longitud es obligatoria")
    @DecimalMin(value = "-180", message = "La longitud va de -180 a 180")
    @DecimalMax(value = "180", message = "La longitud va de -180 a 180")
    @Digits(integer = 3, fraction = 6, message = "La longitud admite máximo 6 decimales")
    private BigDecimal longitude;

    @Schema(example = "90", description = "Duración de cada cita; por defecto 60")
    @Positive(message = "La duración debe ser mayor que 0 minutos")
    @Max(value = 1440, message = "La duración máxima es de 1440 minutos (un día)")
    private Integer durationMinutes;

    @Schema(example = "https://servigo.co/img/plomeria.jpg")
    @Size(max = 500, message = "La URL de la imagen admite máximo 500 caracteres")
    private String imageUrl;

    @Schema(example = "true", description = "Solo al editar: false desactiva el servicio; omitido conserva el estado")
    private Boolean active;

    @Schema(description = "Al editar: omitido conserva los planes; [] los elimina")
    @Valid
    private List<ServicePlanRequest> plans;

    @Schema(description = "Al editar: omitido conserva los horarios; [] los elimina")
    @Valid
    private List<ServiceScheduleRequest> schedules;
}

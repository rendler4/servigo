package com.example.servigohex.infrastructure.adapters.in.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ServiceScheduleRequest {

    @Schema(example = "1", description = "0 = domingo, 1 = lunes ... 6 = sábado")
    @NotNull(message = "El día de la semana es obligatorio (0 = domingo ... 6 = sábado)")
    @Min(value = 0, message = "El día de la semana va de 0 (domingo) a 6 (sábado)")
    @Max(value = 6, message = "El día de la semana va de 0 (domingo) a 6 (sábado)")
    private Integer dayOfWeek;

    @Schema(type = "string", format = "time", example = "08:00")
    @NotNull(message = "La hora de inicio es obligatoria (HH:mm)")
    private LocalTime startTime;

    @Schema(type = "string", format = "time", example = "17:00")
    @NotNull(message = "La hora de fin es obligatoria (HH:mm)")
    private LocalTime endTime;
}

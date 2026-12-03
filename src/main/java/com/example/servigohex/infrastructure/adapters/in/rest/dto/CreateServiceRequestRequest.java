package com.example.servigohex.infrastructure.adapters.in.rest.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;

// RF09. La duración y el proveedor se toman del servicio, no del cliente.
@Data
@AllArgsConstructor
@NoArgsConstructor
public class CreateServiceRequestRequest {

    @Schema(example = "1")
    @NotNull(message = "El servicio es obligatorio")
    private Long serviceId;

    @Schema(example = "2026-12-14", description = "Fecha futura (yyyy-MM-dd) en la que el servicio tenga horario")
    @NotNull(message = "La fecha es obligatoria (yyyy-MM-dd)")
    private LocalDate requestedDate;

    @Schema(type = "string", format = "time", example = "09:00",
            description = "Hora de inicio; la cita completa (hora + duración del servicio) debe caber en el horario")
    @NotNull(message = "La hora es obligatoria (HH:mm)")
    private LocalTime requestedTime;

    @Schema(example = "Tengo una fuga en el baño")
    @Size(max = 500, message = "El mensaje admite máximo 500 caracteres")
    private String message;
}
